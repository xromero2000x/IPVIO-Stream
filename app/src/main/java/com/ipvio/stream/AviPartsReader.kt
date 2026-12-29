package com.ipvio.stream

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.SeekPoint
import androidx.media3.extractor.TrackOutput
import com.ipvio.stream.AviPartsLogic.Place
import com.ipvio.stream.AviPartsLogic.Points
import com.ipvio.stream.AviPartsLogic.Stream

/**
 * T-661: reads the film data of an AVI with further parts, once Media3 has read the header and set up [tracks] (by stream number). Starts without looking for an
 * index. The first jump into a part reads the small index of that part; it is kept, so later jumps go straight to the place.
 */
@OptIn(UnstableApi::class)
class AviPartsReader(streams: List<Stream>, private val tracks: Map<Int, TrackOutput>, private val length: Long, private val note: (String) -> Unit) {
    private class State(val s: Stream, val out: TrackOutput) {
        val known = arrayOfNulls<Points>(s.entries.size)
        /** Units before the next piece. */
        var units = 0L
        /** Pieces before this place are passed: they belong to a time before the jump. */
        var from = 0L
        /** Next piece is the one a jump went to, so it can be decoded on its own. */
        var first = true
    }

    /** Pictures first: they set the time that the sound follows. */
    private val states: List<State> = streams.filter { it.id in tracks }.sortedBy { !it.video }.map { State(it, tracks.getValue(it.id)) }
    private var current: State? = null
    private var size = 0
    private var left = 0
    private var jumpUs = -1L
    private val b = ByteArray(12)

    val map: SeekMap = object : SeekMap {
        override fun isSeekable(): Boolean = true
        override fun getDurationUs(): Long = states[0].s.durationUs
        override fun getSeekPoints(timeUs: Long): SeekMap.SeekPoints = SeekMap.SeekPoints(SeekPoint(timeUs, if (timeUs <= 0L) 0L else target(timeUs).let { (state, need, places) ->
            if (need >= 0) states[state].s.entries[need].offset else places.minOf { it.pos }
        }))
    }

    /** The stream and index still to be read for [timeUs], or -1 and the places of all streams. Also asked by the player's thread. */
    @Synchronized
    private fun target(timeUs: Long): Triple<Int, Int, List<Place>> {
        val places = ArrayList<Place>()
        var t = timeUs
        for ((i, st) in states.withIndex()) {
            val f = AviPartsLogic.find(st.s, st.known, t)
            val p = f.place ?: return Triple(i, f.need, places)
            places += p
            if (st.s.video) t = st.s.timeUs(p.units)
        }
        return Triple(-1, -1, places)
    }

    @Synchronized
    private fun keep(state: Int, index: Int, p: Points) { states[state].known[index] = p }

    fun seek(timeUs: Long) {
        current = null
        jumpUs = -1L
        if (timeUs > 0L) jumpUs = timeUs else states.forEach { it.units = 0L; it.from = 0L; it.first = true }
    }

    fun read(input: ExtractorInput, seekPosition: PositionHolder): Int {
        if (jumpUs >= 0L) return jump(input, seekPosition)
        val c = current
        if (c != null) {
            left -= c.out.sampleData(input, left, false)
            if (left == 0) { deliver(c); current = null }
            return Extractor.RESULT_CONTINUE
        }
        if (input.position and 1L == 1L) input.skipFully(1)
        val at = input.position
        if (at + 12 > length) return Extractor.RESULT_END_OF_INPUT
        input.peekFully(b, 0, 12)
        input.resetPeekPosition()
        val n = AviIndexLogic.u32(b, 4)
        if (AviIndexLogic.isId(b, 0, "RIFF") || (AviIndexLogic.isId(b, 0, "LIST") && (AviIndexLogic.isId(b, 8, "movi") || AviIndexLogic.isId(b, 8, "rec ")))) {
            input.skipFully(12)
            return Extractor.RESULT_CONTINUE
        }
        val id = AviPartsLogic.streamOf(b)
        if (id == -2) { note("AVI: damaged behind " + at / 1_000_000 + " MB"); return Extractor.RESULT_END_OF_INPUT }
        val st = states.firstOrNull { it.s.id == id }
        if (st == null || at < st.from || n > MAX_PIECE) return goTo(input, seekPosition, at + 8 + n)
        input.skipFully(8)
        size = n.toInt()
        left = size
        if (size == 0) deliver(st) else current = st
        return Extractor.RESULT_CONTINUE
    }

    /** A piece of 0 bytes stands for a picture that stays as it was: only its time counts. */
    private fun deliver(st: State) {
        if (size > 0) {
            st.out.sampleMetadata(st.s.timeUs(st.units), if (!st.s.video || st.first) C.BUFFER_FLAG_KEY_FRAME else 0, size, 0, null)
            st.first = false
        }
        st.units += if (st.s.sampleSize > 0) size.toLong() else 1L
    }

    private fun jump(input: ExtractorInput, seekPosition: PositionHolder): Int {
        val (state, need, places) = target(jumpUs)
        if (need < 0) {
            states.forEachIndexed { i, st -> st.units = places[i].units; st.from = places[i].pos; st.first = true }
            jumpUs = -1L
            return goTo(input, seekPosition, places.minOf { it.pos })
        }
        val s = states[state].s
        val e = s.entries[need]
        if (input.position != e.offset) return goTo(input, seekPosition, e.offset)
        val n = minOf(e.size.toLong(), length - e.offset).toInt()
        val data = ByteArray(n)
        input.readFully(data, 0, n)
        val p = AviPartsLogic.points(data, n, s)
        if (p == null) note("AVI: an index of a part cannot be read")
        keep(state, need, p ?: Points(LongArray(0), LongArray(0), s.units(e)))
        return Extractor.RESULT_CONTINUE
    }

    /** Small distances are read over, for large ones a new request is cheaper. */
    private fun goTo(input: ExtractorInput, seekPosition: PositionHolder, to: Long): Int {
        if (to >= length) return Extractor.RESULT_END_OF_INPUT
        val d = to - input.position
        if (d in 0..NEAR) { input.skipFully(d.toInt()); return Extractor.RESULT_CONTINUE }
        seekPosition.position = to
        return Extractor.RESULT_SEEK
    }

    private companion object {
        const val NEAR = 1024 * 1024L
        const val MAX_PIECE = 64L * 1024 * 1024
    }
}

package com.ipvio.stream

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.ForwardingExtractorInput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.avi.AviExtractor
import androidx.media3.extractor.text.SubtitleParser
import java.io.EOFException

/**
 * T-653: AVI files whose header is wrong about the index ([AviIndexLogic]). The normal extractor does all the work; this wrapper corrects the
 * mark in the header while it is read: index announced but missing, or file incomplete = play without it (no jumps); index there but not
 * announced = use it. A file whose header is right is read with the same requests as before. An AVI has no times in its data, so the search of
 * [CuelessMkvExtractor] cannot be used here.
 * T-656: in the same way it corrects sound and picture formats that Media3 does not understand ([AviSoundLogic]), and the sound goes through
 * [AviSoundTrack], which cuts it into whole frames.
 * T-660: the picture goes through [AviPictureTrack], which puts the times of B pictures right.
 * T-661: of a file with further parts (over 1 GB) the extractor only reads the header, the film data are read by [AviPartsReader].
 */
@OptIn(UnstableApi::class)
class AviIndexExtractor(private var delegate: Extractor, private val fresh: () -> Extractor, private val note: (String) -> Unit) : Extractor {
    private lateinit var out: ExtractorOutput
    /** The output of the player itself. */
    private lateinit var player: ExtractorOutput
    private val tracks = HashMap<Int, TrackOutput>()
    private var length = C.LENGTH_UNSET.toLong()
    /** The seek map is out: header and index are done. */
    private var mapped = false
    private var looked = false
    /** The mark the extractor gets to see; null = as in the file. */
    private var mark: Boolean? = null
    private var probe = -1L
    private var chunks = 0
    private var fix = AviSoundLogic.Fix(emptyMap(), emptyMap(), emptyList())
    private val sounds = HashMap<Int, AviSoundTrack>()
    private val pictures = HashMap<Int, AviPictureTrack>()
    /** T-661: the streams of a file with further parts, and their reader once the tracks are known. */
    private var streams: List<AviPartsLogic.Stream>? = null
    private var parts: AviPartsReader? = null
    private var map: SeekMap? = null
    /** Up to here a sound frame must have shown up; -1 = the film data has not begun, or all is decided. */
    private var soundBy = -1L

    override fun sniff(input: ExtractorInput): Boolean = delegate.sniff(input)

    override fun init(output: ExtractorOutput) {
        player = output
        out = object : ExtractorOutput by output {
            override fun seekMap(seekMap: SeekMap) {
                mapped = true
                val p = streams?.takeIf { s -> s.any { it.video && it.id in tracks } }?.let { AviPartsReader(it, tracks, length, note) }
                parts = p
                if (p != null) pictures.values.forEach { it.marksKeys = true }
                map = p?.map ?: seekMap
                output.seekMap(map!!)
            }
            override fun track(id: Int, type: Int): TrackOutput {
                val t = output.track(id, type)
                val sound = if (type == C.TRACK_TYPE_AUDIO) fix.sound[id] else null
                val picture = if (type == C.TRACK_TYPE_VIDEO) fix.picture[id] else null
                val wma = if (type == C.TRACK_TYPE_AUDIO) fix.wma[id] else null
                return (if (wma != null) AviWmaTrack(t, wma) else if (sound != null) AviSoundTrack(t, sound).also { sounds[id] = it }
                    else if (picture != null) AviPictureTrack(t, picture) { f ->
                        f.buildUpon().setSampleMimeType(fix.mime[id] ?: f.sampleMimeType).setInitializationData(fix.setUp[id]?.let { listOf(it) } ?: f.initializationData).build()
                    }.also { pictures[id] = it } else t).also { tracks[id] = it }
            }
        }
        delegate.init(out)
    }

    override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int {
        if (input.length != C.LENGTH_UNSET.toLong()) length = input.length
        if (!looked && input.position == 0L) { looked = true; look(input) }
        if (probe >= 0L) return probe(input, seekPosition)
        if (mapped && sounds.isNotEmpty()) {
            if (soundBy == -1L) soundBy = input.position + SOUND_WITHIN
            else if (soundBy > 0L && input.position > soundBy) giveUp()
        }
        try {
            parts?.let { p -> return p.read(input, seekPosition).also { if (it == Extractor.RESULT_END_OF_INPUT) ended() } }
            val r = delegate.read(if (!mapped && (mark != null || fix.patch.isNotEmpty())) Corrected(input, mark, fix.patch) else input, seekPosition)
            // The extractor looks for the announced index behind the end of the file
            if (r == Extractor.RESULT_SEEK && !mapped && mark != false && length > 0 && seekPosition.position + 8 > length) return missing(seekPosition)
            if (r == Extractor.RESULT_END_OF_INPUT) ended()
            return r
        } catch (e: EOFException) {
            if (!mapped && mark != false) return missing(seekPosition)
            // An incomplete file ends in the middle of a picture. With a known length a lost connection is another error, so this is its end
            if (mapped && length > 0) { ended(); return Extractor.RESULT_END_OF_INPUT }
            throw e
        }
    }

    override fun seek(position: Long, timeUs: Long) {
        sounds.values.forEach { it.jumped() }
        pictures.values.forEach { it.jumped() }
        if (soundBy > 0L) soundBy = -1L
        val p = parts
        if (p != null) p.seek(if (position == 0L) 0L else timeUs) else delegate.seek(position, timeUs)
    }

    /**
     * The file is over. T-661: when much of its announced length is missing, the length is put right; otherwise the player would show the last picture
     * until the announced end and count the film as watched ([KeptPlace.length]).
     */
    private fun ended() {
        giveUp()
        pictures.values.forEach { it.finish() }
        val m = map ?: return
        val last = pictures.values.maxOfOrNull { it.lastUs } ?: return
        if (last <= 0L || !NoJumpLogic.cutShort(last / 1000, m.durationUs / 1000)) return
        note("AVI: the film ends at " + last / 60_000_000 + " of " + m.durationUs / 60_000_000 + " minutes")
        map = object : SeekMap by m { override fun getDurationUs() = last }.also { player.seekMap(it) }
    }

    /** No sound frame in the first part of the film: the sound goes on as it comes, so the player can start. */
    private fun giveUp() { soundBy = 0L; sounds.values.forEach { it.giveUp() } }

    override fun release() = delegate.release()

    override fun getUnderlyingImplementation(): Extractor = delegate.underlyingImplementation

    private fun look(input: ExtractorInput) {
        val b = ByteArray(AviIndexLogic.HEAD)
        var n = 0
        while (n < b.size) {
            val r = input.peek(b, n, b.size - n)
            if (r == C.RESULT_END_OF_INPUT) break
            n += r
        }
        input.resetPeekPosition()
        fix = AviSoundLogic.look(b, n).also { f -> f.notes.forEach(note) }
        streams = AviPartsLogic.streams(b, n, length)
        // The index at the end of the first part covers only that part, so it is not needed
        if (streams != null) { mark = false; note("AVI: film in several parts"); return }
        val h = AviIndexLogic.head(b, n, length)
        when (h.kind) {
            AviIndexLogic.Kind.AS_IT_IS -> {}
            AviIndexLogic.Kind.LOOK -> probe = h.end
            AviIndexLogic.Kind.NO_INDEX -> {
                mark = false
                note(if (h.cut) "AVI: incomplete file, played as far as it goes" else if (h.announced) MISSING else "AVI: no index")
            }
        }
    }

    /** Looks for an index the header does not announce. */
    private fun probe(input: ExtractorInput, seekPosition: PositionHolder): Int {
        if (input.position != probe) { seekPosition.position = probe; return Extractor.RESULT_SEEK }
        val b = ByteArray(8)
        if (!input.readFully(b, 0, 8, true)) return again(false, seekPosition)
        if (AviIndexLogic.isId(b, 0, "idx1")) { note("AVI: index used that the header does not announce"); return again(true, seekPosition) }
        probe += 8 + AviIndexLogic.u32(b, 4)
        if (++chunks >= AviIndexLogic.MAX_CHUNKS || probe + 8 > length) { note("AVI: no index"); return again(false, seekPosition) }
        seekPosition.position = probe
        return Extractor.RESULT_SEEK
    }

    private fun missing(seekPosition: PositionHolder): Int { note(MISSING); return again(false, seekPosition) }

    /** From the start with the corrected mark. A new extractor, because the old one does not read its header twice; the tracks stay the same. */
    private fun again(index: Boolean, seekPosition: PositionHolder): Int {
        mark = index
        probe = -1L
        delegate.release()
        delegate = fresh().also { it.init(out) }
        seekPosition.position = 0L
        return Extractor.RESULT_SEEK
    }

    /** The header as the extractor gets to see it: with the mark for the index ([index], null = as in the file) and the bytes of [patch]. */
    private class Corrected(input: ExtractorInput, private val index: Boolean?, private val patch: Map<Long, Byte>) : ForwardingExtractorInput(input) {
        override fun readFully(target: ByteArray, offset: Int, length: Int) {
            val from = position
            super.readFully(target, offset, length)
            val i = AviIndexLogic.FLAG_AT - from
            if (index != null && i in 0 until length) { val at = offset + i.toInt(); target[at] = AviIndexLogic.withMark(target[at], index) }
            for ((at, v) in patch) if (at >= from && at < from + length) target[offset + (at - from).toInt()] = v
        }
    }

    /**
     * Extractors as by [inner]; only the AVI one gets the wrapper and is asked first (T-656): it knows its files by 12 exact bytes, while those for MP3 and
     * AC-3 accept every file with sound frames near its start, also an AVI. Settings are passed on.
     */
    class Factory(private val inner: ExtractorsFactory, private val note: (String) -> Unit = Diag::note) : ExtractorsFactory {
        override fun createExtractors(): Array<Extractor> = wrap { inner.createExtractors() }
        override fun createExtractors(uri: Uri, responseHeaders: Map<String, List<String>>): Array<Extractor> =
            wrap { inner.createExtractors(uri, responseHeaders) }
        override fun experimentalSetTextTrackTranscodingEnabled(enabled: Boolean): ExtractorsFactory {
            inner.experimentalSetTextTrackTranscodingEnabled(enabled); return this
        }
        override fun setSubtitleParserFactory(f: SubtitleParser.Factory): ExtractorsFactory {
            inner.setSubtitleParserFactory(f); return this
        }
        override fun experimentalSetCodecsToParseWithinGopSampleDependencies(codecs: Int): ExtractorsFactory {
            inner.experimentalSetCodecsToParseWithinGopSampleDependencies(codecs); return this
        }
        override fun setParseHagcMetadata(parse: Boolean): ExtractorsFactory {
            inner.setParseHagcMetadata(parse); return this
        }
        private fun wrap(make: () -> Array<Extractor>): Array<Extractor> {
            val a = make()
            return (a.filter(::isAvi).map { AviIndexExtractor(it, { make().first(::isAvi) }, note) } + a.filterNot(::isAvi)).toTypedArray()
        }
        private fun isAvi(e: Extractor) = e.underlyingImplementation is AviExtractor
    }

    private companion object {
        const val MISSING = "AVI: the announced index is missing, played without it"
        const val SOUND_WITHIN = 2_000_000L
    }
}

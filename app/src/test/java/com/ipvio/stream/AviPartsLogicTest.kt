package com.ipvio.stream

import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-661: AVI files over 1 GB, which consist of several parts. */
class AviPartsLogicTest {
    private fun le(v: Long, n: Int = 4) = ByteArray(n) { (v shr (8 * it)).toByte() }
    private fun chunk(id: String, data: ByteArray) = id.toByteArray() + le(data.size.toLong()) + data
    private fun list(id: String, data: ByteArray) = chunk("LIST", id.toByteArray() + data)
    private fun strh(kind: String, scale: Long, rate: Long, length: Long, sampleSize: Long) =
        chunk("strh", kind.toByteArray() + ByteArray(16) + le(scale) + le(rate) + le(0) + le(length) + ByteArray(8) + le(sampleSize) + ByteArray(8))
    private fun indx(id: String, vararg e: Triple<Long, Long, Long>) =
        chunk("indx", le(4, 2) + le(0, 2) + le(e.size.toLong()) + id.toByteArray() + ByteArray(12) + e.fold(ByteArray(0)) { a, x -> a + le(x.first, 8) + le(x.second) + le(x.third) })
    /** 25 pictures a second in two parts of 100, sound at 1000 bytes a second. */
    private fun head(video: ByteArray = indx("00dc", Triple(5_000L, 1_000L, 100L), Triple(9_000L, 1_000L, 100L)),
                     audio: ByteArray = indx("01wb", Triple(6_000L, 1_000L, 4_000L), Triple(10_000L, 1_000L, 4_000L)), firstPart: Long = 8_000): ByteArray {
        val hdrl = list("hdrl", chunk("avih", ByteArray(56)) + list("strl", strh("vids", 1, 25, 200, 0) + video) + list("strl", strh("auds", 1, 1000, 8_000, 1) + audio))
        return "RIFF".toByteArray() + le(firstPart - 8) + "AVI ".toByteArray() + hdrl + "LIST".toByteArray() + le(100) + "movi".toByteArray()
    }
    private fun streams(b: ByteArray = head(), length: Long = 12_000) = AviPartsLogic.streams(b, b.size, length)
    private fun ix(base: Long, vararg e: Pair<Long, Long>, stride: Long = 2, id: String = "ix00"): ByteArray {
        val o = ByteArrayOutputStream()
        o.write(le(stride, 2)); o.write(0); o.write(1); o.write(le(e.size.toLong())); o.write("00dc".toByteArray()); o.write(le(base, 8)); o.write(le(0))
        e.forEach { o.write(le(it.first)); o.write(le(it.second)) }
        return chunk(id, o.toByteArray())
    }
    private val delta = 0x80000000L

    @Test fun `streams and their indexes are read from the header`() {
        val s = streams()!!
        assertEquals(listOf(true, false), s.map { it.video })
        assertEquals(listOf(5_000L, 9_000L), s[0].entries.map { it.offset })
        assertEquals(8_000_000L, s[0].durationUs)
        assertEquals(4_000_000L, s[1].timeUs(4_000))
        assertTrue(s.all { it.reliable })
    }

    @Test fun `other files are left to the normal reader`() {
        assertNull(streams(length = 8_005))                       // one part
        assertNull(streams(length = -1))                          // unknown length
        assertNull(streams(b = head(video = ByteArray(0))))       // no list of indexes
        assertNull(streams(b = head(audio = ByteArray(0))))
        assertNull(streams(b = head(video = indx("00dc", Triple(5_000L, 1_000L, 200L)))))   // all of it in the first part
        assertNull(streams(b = ByteArray(200)))
    }

    @Test fun `an incomplete file keeps the indexes it still has`() {
        assertEquals(1, streams(length = 9_500)!![1].entries.size)
        assertEquals(2, streams(length = 9_500)!![0].entries.size)
    }

    @Test fun `a senseless number of indexes does no harm`() {
        val b = head()
        val at = (0 until b.size).first { AviIndexLogic.isId(b, it, "indx") }
        le(0x7FFFFFFF).copyInto(b, at + 12)
        assertNotNull(streams(b))
        for (n in 0 until b.size) AviPartsLogic.streams(b, n, 12_000)   // cut anywhere
    }

    @Test fun `an index gives the whole pictures`() {
        val s = streams()!![0]
        val b = ix(5_000, 8L to 50L, 100L to (50L or delta), 200L to 50L)
        val p = AviPartsLogic.points(b, b.size, s)!!
        assertEquals(listOf(5_000L, 5_192L), p.pos.toList())
        assertEquals(listOf(0L, 2L), p.units.toList())
        assertEquals(3L, p.total)
        assertEquals(2L, AviPartsLogic.points(b, b.size - 8, s)!!.total)   // cut
        assertNull(AviPartsLogic.points(ByteArray(64), 64, s))
        assertNull(AviPartsLogic.points(b, 20, s))
    }

    @Test fun `of the sound a place per half second is kept`() {
        val s = streams()!![1]
        val b = ix(0, *Array(100) { it * 100L to 100L }, id = "ix01")
        val p = AviPartsLogic.points(b, b.size, s)!!
        assertEquals(10_000L, p.total)
        assertEquals(20, p.pos.size)
        assertEquals(500L, p.units[1])
    }

    @Test fun `a jump reads only the index of its part`() {
        val s = streams()!![0]
        val known = arrayOfNulls<AviPartsLogic.Points>(2)
        assertEquals(1, AviPartsLogic.find(s, known, 6_000_000).need)
        known[1] = AviPartsLogic.Points(longArrayOf(9_100, 9_500), longArrayOf(0, 40), 100)
        assertEquals(AviPartsLogic.Place(9_500, 140), AviPartsLogic.find(s, known, 6_000_000).place)
        assertEquals(AviPartsLogic.Place(9_100, 100), AviPartsLogic.find(s, known, 5_000_000).place)
        assertEquals(AviPartsLogic.Place(9_500, 140), AviPartsLogic.find(s, known, 99_000_000).place)   // behind the end
        assertEquals(0, AviPartsLogic.find(s, known, 1_000_000).need)
    }

    @Test fun `a part that begins without a whole picture sends the jump to the part before`() {
        val s = streams()!![0]
        val known = arrayOf<AviPartsLogic.Points?>(null, AviPartsLogic.Points(longArrayOf(9_500), longArrayOf(40), 100))
        assertEquals(0, AviPartsLogic.find(s, known, 4_100_000).need)
        known[0] = AviPartsLogic.Points(longArrayOf(5_000), longArrayOf(0), 100)
        assertEquals(AviPartsLogic.Place(5_000, 0), AviPartsLogic.find(s, known, 4_100_000).place)
        known[0] = AviPartsLogic.Points(LongArray(0), LongArray(0), 100)   // index not readable
        assertEquals(AviPartsLogic.Place(0, 0), AviPartsLogic.find(s, known, 1_000_000).place)
    }

    @Test fun `numbers that do not add up make every index before the place be read`() {
        val s = streams(b = head(video = indx("00dc", Triple(5_000L, 1_000L, 3L), Triple(9_000L, 1_000L, 3L))))!![0]
        assertFalse(s.reliable)
        val known = arrayOfNulls<AviPartsLogic.Points>(2)
        assertEquals(0, AviPartsLogic.find(s, known, 6_000_000).need)
        known[0] = AviPartsLogic.Points(longArrayOf(5_000), longArrayOf(0), 100)
        assertEquals(1, AviPartsLogic.find(s, known, 6_000_000).need)
    }

    @Test fun `pieces are known by their name`() {
        fun of(s: String) = AviPartsLogic.streamOf(s.toByteArray())
        assertEquals(0, of("00dc")); assertEquals(1, of("01wb")); assertEquals(12, of("12db"))
        assertEquals(-1, of("ix00")); assertEquals(-1, of("idx1")); assertEquals(-1, of("JUNK")); assertEquals(-1, of("00tx"))
        assertEquals(-2, AviPartsLogic.streamOf(byteArrayOf(0, 1, 2, 3)))
    }
}

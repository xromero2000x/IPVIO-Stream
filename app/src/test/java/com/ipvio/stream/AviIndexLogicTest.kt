package com.ipvio.stream

import com.ipvio.stream.AviIndexLogic.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-653: what the start of an AVI file says about its index. */
class AviIndexLogicTest {
    private fun le(v: Long) = ByteArray(4) { (v shr (8 * it)).toByte() }
    private fun id(s: String) = s.toByteArray(Charsets.ISO_8859_1)

    /** A header with 200 bytes of stream lists, a JUNK chunk and film data of [movi] bytes that begins at byte 340. */
    private fun file(flags: Long, movi: Long): ByteArray {
        val hdrl = id("hdrl") + id("avih") + le(56) + ByteArray(12) + le(flags) + ByteArray(40) + ByteArray(200 - 68)
        return id("RIFF") + le(0) + id("AVI ") + id("LIST") + le(hdrl.size.toLong()) + hdrl + id("JUNK") + le(112) + ByteArray(112) + id("LIST") + le(movi) + id("movi")
    }

    private fun head(b: ByteArray, length: Long) = AviIndexLogic.head(b, b.size, length)

    @Test
    fun theMarkStandsWhereTheExtractorReadsIt() {
        assertEquals(0x10, file(0x910, 1_000)[AviIndexLogic.FLAG_AT].toInt() and 0x10)
        assertEquals(0x10.toByte(), AviIndexLogic.withMark(0, true)); assertEquals(0.toByte(), AviIndexLogic.withMark(0x10, false))
    }

    @Test
    fun aGoodFileIsLeftAlone() = assertEquals(Kind.AS_IT_IS, head(file(0x910, 1_000), 5_000).kind)

    @Test
    fun anIndexThatCannotBeThereIsTakenOut() {
        val b = file(0x910, 1_000); val end = b.size - 12 + 8 + 1_000L
        assertEquals(AviIndexLogic.Head(Kind.NO_INDEX, end, announced = true), head(b, end))
        assertTrue("half the file", head(b, end / 2).let { it.kind == Kind.NO_INDEX && it.cut })
        assertEquals(Kind.NO_INDEX, head(file(0x900, 1_000), end).kind)
        assertEquals("more than 2 GB", Kind.NO_INDEX, head(file(0x910, 3_000_000_000L), 2_000_000_000L).kind)
    }

    @Test
    fun anIndexThatIsNotAnnouncedIsLookedFor() {
        val b = file(0x900, 1_000)
        assertEquals(AviIndexLogic.Head(Kind.LOOK, b.size - 12 + 8 + 1_000L), head(b, 9_000))
    }

    @Test
    fun whatIsNotUnderstoodIsLeftAlone() {
        val b = file(0x900, 1_000)
        assertEquals("length unknown", Kind.AS_IT_IS, head(b, -1).kind)
        assertEquals("film data not in the part read", Kind.AS_IT_IS, AviIndexLogic.head(b, 200, 9_000).kind)
        assertEquals(Kind.AS_IT_IS, head(ByteArray(500), 9_000).kind); assertEquals(Kind.AS_IT_IS, head(ByteArray(0), 9_000).kind)
        assertEquals(Kind.AS_IT_IS, head(b.copyOf().also { it[24] = 0 }, 9_000).kind)
    }
}

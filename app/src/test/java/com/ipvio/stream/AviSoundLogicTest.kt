package com.ipvio.stream

import com.ipvio.stream.AviSoundLogic.Sound
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-656: sound and picture formats in an AVI header, and sound cut into whole frames. */
class AviSoundLogicTest {
    private fun id(s: String) = s.toByteArray(Charsets.ISO_8859_1)
    private fun le(v: Int, n: Int = 4) = ByteArray(n) { (v shr (8 * it)).toByte() }
    private fun chunk(name: String, d: ByteArray) = id(name) + le(d.size) + d + ByteArray(d.size and 1)
    private fun stream(kind: String, strf: ByteArray) = chunk("LIST", id("strl") + chunk("strh", id(kind) + ByteArray(52)) + chunk("strf", strf))
    private fun picture(name: String) = stream("vids", le(40) + ByteArray(12) + id(name) + ByteArray(20))
    private fun sound(tag: Int, inside: Int? = null) = stream("auds", le(tag, 2) + ByteArray(14) + if (inside == null) ByteArray(2) else le(22, 2) + ByteArray(6) + le(inside, 2) + ByteArray(14))
    private fun file(vararg streams: ByteArray): ByteArray {
        val h = id("hdrl") + chunk("avih", ByteArray(56)) + streams.fold(ByteArray(0)) { a, b -> a + b }
        return id("RIFF") + le(0) + id("AVI ") + chunk("LIST", h) + chunk("LIST", id("movi") + ByteArray(40))
    }
    private fun fixed(b: ByteArray) = b.copyOf().also { c -> AviSoundLogic.look(b, b.size).patch.forEach { (at, v) -> c[at.toInt()] = v } }

    @Test
    fun aHeaderMedia3UnderstandsStaysAsItIs() {
        val f = AviSoundLogic.look(file(picture("XVID"), sound(0x2000)), 10_000.coerceAtMost(file(picture("XVID"), sound(0x2000)).size))
        assertTrue(f.patch.isEmpty() && f.notes.isEmpty()); assertEquals(mapOf(1 to Sound.AC3), f.sound)
        assertArrayEquals(file(picture("H264"), sound(0xFF)), fixed(file(picture("H264"), sound(0xFF))))
    }

    @Test
    fun theFormatInsideAnExtensibleHeaderCounts() {
        val b = file(picture("XVID"), sound(0xFFFE, 0x2000))
        assertEquals(mapOf(1 to Sound.AC3), AviSoundLogic.look(b, b.size).sound)
        assertEquals(mapOf(1 to Sound.AC3), AviSoundLogic.look(fixed(b), b.size).sound); assertTrue(AviSoundLogic.look(fixed(b), b.size).patch.isEmpty())
        val aac = file(sound(0xFFFE, 0xFF)); val f = AviSoundLogic.look(aac, aac.size)
        assertTrue("its set-up data stand elsewhere", f.patch.isEmpty() && f.sound.isEmpty()); assertEquals(listOf("AVI: sound format 0xfffe cannot be read"), f.notes)
    }

    @Test
    fun mp2IsReadLikeMp3AndSeveralSoundTracksKeepTheirNumbers() {
        val b = file(picture("DX50"), sound(0x50), sound(0x130), sound(0x55)); val f = AviSoundLogic.look(b, b.size)
        assertEquals(mapOf(1 to Sound.MPEG, 3 to Sound.MPEG), f.sound); assertEquals(1, f.patch.size); assertEquals(listOf("AVI: sound format 0x130 cannot be read"), f.notes)
    }

    @Test
    fun otherNamesOfAKnownPictureFormat() {
        assertArrayEquals(file(picture("MP43")), fixed(file(picture("DIV3")))); assertArrayEquals(file(picture("MP43")), fixed(file(picture("div4"))))
        assertArrayEquals(file(picture("XVID")), fixed(file(picture("XviD")))); assertArrayEquals(file(picture("H264")), fixed(file(picture("h264"))))
        val w = file(picture("VP60")); assertEquals(listOf("AVI: picture format VP60 cannot be read"), AviSoundLogic.look(w, w.size).notes)
    }

    /** T-692 */
    @Test
    fun windowsMediaGetsTheNameOfAKnownFormatAndKeepsItsOwn() {
        val b = file(picture("WMV2"), sound(0x161), picture("wmv3"), picture("MPG4")); val f = AviSoundLogic.look(b, b.size)
        assertArrayEquals(file(picture("MP43"), sound(0x55), picture("MP43"), picture("MP43")), fixed(b)); assertTrue(f.notes.isEmpty())
        assertEquals(mapOf(0 to AppPictureLogic.WMV2, 2 to AppPictureLogic.WMV3, 3 to AppPictureLogic.MS1), f.mime); assertEquals(setOf(1), f.wma.keys); assertTrue(f.sound.isEmpty())
        val more = byteArrayOf(9, 8, 7, 6)
        val v = file(stream("vids", le(44) + ByteArray(12) + id("WMV3") + ByteArray(20) + more)); assertArrayEquals(more, AviSoundLogic.look(v, v.size).setUp[0])
        val a = file(stream("auds", le(0x161, 2) + le(2, 2) + le(44100) + le(16000) + le(743, 2) + le(16, 2) + le(4, 2) + more)); val w = AviSoundLogic.look(a, a.size).wma[0]!!
        assertEquals(128_000, w.bitRate); assertEquals(743, w.bytes); assertArrayEquals(more, w.setUp); assertEquals(AppPictureLogic.WMA2, w.mime)
        val lies = file(stream("auds", le(0x161, 2) + ByteArray(14) + le(60_000, 2) + more)); assertEquals("not longer than the header", 4, AviSoundLogic.look(lies, lies.size).wma[0]!!.setUp.size)
    }

    @Test
    fun dtsIsCutIntoFramesToo() {
        val b = file(picture("XVID"), sound(0x2001), sound(0xFFFE, 0x2001)); val f = AviSoundLogic.look(b, b.size)
        assertEquals(mapOf(1 to Sound.DTS, 2 to Sound.DTS), f.sound); assertTrue(f.notes.isEmpty())
    }

    /** T-660 */
    @Test
    fun theKindOfPictureIsKnownByStream() {
        val b = file(sound(0x55), picture("xvid"), picture("H264"), picture("DIV3"), picture("MJPG"), picture("WMV2"))
        assertEquals(mapOf(1 to AviSoundLogic.Picture.MPEG4, 2 to AviSoundLogic.Picture.H264, 3 to AviSoundLogic.Picture.MS, 4 to AviSoundLogic.Picture.WHOLE, 5 to AviSoundLogic.Picture.WMV), AviSoundLogic.look(b, b.size).picture)
    }

    /** T-662: programs that copy a film into an AVI */
    @Test
    fun setUpDataOfTheHeaderReachTheDecoder() {
        val data = byteArrayOf(0, 0, 1, 0xB0.toByte(), 1, 0, 0, 1)
        fun of(name: String, more: ByteArray) = file(stream("vids", le(40) + ByteArray(12) + id(name) + ByteArray(20) + more)).let { AviSoundLogic.look(it, it.size).setUp[0] }
        assertArrayEquals(data, of("XVID", data))
        assertEquals(null, of("XVID", ByteArray(8))); assertEquals(null, of("XVID", ByteArray(0))); assertEquals(null, of("DIV3", data))
    }

    @Test
    fun brokenHeadersDoNoHarm() {
        val b = file(picture("DIV3"), sound(0xFFFE, 0x2000), picture("WMV3"), sound(0x161))
        for (n in 0..b.size) AviSoundLogic.look(b, n)
        for (i in b.indices) AviSoundLogic.look(b.copyOf().also { it[i] = -1 }, b.size)
    }

    // frames of a made-up sound: 'S', 'Y', size, then bytes that are no marks
    private fun frame(n: Int, fill: Int = 1) = ByteArray(n) { fill.toByte() }.also { it[0] = 'S'.code.toByte(); it[1] = 'Y'.code.toByte(); it[2] = n.toByte() }
    private fun cutter() = SoundFrames(4) { b, i -> if (b[i] == 'S'.code.toByte() && b[i + 1] == 'Y'.code.toByte()) b[i + 2].toInt() else -1 }
    private fun run(c: SoundFrames, all: ByteArray, piece: Int): List<Int> {
        val out = ArrayList<Int>(); var p = 0
        while (p < all.size) { val n = minOf(piece, all.size - p); c.add(all.copyOfRange(p, p + n), n) { b, at, len -> assertEquals('S'.code.toByte(), b[at]); out += len }; p += n }
        return out
    }

    @Test
    fun wholeFramesHoweverThePiecesAreCut() {
        val all = frame(40) + frame(50) + frame(60) + frame(40)
        for (piece in 1..all.size) assertEquals("pieces of $piece", listOf(40, 50, 60, 40), run(cutter(), all, piece))
    }

    @Test
    fun aMarkByChanceInsideAFrameIsNoFrame() {
        val rest = frame(60).copyOfRange(20, 60).also { it[5] = 'S'.code.toByte(); it[6] = 'Y'.code.toByte(); it[7] = 30 }
        assertEquals("after a jump into the middle of a frame", listOf(40, 50), run(cutter(), rest + frame(40) + frame(50), 13))
        val c = cutter(); run(c, frame(40) + frame(50).copyOf(20), 7); c.reset()
        assertEquals(listOf(40, 50), run(c, frame(40) + frame(50), 7))
    }

    @Test
    fun soundWithoutFramesGivesNothing() = assertTrue(run(cutter(), ByteArray(5_000) { (it % 7).toByte() }, 100).isEmpty())
}

package com.ipvio.stream

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class AppSpeedLogicTest {
    private fun file(vararg v: Any): ByteArray {
        val b = ByteBuffer.allocate(1000).order(ByteOrder.LITTLE_ENDIAN)
        for (x in v) if (x is Int) b.putInt(x) else b.put(x as ByteArray)
        return b.array().copyOf(b.position())
    }

    @Test
    fun readsTheClip() {
        val c = AppSpeedLogic.read(file(8, 1920, 1080, 0, 0, 2, byteArrayOf(7, 8), 3, 0, byteArrayOf(1, 2, 3), 1, 1, byteArrayOf(4)))!!
        assertEquals(8, c.kind); assertEquals(1920, c.width); assertEquals(1080, c.height); assertArrayEquals(byteArrayOf(7, 8), c.extra)
        assertEquals(2, c.pieces.size); assertArrayEquals(byteArrayOf(1, 2, 3), c.pieces[0]); assertArrayEquals(byteArrayOf(4), c.pieces[1])
    }

    @Test
    fun aBrokenClipIsNone() {
        assertNull(AppSpeedLogic.read(ByteArray(0))); assertNull(AppSpeedLogic.read(file(8, 1920, 1080, 0, 0, 0)))
        assertNull("longer than the file", AppSpeedLogic.read(file(8, 1920, 1080, 0, 0, 0, 500, 0, byteArrayOf(1)))); assertNull(AppSpeedLogic.read(file(8, 1920, 1080, 0, 0, -5)))
    }

    @Test
    fun theClipOfTheAppIsWhole() {
        val f = listOf("src/main/assets/speedtest.bin", "app/src/main/assets/speedtest.bin").map(::File).firstOrNull { it.exists() }
        assertNotNull(f)
        val c = AppSpeedLogic.read(f!!.readBytes())!!
        assertEquals(AppPictureLogic.kind(AppPictureLogic.H264), c.kind); assertEquals(1920, c.width); assertEquals(1080, c.height); assertEquals(48, c.pieces.size)
    }

    @Test
    fun whatTheResultMeans() {
        assertEquals(AppSpeedLogic.Verdict.SMOOTH, AppSpeedLogic.verdict(42f)); assertEquals(AppSpeedLogic.Verdict.FEWER, AppSpeedLogic.verdict(41.9f))
        assertEquals(AppSpeedLogic.Verdict.FEWER, AppSpeedLogic.verdict(24f)); assertEquals(AppSpeedLogic.Verdict.TOO_SLOW, AppSpeedLogic.verdict(23.9f))
    }

    @Test
    fun sizesOfADecoder() {
        assertEquals("1080p, 4K", AppSpeedLogic.sizes(true, true, true)); assertEquals("1080p", AppSpeedLogic.sizes(true, true, false))
        assertEquals("720p", AppSpeedLogic.sizes(true, false, false)); assertEquals("–", AppSpeedLogic.sizes(false, false, false))
    }
}

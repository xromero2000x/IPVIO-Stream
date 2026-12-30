package com.ipvio.stream

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** T-662: the picture format of an MKV made from an AVI. */
class MkvPictureLogicTest {
    private fun block(name: String, more: ByteArray = ByteArray(0)) = ByteArray(40).also { it[0] = 40; name.forEachIndexed { i, c -> it[16 + i] = c.code.toByte() } } + more
    private val marked = byteArrayOf(0, 0, 1, 0xB0.toByte(), 1, 0, 0, 1)

    @Test fun `the usual names get their format`() {
        for (n in listOf("XVID", "xvid", "DIVX", "DX50", "FMP4", "MP4V")) assertEquals(n, "video/mp4v-es", MkvPictureLogic.look(block(n))?.mime)
        assertEquals("video/mp43", MkvPictureLogic.look(block("DIV3"))?.mime)
        assertEquals("video/mp42", MkvPictureLogic.look(block("MP42"))?.mime)
        assertEquals("video/avc", MkvPictureLogic.look(block("H264"))?.mime)
        assertEquals("video/mjpeg", MkvPictureLogic.look(block("MJPG"))?.mime)
    }

    @Test fun `set-up data go to the decoder only when they are some`() {
        assertArrayEquals(marked, MkvPictureLogic.look(block("XVID", marked))?.setUp)
        assertNull(MkvPictureLogic.look(block("XVID", byteArrayOf(1, 2, 3, 4, 5, 6)))?.setUp)
        assertNull(MkvPictureLogic.look(block("XVID"))?.setUp)
    }

    @Test fun `Windows Media goes to the decoder of the app`() {
        assertEquals(AppPictureLogic.WMV2, MkvPictureLogic.look(block("WMV2"))?.mime); assertEquals(AppPictureLogic.MS1, MkvPictureLogic.look(block("MPG4"))?.mime)
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), MkvPictureLogic.look(block("WMV3", byteArrayOf(1, 2, 3, 4)))?.setUp)
    }

    @Test fun `what is not understood stays as it is`() {
        assertNull(MkvPictureLogic.look(block("VP60")))
        assertNull(MkvPictureLogic.look(block("H264", byteArrayOf(1, 100, 0, 31, -1, -31))))   // the other way of writing H.264
        assertNull(MkvPictureLogic.look(ByteArray(39)))
        assertNull(MkvPictureLogic.look(byteArrayOf(1, 100, 0, 31) + ByteArray(60)))
        assertNull(MkvPictureLogic.look(block("XVID").also { it[0] = 90 }))   // longer than the block
    }
}

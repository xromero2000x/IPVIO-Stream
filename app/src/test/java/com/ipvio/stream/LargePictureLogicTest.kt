package com.ipvio.stream

import com.ipvio.stream.LargePictureLogic.Decoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-694: movies in 4K that the decoder of the device does not name. */
class LargePictureLogicTest {
    @Test
    fun onlyAboveFullHd() {
        assertTrue(LargePictureLogic.large(3840, 1600)); assertTrue(LargePictureLogic.large(2560, 1080)); assertFalse(LargePictureLogic.large(1920, 1088)); assertFalse(LargePictureLogic.large(-1, -1))
    }

    @Test
    fun refusedOnlyWhenNoHardwareNamesTheSize() {
        assertTrue(LargePictureLogic.refused(listOf(Decoder(true, false), Decoder(false, true)))); assertFalse(LargePictureLogic.refused(listOf(Decoder(true, false), Decoder(true, true))))
        assertFalse("nothing known: tried as before", LargePictureLogic.refused(emptyList()))
    }

    @Test
    fun h264IsCountedForItself() {
        val m = PictureMemory(); m.h264GaveWay(); assertFalse(m.h264TooHeavy()); m.h264GaveWay(); assertTrue(m.h264TooHeavy()); m.h264Again(); assertFalse("the key in the settings", m.h264TooHeavy())
    }

    @Test
    fun lineWithoutANameOrAnAddress() =
        assertEquals("Picture: H.264 3840x2160, larger than the decoder names, a smaller version is played", LargePictureLogic.line("video/avc", 3840, 2160, true, true))
}

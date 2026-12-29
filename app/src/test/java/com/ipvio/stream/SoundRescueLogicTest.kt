package com.ipvio.stream

import com.ipvio.stream.SoundRescueLogic.Step
import org.junit.Assert.*
import org.junit.Test

/** T-655: the decoder inside the app takes over when the TV, the receiver or the device fails with the sound. */
class SoundRescueLogicTest {
    private fun step(output: Boolean = true, write: Boolean = false, played: Long = 0, fails: Int = 0, inApp: Boolean = false, rescued: Boolean = false, can: Boolean = true) =
        SoundRescueLogic.step(output, write, played, fails, inApp, rescued, can)

    @Test fun soundThatNeverStartsIsTakenOverAtOnce() {
        assertEquals(Step.RESCUE, step()); assertEquals("decoder of the device", Step.RESCUE, step(output = false)); assertEquals(Step.RESCUE, step(output = false, played = 90_000))
        assertEquals("the app cannot decode it", Step.USUAL, step(can = false))
    }

    @Test fun aReceiverSwitchedOffIsRetriedFirst() {
        assertEquals(Step.USUAL, step(write = true, played = 600_000)); assertEquals("switched to another input", Step.USUAL, step(played = 600_000))
        assertEquals("broke right after the start", Step.USUAL, step(write = true, played = 2_000)); assertEquals("and again", Step.RESCUE, step(write = true, played = 2_000, fails = 1))
        assertEquals("the next evening", Step.USUAL, step(write = true, played = 600_000, fails = 1))
    }

    @Test fun itNeverGoesRoundInCircles() {
        var inApp = false; var rescued = false; val seen = ArrayList<Step>()
        repeat(6) {
            val s = step(inApp = inApp, rescued = rescued); seen += s
            if (s == Step.RESCUE) { inApp = true; rescued = true } else if (s == Step.GIVE_BACK) inApp = false
        }
        assertEquals(listOf(Step.RESCUE, Step.GIVE_BACK, Step.USUAL, Step.USUAL, Step.USUAL, Step.USUAL), seen)
        assertEquals("rescued in an earlier title", Step.USUAL, step(inApp = true))
    }

    @Test fun onlyThisFormatIsTakenFromTheDevice() {
        val r = SoundRescue(); val can = { _: String -> true }
        assertFalse(r.blocksDevice("audio/ac3", can)); assertFalse(r.blocksOutput("audio/ac3", false))
        r.add("audio/ac3")
        assertTrue(r.blocksDevice("audio/ac3", can)); assertTrue(r.blocksOutput("audio/ac3", false))
        for (m in listOf("audio/eac3", "audio/mp4a-latm", "audio/vnd.dts")) { assertFalse(m, r.blocksDevice(m, can)); assertFalse(m, r.blocksOutput(m, false)) }
        assertFalse("decoded sound always passes", r.blocksOutput("audio/raw", true))
        r.add("audio/vnd.dts"); assertTrue("DTS-HD shares the decoder", r.inApp("audio/vnd.dts.hd")); r.add("audio/eac3"); assertTrue(r.inApp("audio/eac3-joc"))
        r.remove("audio/ac3"); assertFalse(r.inApp("audio/ac3")); assertTrue(r.inApp("audio/eac3")); assertFalse(r.inApp(null)); assertFalse(r.inApp("video/avc"))
    }

    @Test fun alwaysDecodeInTheAppHoldsForWhatATvCouldTake() {
        val r = SoundRescue().apply { set(true) }; val can = { m: String -> m != "audio/true-hd" }
        assertTrue(r.blocksOutput("audio/eac3", false)); assertTrue(r.blocksDevice("audio/eac3", can)); assertFalse(r.blocksOutput("audio/raw", true))
        assertFalse("AAC stays with the device", r.blocksDevice("audio/mp4a-latm", can)); assertFalse("nobody else could play it", r.blocksDevice("audio/true-hd", can))
        r.add("audio/ac3"); r.set(false); assertFalse("back to Automatic", r.blocksDevice("audio/ac3", can)); assertFalse(r.blocksOutput("audio/ac3", false))
    }

    @Test fun linesNameTheFormatOnly() {
        assertEquals("Sound: error 5001 with AC-3, decoded in the app now", SoundRescueLogic.line(Step.RESCUE, "audio/ac3", 5001))
        assertEquals("Sound: error 4003 with DTS in the app too", SoundRescueLogic.line(Step.GIVE_BACK, "audio/vnd.dts", 4003)); assertNull(SoundRescueLogic.line(Step.USUAL, "audio/ac3", 5001))
    }

    @Test fun theTextsExistInEveryLanguage() {
        Lang.registerDictionaries()
        for (key in listOf(SOUND_RESCUED, SOUND_IN_APP, NO_SOUND_HERE)) for (code in I18nCore.CODES - "de")
            assertTrue("$code $key", I18nCore.translate(key, I18nCore.CODES.indexOf(code)) != key)
        // The notice names the setting: it must read like the label in the settings
        for (code in I18nCore.CODES - "de") I18nCore.CODES.indexOf(code).let { assertTrue(code, I18nCore.translate("Tonausgabe", it) in I18nCore.translate(SOUND_IN_APP, it)) }
    }
}

package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-705: which devices "Automatic" treats as slow although they have more than 1.5 GB. */
class SlowCpuLogicTest {
    private fun info(vararg parts: String) = parts.withIndex().joinToString("\n") { (i, p) -> "processor\t: $i\nCPU implementer\t: 0x41\nCPU part\t: $p\n" }
    private fun slow(mb: Long, khz: Int, vararg parts: String) = SlowCpuLogic.slow(mb, SlowCpuLogic.parts(info(*parts)), khz)

    @Test fun entryLevelTvsWithTwoGigabytesAreSlow() {
        assertTrue(slow(1900, 0, "0xd03", "0xd03", "0xd03", "0xd03"))           // the clock is not told
        assertTrue(slow(1900, 1_100_000, "0xd05", "0xd05", "0xd05", "0xd05"))
        assertTrue(slow(1800, 1_512_000, "0xD03"))
    }

    @Test fun quickSticksAndUnknownDevicesKeepTheirLook() {
        assertFalse(slow(1900, 1_800_000, "0xd05", "0xd05"))
        assertFalse(slow(1900, 1_300_000, "0xd03", "0xd09"))   // big cores beside the small ones
        assertFalse(slow(2900, 1_100_000, "0xd03"))
        assertFalse(slow(0, 0, "0xd03"))
        assertFalse(SlowCpuLogic.slow(1900, SlowCpuLogic.parts("vendor_id : GenuineIntel"), 0))
    }

    @Test fun slowCoresGiveThePlainLookInAutomaticOnly() {
        val p = DevicePerfLogic.profile(DevicePerfLogic.AUTO, 1, slowCores = true)
        assertTrue(p.reduceVisuals); assertTrue(p.smallImages); assertFalse(p.keepHome)
        assertEquals(1, p.imageTier)
        assertFalse(DevicePerfLogic.profile(DevicePerfLogic.STRONG, 1, slowCores = true).reduceVisuals)
        assertFalse(DevicePerfLogic.profile(DevicePerfLogic.AUTO, 1).reduceVisuals)
    }
}

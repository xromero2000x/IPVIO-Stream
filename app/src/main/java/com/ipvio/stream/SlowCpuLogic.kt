package com.ipvio.stream

/**
 * T-705: is this a TV with slow cores? "Automatic" of "Device performance" knew the memory only, so an entry-level TV with 2 GB got every animation. Pure logic,
 * covered by SlowCpuLogicTest; read once in [DevicePerf].
 */
object SlowCpuLogic {
    /** Part numbers of the small cores of ARM: Cortex-A7, A53, A35, A55. */
    private val SMALL = setOf("0xc07", "0xd03", "0xd04", "0xd05")

    /** Up to this clock small cores are slow; sticks and boxes that feel quick run them at 1.7 GHz and more. */
    const val SLOW_KHZ = 1_550_000

    /** From here on the memory speaks for a strong device, whatever the cores are. */
    const val MAX_MB = 2048L

    fun parts(cpuinfo: String): Set<String> =
        cpuinfo.lineSequence().filter { it.startsWith("CPU part") }.map { it.substringAfter(':').trim().lowercase() }.toSet()

    /** [khz] = highest clock of the cores, 0 = the device does not say (common on TVs): small cores alone then count as slow. Cores of an unknown kind never do. */
    fun slow(totalMb: Long, parts: Set<String>, khz: Int): Boolean =
        totalMb in 1..MAX_MB && parts.isNotEmpty() && SMALL.containsAll(parts) && khz <= SLOW_KHZ
}

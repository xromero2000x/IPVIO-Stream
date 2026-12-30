package com.ipvio.stream

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** T-702: the speed test of the decoder inside the app: the clip, and what its result means. Pure rules (no Android), covered by AppSpeedLogicTest. */
object AppSpeedLogic {
    /** Length of the measured part. */
    const val TEST_MS = 8_000L
    /** Pictures before the measuring begins: the threads fill up. */
    const val WARM_UP = 12

    /** A film as `native/picture-decoder/packets.py` writes it. */
    class Clip(val kind: Int, val width: Int, val height: Int, val extra: ByteArray, val pieces: List<ByteArray>)

    /** Null when the file is not whole. */
    fun read(file: ByteArray): Clip? = runCatching {
        val b = ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN)
        fun bytes(n: Int): ByteArray { require(n in 0..b.remaining()); return ByteArray(n).also { b.get(it) } }
        val kind = b.int; val w = b.int; val h = b.int; b.int; b.int
        val extra = bytes(b.int)
        val pieces = ArrayList<ByteArray>()
        while (b.hasRemaining()) { val n = b.int; b.int; pieces += bytes(n) }
        require(pieces.isNotEmpty() && w > 0 && h > 0)
        Clip(kind, w, h, extra, pieces)
    }.getOrNull()

    enum class Verdict { SMOOTH, FEWER, TOO_SLOW }

    /**
     * [perSecond] = pictures decoded in a second while nothing else runs. A film has 24, but a heavy spot takes two to three times as long as the average and
     * the drawing, the sound and the system need their part. The limits come from the simulation in docs/audit/smoothness-hitachi-2026-12-30.md.
     */
    fun verdict(perSecond: Float): Verdict = if (perSecond >= 42f) Verdict.SMOOTH else if (perSecond >= 24f) Verdict.FEWER else Verdict.TOO_SLOW

    /** The sizes a decoder names, for the report: "1080p, 4K"; "–" when there is none. */
    fun sizes(hd: Boolean, full: Boolean, uhd: Boolean): String =
        listOfNotNull("720p".takeIf { hd && !full }, "1080p".takeIf { full }, "4K".takeIf { uhd }).joinToString(", ").ifEmpty { "–" }
}

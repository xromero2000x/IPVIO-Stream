package com.ipvio.stream

/**
 * T-655: the sound goes compressed to the TV or receiver, else to the decoder of the device, else to the decoder inside the app. When one of the
 * first two ways reports an error, the title ended although the third could play it. Pure rules (no Android), covered by SoundRescueLogicTest.
 */
object SoundRescueLogic {
    /** Media3 error codes of the sound output: opened or written to, plain or offloaded. */
    const val OPEN_FAILED = 5001
    const val WRITE_FAILED = 5002
    const val OFFLOAD_WRITE_FAILED = 5003
    const val OFFLOAD_OPEN_FAILED = 5004

    /** Sound that played this long shows that the way works: the TV or receiver was switched off or over, which an ordinary retry repairs. */
    const val WORKS_MS = 30_000L

    fun outputError(code: Int): Boolean = code in OPEN_FAILED..OFFLOAD_OPEN_FAILED

    /** Formats a TV or receiver can take compressed. Only for these silence without an error is likely, so only they get the line in the audio menu. */
    fun compressed(mime: String?): Boolean = SoundRescue.key(mime) in setOf("AC-3", "E-AC-3", "DTS", "TrueHD")

    enum class Step {
        /** The decoder inside the app takes this format from now on. */
        RESCUE,
        /** As before this rule: the ordinary retry or another sound track. */
        USUAL,
        /** The decoder inside the app failed too: the format goes back to the usual ways. */
        GIVE_BACK
    }

    /**
     * [output] = an error of the sound output, else of a decoder. [write] = it broke while playing. [playedMs] = how long the title had played,
     * [failsBefore] = output errors of this title that were left to the ordinary retry, [inApp] = the format is decoded in the app already,
     * [rescued] = since this title, [can] = the app can decode it.
     */
    fun step(output: Boolean, write: Boolean, playedMs: Long, failsBefore: Int, inApp: Boolean, rescued: Boolean, can: Boolean): Step = when {
        inApp -> if (rescued) Step.GIVE_BACK else Step.USUAL
        rescued || !can -> Step.USUAL
        !output -> Step.RESCUE
        playedMs >= WORKS_MS || (write && failsBefore == 0) -> Step.USUAL
        else -> Step.RESCUE
    }

    /** Line for Diagnostics. */
    fun line(step: Step, mime: String?, code: Int): String? = when (step) {
        Step.RESCUE -> "Sound: error $code with " + SoundRescue.key(mime) + ", decoded in the app now"
        Step.GIVE_BACK -> "Sound: error $code with " + SoundRescue.key(mime) + " in the app too"
        Step.USUAL -> null
    }
}

/**
 * T-655: the sound formats that only the decoder inside the app may take, until the app is closed. Written on the main thread, read by the players
 * on their own threads each time they choose a sound track.
 */
class SoundRescue {
    @Volatile private var formats: Set<String> = emptySet()

    /** "Always decode in the app". */
    @Volatile var always = false

    fun inApp(mime: String?): Boolean = mime != null && key(mime) in formats
    @Synchronized fun add(mime: String) { formats = formats + key(mime) }
    @Synchronized fun remove(mime: String) { formats = formats - key(mime) }

    /** The setting was changed by hand: a new start for every format. */
    @Synchronized fun set(always: Boolean) { this.always = always; formats = emptySet() }

    /** Whether the TV or receiver may not take this format compressed. PCM always may. */
    fun blocksOutput(mime: String?, pcm: Boolean): Boolean = !SoundModeLogic.sinkSupports(always || inApp(mime), pcm)

    /** Whether the decoder of the device may not take this format; [can] = the app can decode it. */
    fun blocksDevice(mime: String, can: (String) -> Boolean): Boolean =
        inApp(mime) || (always && SoundRescueLogic.compressed(mime) && can(mime))

    companion object {
        val app = SoundRescue()
        /** The kinds of one format share a decoder: E-AC-3 with Atmos, DTS and DTS-HD. */
        fun key(mime: String?): String = if (mime?.startsWith("audio/") == true) AudioCheckLogic.codec(mime) else "unknown"
    }
}

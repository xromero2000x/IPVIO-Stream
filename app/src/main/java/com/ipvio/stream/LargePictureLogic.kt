package com.ipvio.stream

/** T-694: movies above Full HD that the decoder of the device cannot follow. Pure rules (no Android), covered by LargePictureLogicTest. */
object LargePictureLogic {
    class Decoder(val hardware: Boolean, val fits: Boolean)

    /** Larger than Full HD, with room for the odd sizes of films. */
    fun large(width: Int, height: Int): Boolean = width > 1920 || height > 1200

    /** The device says no: it has decoders for the format, but none in hardware for this size. In software 4K is far too slow. */
    fun refused(all: List<Decoder>): Boolean = all.isNotEmpty() && all.none { it.hardware && it.fits }

    /** So many movies in 4K with H.264 had to give way until the next one is not tried any more, until the app is closed. HEVC is counted apart. */
    const val TRIES = 2

    fun line(mime: String?, width: Int, height: Int, refused: Boolean, other: Boolean): String =
        "Picture: " + NoPictureLogic.format(mime) + " ${width}x$height, " + (if (refused) "larger than the decoder names" else "too heavy here before") +
            (if (other) ", a smaller version is played" else ", no smaller version, tried")
}

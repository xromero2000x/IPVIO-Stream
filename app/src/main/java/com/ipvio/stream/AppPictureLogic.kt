package com.ipvio.stream

/**
 * T-692, T-695: which pictures and sounds the decoder inside the app ([AppCodec]) plays. TVs often have no decoder for XviD/DivX, DivX 3, WMV and H.264 with
 * 10 bit, or name one that fails on real films. Small pictures of these kinds cost little, so the app decodes them itself. Pure rules (no Android), covered
 * by AppPictureLogicTest.
 */
object AppPictureLogic {
    // Names of the app itself: no decoder of a device is asked for them
    const val MS1 = "video/x-app-msmpeg4v1"
    const val WMV1 = "video/x-app-wmv1"
    const val WMV2 = "video/x-app-wmv2"
    const val WMV3 = "video/x-app-wmv3"
    const val WMA1 = "audio/x-app-wmav1"
    const val WMA2 = "audio/x-app-wmav2"
    const val WMA_PRO = "audio/x-app-wmapro"
    const val VC1 = "video/wvc1"
    const val H264 = "video/avc"

    /** Position in the list CODECS of native/picture-decoder/decoder.c. */
    private val KINDS = mapOf(
        "video/mp4v-es" to 0, "video/divx" to 0, MS1 to 1, "video/mp42" to 2, "video/mp43" to 3, WMV1 to 4, WMV2 to 5, WMV3 to 6, VC1 to 7, H264 to 8,
        WMA1 to 9, WMA2 to 10, WMA_PRO to 11
    )

    fun kind(mime: String?): Int? = KINDS[mime]
    fun isSound(mime: String?): Boolean = (kind(mime) ?: 0) >= 9

    /** Up to 1280 x 768. */
    const val SMALL = 1_000_000L
    /** Up to 1920 x 1200; the same limit stands in decoder.c. */
    const val LARGEST = 1920L * 1200

    enum class Answer {
        NO,
        /** The app decodes it, before the device. */
        YES,
        /** Larger than what surely runs smoothly, but nothing else can show it. */
        TRY
    }

    /** [device] = whether a decoder of the device can be used: for H.264 one that names this kind of picture, else any for the format. */
    fun answer(mime: String?, codecs: String?, depth: Int, width: Int, height: Int, turned: Boolean, locked: Boolean, device: () -> Boolean): Answer {
        if (kind(mime) == null || isSound(mime) || turned || locked) return Answer.NO
        val pixels = if (width > 0 && height > 0) width.toLong() * height else 0L
        if (mime == H264) return if (NoPictureLogic.tenBit(codecs, depth) && pixels in 1..SMALL && !device()) Answer.YES else Answer.NO
        return when {
            pixels <= SMALL -> Answer.YES
            pixels > LARGEST || device() -> Answer.NO
            else -> Answer.TRY
        }
    }

    /** Only H.264 with 10 bit needs more than one processor core. */
    fun threads(mime: String?, cores: Int): Int = if (mime == H264) cores.coerceIn(1, 4) else 1

    /** These have B pictures, but an AVI gives them the times of the order in the file: the earliest open time belongs to the next picture shown. */
    fun timesByOrder(mime: String?): Boolean = mime == WMV3 || mime == VC1

    /** The width on the screen: pixels are not always square. [file] = what the file says, else the picture itself ([num]:[den]). */
    fun shownWidth(width: Int, file: Float, num: Long, den: Long): Int {
        val ratio = if (file > 0f && file != 1f) file else if (num > 0 && den > 0) num.toFloat() / den else 1f
        return if (ratio in 0.25f..4f) Math.round(width * ratio) else width
    }

    /**
     * The picture is too much for the device: pictures that no other one needs are then left out. True once, after two windows of [WINDOW] pictures in a row
     * in which a tenth came too late; a jump or a short load alone does not count.
     */
    class Relief {
        private var shown = 0
        private var late = 0
        private var bad = 0
        fun look(shownPictures: Int, latePictures: Int): Boolean {
            if (shownPictures < shown || latePictures < late) { shown = shownPictures; late = latePictures; bad = 0; return false }
            val all = shownPictures - shown + latePictures - late
            if (all < WINDOW) return false
            bad = if ((latePictures - late) * 10 >= all) bad + 1 else 0
            shown = shownPictures; late = latePictures
            return bad == 2
        }
    }

    const val WINDOW = 50
}

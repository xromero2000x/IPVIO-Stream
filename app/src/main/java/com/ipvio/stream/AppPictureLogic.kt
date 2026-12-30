package com.ipvio.stream

/**
 * T-692, T-695: which pictures and sounds the decoder inside the app ([AppCodec]) plays. TVs often have no decoder for XviD/DivX, DivX 3, WMV and H.264 with
 * 10 bit, or name one that fails on real films. Small pictures of these kinds cost little, so the app decodes them itself. Pure rules (no Android), covered
 * by AppPictureLogicTest. T-696: up to Full HD it is also the net below the decoders of the device.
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
    const val HEVC = "video/hevc"
    const val VP9 = "video/x-vnd.on2.vp9"
    const val MPEG2 = "video/mpeg2"

    /** Position in the list CODECS of native/picture-decoder/decoder.c. */
    private val KINDS = mapOf(
        "video/mp4v-es" to 0, "video/divx" to 0, MS1 to 1, "video/mp42" to 2, "video/mp43" to 3, WMV1 to 4, WMV2 to 5, WMV3 to 6, VC1 to 7, H264 to 8,
        WMA1 to 9, WMA2 to 10, WMA_PRO to 11, HEVC to 12, VP9 to 13, MPEG2 to 14
    )

    fun kind(mime: String?): Int? = KINDS[mime]
    fun isSound(mime: String?): Boolean = (kind(mime) ?: 0) in 9..11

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

    /** T-696: formats that nearly every device decodes better. The app takes them only when the device cannot. */
    private val MODERN = setOf(H264, HEVC, VP9, MPEG2)

    /**
     * [device] = whether a decoder of the device can be used: for a picture with 10 bit one that names this kind of picture, else any for the format.
     * [taken] = the decoder of the device failed on this very stream (T-696), so the app takes over what is not larger than Full HD.
     */
    fun answer(mime: String?, codecs: String?, depth: Int, width: Int, height: Int, turned: Boolean, locked: Boolean, taken: Boolean = false, device: () -> Boolean): Answer {
        if (kind(mime) == null || isSound(mime) || turned || locked) return Answer.NO
        val pixels = if (width > 0 && height > 0) width.toLong() * height else 0L
        if (mime in MODERN) {
            if (pixels !in 1..LARGEST) return Answer.NO
            if (taken) return Answer.YES
            val deep = NoPictureLogic.tenBit(codecs, depth)
            // Android asks every TV for a decoder for normal H.264: one that is missing here is a mistake of the question
            if ((mime == H264 && !deep) || device()) return Answer.NO
            return if (deep && pixels > SMALL) Answer.TRY else Answer.YES
        }
        return when {
            pixels <= SMALL -> Answer.YES
            pixels > LARGEST -> Answer.NO
            taken -> Answer.YES
            device() -> Answer.NO
            else -> Answer.TRY
        }
    }

    /** Whether a decoder that names the profiles [named] can show a picture with 10 bit of the profile [wanted]; HDR has profiles of its own for the same picture. */
    fun deepProfile(mime: String?, wanted: Int, named: List<Int>): Boolean = named.isEmpty() || when (mime) {
        HEVC -> named.any { it == 2 || it == 0x1000 || it == 0x2000 }
        VP9 -> named.any { it == wanted || it == wanted shl 10 || it == wanted shl 12 }
        else -> wanted in named
    }

    /** The formats of today need more than one processor core. */
    fun threads(mime: String?, cores: Int): Int = if (mime in MODERN && mime != MPEG2) cores.coerceIn(1, 4) else 1

    /** These have B pictures, but an AVI gives them the times of the order in the file: the earliest open time belongs to the next picture shown. */
    fun timesByOrder(mime: String?): Boolean = mime == WMV3 || mime == VC1

    /** The width on the screen: pixels are not always square. [file] = what the file says, else the picture itself ([num]:[den]). */
    fun shownWidth(width: Int, file: Float, num: Long, den: Long): Int {
        val ratio = if (file > 0f && file != 1f) file else if (num > 0 && den > 0) num.toFloat() / den else 1f
        return if (ratio in 0.25f..4f) Math.round(width * ratio) else width
    }

    /** T-697: what the app leaves out when the pictures come too late. */
    enum class Step {
        ALL,
        /** No smoothing of the edges in pictures that no other picture needs: hardly visible. */
        PLAIN,
        /** These pictures are left out, about every second one. */
        HALF,
        /** Still too late: this device cannot show the picture. */
        TOO_MUCH
    }

    /**
     * Goes one [Step] down after two windows of [WINDOW] pictures in a row in which a tenth came too late; a jump or a short load alone does not count.
     * Far too late (four tenths): straight to [Step.HALF], and only then, after that, to [Step.TOO_MUCH]: half a film with small gaps is better than none.
     */
    class Relief {
        var step = Step.ALL; private set
        private var shown = 0
        private var late = 0
        private var bad = 0
        private var far = 0

        /** True when [step] has just changed. */
        fun look(shownPictures: Int, latePictures: Int): Boolean {
            if (shownPictures < shown || latePictures < late) { shown = shownPictures; late = latePictures; bad = 0; far = 0; return false }
            val all = shownPictures - shown + latePictures - late
            if (all < WINDOW) return false
            val missed = latePictures - late
            bad = if (missed * 10 >= all) bad + 1 else 0
            far = if (missed * 10 >= all * 4) far + 1 else 0
            shown = shownPictures; late = latePictures
            val next = when (step) {
                Step.ALL -> if (far >= 2) Step.HALF else if (bad >= 2) Step.PLAIN else null
                Step.PLAIN -> if (bad >= 2) Step.HALF else null
                Step.HALF -> if (far >= 2) Step.TOO_MUCH else null
                Step.TOO_MUCH -> null
            } ?: return false
            step = next; bad = 0; far = 0
            return true
        }
    }

    const val WINDOW = 50
}

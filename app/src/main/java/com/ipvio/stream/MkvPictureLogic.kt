package com.ipvio.stream

/**
 * T-662: MKV files made from an AVI. Their picture format is written in the way of an AVI: a header of 40 bytes with a four-letter name, then the
 * set-up data. Media3 understands only a few of these names and calls XviD "unknown", so the film had no picture. Pure rules (no Android), covered by
 * MkvPictureLogicTest; used by [MkvPictures].
 */
object MkvPictureLogic {
    /** [setUp] = what the decoder needs before the first picture; null = the pictures bring it themselves. */
    class Found(val kind: AviSoundLogic.Picture, val mime: String, val setUp: ByteArray?)

    fun isHeader(b: ByteArray): Boolean = b.size >= HEAD && AviIndexLogic.u32(b, 0) in HEAD.toLong()..b.size.toLong()

    /** [b] = the set-up block of the track as it stands in the file. */
    fun look(b: ByteArray): Found? {
        if (!isHeader(b)) return null
        val name = String(b, 16, 4, Charsets.ISO_8859_1)
        val setUp = AviSoundLogic.setUp(b)
        return when (val kind = AviSoundLogic.picture(name)) {
            null -> null
            AviSoundLogic.Picture.MPEG4 -> Found(kind, "video/mp4v-es", setUp)
            // Another way of writing H.264 needs the pictures rewritten; the usual programs do not make such files
            AviSoundLogic.Picture.H264 -> if (b.size > HEAD + 4 && setUp == null) null else Found(kind, "video/avc", setUp)
            AviSoundLogic.Picture.MS -> Found(kind, if (AviSoundLogic.isMp42(name)) "video/mp42" else AviSoundLogic.windows(name) ?: "video/mp43", null)
            AviSoundLogic.Picture.WMV -> Found(kind, AviSoundLogic.windows(name)!!, if (b.size > HEAD) b.copyOfRange(HEAD, b.size) else null)
            AviSoundLogic.Picture.WHOLE -> Found(kind, "video/mjpeg", null)
        }
    }

    private const val HEAD = 40
}

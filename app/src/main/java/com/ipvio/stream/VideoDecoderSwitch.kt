package com.ipvio.stream

import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector

/**
 * T-677: the decoders of the main player, taken over from the original project. Normally the order of Media3; for one address the software
 * decoders of the device for the picture come first, the others stay behind them. It counts when the next decoder is made.
 */
@OptIn(UnstableApi::class)
class VideoDecoderSwitch(private val base: MediaCodecSelector = MediaCodecSelector.DEFAULT) : MediaCodecSelector {
    /** Written on the main thread, read on the playback thread. */
    @Volatile private var software = false
    /** T-696: the decoder inside the app, as the last net. */
    val app = AppPictureLoad()
    private var url: String? = null

    fun useSoftware(forUrl: String) { url = forUrl; software = true }

    /** The stream [newUrl] opens. True = the software decoder was on for another one: it is off now, and the player has to be stopped first. */
    fun opens(newUrl: String?): Boolean {
        app.opens(newUrl)
        if (!software || newUrl == url) return false
        software = false; url = null
        return true
    }

    override fun getDecoderInfos(mimeType: String, requiresSecureDecoder: Boolean, requiresTunnelingDecoder: Boolean): List<MediaCodecInfo> {
        val all = base.getDecoderInfos(mimeType, requiresSecureDecoder, requiresTunnelingDecoder)
        return if (software && MimeTypes.isVideo(mimeType)) all.sortedBy { if (it.softwareOnly) 0 else 1 } else all
    }
}

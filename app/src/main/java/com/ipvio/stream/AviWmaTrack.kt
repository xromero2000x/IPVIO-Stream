package com.ipvio.stream

import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.TrackOutput
import java.nio.ByteBuffer

/** T-692: the WMA sound of an AVI. The extractor was told a format it knows; the player gets the real one with what [AppSoundDecoder] needs. */
@OptIn(UnstableApi::class)
class AviWmaTrack(private val out: TrackOutput, private val wma: AviSoundLogic.Wma) : TrackOutput by out {
    override fun format(format: Format) = out.format(
        format.buildUpon().setSampleMimeType(wma.mime).setAverageBitrate(wma.bitRate)
            .setInitializationData(listOf(wma.setUp, ByteBuffer.allocate(4).putInt(wma.bytes).array())).build()
    )
}

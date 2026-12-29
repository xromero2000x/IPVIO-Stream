package com.ipvio.stream

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ForwardingExtractorInput
import androidx.media3.extractor.TrackOutput

/**
 * T-662: gives the picture of an MKV made from an AVI its real format ([MkvPictureLogic]) and, as such files have the times of the AVI, the right order
 * ([AviPictureTrack]). All other tracks and files are not touched. Used by [CuelessMkvExtractor].
 */
@OptIn(UnstableApi::class)
class MkvPictures(private val note: (String) -> Unit) {
    /** The set-up block read last; it stands inside its track, and the track is announced right behind it. */
    private var block: ByteArray? = null
    private var done = false
    private val pictures = ArrayList<AviPictureTrack>()

    /** The input as the extractor reads it: watched until the tracks are known. */
    fun input(input: ExtractorInput): ExtractorInput = if (done) input else object : ForwardingExtractorInput(input) {
        override fun readFully(target: ByteArray, offset: Int, length: Int) {
            super.readFully(target, offset, length)
            if (offset == 0 && length == target.size && MkvPictureLogic.isHeader(target)) block = target
        }
    }

    fun track(output: ExtractorOutput, id: Int, type: Int): TrackOutput {
        val t = output.track(id, type)
        val found = if (type == C.TRACK_TYPE_VIDEO) block?.let(MkvPictureLogic::look) else null
        block = null
        if (found == null) return t
        // The track says how it is written only with its format
        return object : TrackOutput by t {
            private var to: TrackOutput = t
            override fun format(format: Format) {
                if (to === t && (format.sampleMimeType == MimeTypes.VIDEO_UNKNOWN || format.sampleMimeType == MimeTypes.VIDEO_DIVX)) {
                    note("MKV: made from an AVI, picture " + found.mime)
                    to = AviPictureTrack(t, found.kind) { f ->
                        f.buildUpon().setSampleMimeType(found.mime).setInitializationData(found.setUp?.let { listOf(it) } ?: emptyList()).build()
                    }.also { pictures += it }
                }
                to.format(format)
            }
            override fun sampleData(input: androidx.media3.common.DataReader, length: Int, allowEndOfInput: Boolean, sampleDataPart: Int) =
                to.sampleData(input, length, allowEndOfInput, sampleDataPart)
            override fun sampleData(data: androidx.media3.common.util.ParsableByteArray, length: Int, sampleDataPart: Int) =
                to.sampleData(data, length, sampleDataPart)
            override fun sampleMetadata(timeUs: Long, flags: Int, size: Int, offset: Int, cryptoData: TrackOutput.CryptoData?) =
                to.sampleMetadata(timeUs, flags, size, offset, cryptoData)
        }
    }

    fun tracksDone() { done = true; block = null }
    fun jumped() = pictures.forEach { it.jumped() }
    fun finish() = pictures.forEach { it.finish() }
}

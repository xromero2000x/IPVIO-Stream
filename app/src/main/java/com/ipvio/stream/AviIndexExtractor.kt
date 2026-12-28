package com.ipvio.stream

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.ForwardingExtractorInput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.avi.AviExtractor
import androidx.media3.extractor.text.SubtitleParser
import java.io.EOFException

/**
 * T-653: AVI files whose header is wrong about the index ([AviIndexLogic]). The normal extractor does all the work; this wrapper corrects the
 * mark in the header while it is read: index announced but missing, or file incomplete = play without it (no jumps); index there but not
 * announced = use it. A file whose header is right is read with the same requests as before. An AVI has no times in its data, so the search of
 * [CuelessMkvExtractor] cannot be used here.
 */
@OptIn(UnstableApi::class)
class AviIndexExtractor(private var delegate: Extractor, private val fresh: () -> Extractor, private val note: (String) -> Unit) : Extractor {
    private lateinit var out: ExtractorOutput
    private var length = C.LENGTH_UNSET.toLong()
    /** The seek map is out: header and index are done. */
    private var mapped = false
    private var looked = false
    /** The mark the extractor gets to see; null = as in the file. */
    private var mark: Boolean? = null
    private var probe = -1L
    private var chunks = 0

    override fun sniff(input: ExtractorInput): Boolean = delegate.sniff(input)

    override fun init(output: ExtractorOutput) {
        out = object : ExtractorOutput by output {
            override fun seekMap(seekMap: SeekMap) { mapped = true; output.seekMap(seekMap) }
        }
        delegate.init(out)
    }

    override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int {
        if (input.length != C.LENGTH_UNSET.toLong()) length = input.length
        if (!looked && input.position == 0L) { looked = true; look(input) }
        if (probe >= 0L) return probe(input, seekPosition)
        val m = mark
        try {
            val r = delegate.read(if (m != null && !mapped) Marked(input, m) else input, seekPosition)
            // The extractor looks for the announced index behind the end of the file
            if (r == Extractor.RESULT_SEEK && !mapped && mark != false && length > 0 && seekPosition.position + 8 > length) return missing(seekPosition)
            return r
        } catch (e: EOFException) {
            if (!mapped && mark != false) return missing(seekPosition)
            // An incomplete file ends in the middle of a picture. With a known length a lost connection is another error, so this is its end
            if (mapped && length > 0) return Extractor.RESULT_END_OF_INPUT
            throw e
        }
    }

    override fun seek(position: Long, timeUs: Long) = delegate.seek(position, timeUs)

    override fun release() = delegate.release()

    override fun getUnderlyingImplementation(): Extractor = delegate.underlyingImplementation

    private fun look(input: ExtractorInput) {
        val b = ByteArray(AviIndexLogic.HEAD)
        var n = 0
        while (n < b.size) {
            val r = input.peek(b, n, b.size - n)
            if (r == C.RESULT_END_OF_INPUT) break
            n += r
        }
        input.resetPeekPosition()
        val h = AviIndexLogic.head(b, n, length)
        when (h.kind) {
            AviIndexLogic.Kind.AS_IT_IS -> {}
            AviIndexLogic.Kind.LOOK -> probe = h.end
            AviIndexLogic.Kind.NO_INDEX -> {
                mark = false
                note(if (h.cut) "AVI: incomplete file, played as far as it goes" else if (h.announced) MISSING else "AVI: no index")
            }
        }
    }

    /** Looks for an index the header does not announce. */
    private fun probe(input: ExtractorInput, seekPosition: PositionHolder): Int {
        if (input.position != probe) { seekPosition.position = probe; return Extractor.RESULT_SEEK }
        val b = ByteArray(8)
        if (!input.readFully(b, 0, 8, true)) return again(false, seekPosition)
        if (AviIndexLogic.isId(b, 0, "idx1")) { note("AVI: index used that the header does not announce"); return again(true, seekPosition) }
        probe += 8 + AviIndexLogic.u32(b, 4)
        if (++chunks >= AviIndexLogic.MAX_CHUNKS || probe + 8 > length) { note("AVI: no index"); return again(false, seekPosition) }
        seekPosition.position = probe
        return Extractor.RESULT_SEEK
    }

    private fun missing(seekPosition: PositionHolder): Int { note(MISSING); return again(false, seekPosition) }

    /** From the start with the corrected mark. A new extractor, because the old one does not read its header twice; the tracks stay the same. */
    private fun again(index: Boolean, seekPosition: PositionHolder): Int {
        mark = index
        probe = -1L
        delegate.release()
        delegate = fresh().also { it.init(out) }
        seekPosition.position = 0L
        return Extractor.RESULT_SEEK
    }

    private class Marked(input: ExtractorInput, private val index: Boolean) : ForwardingExtractorInput(input) {
        override fun readFully(target: ByteArray, offset: Int, length: Int) {
            val i = AviIndexLogic.FLAG_AT - position
            super.readFully(target, offset, length)
            if (i in 0 until length) { val at = offset + i.toInt(); target[at] = AviIndexLogic.withMark(target[at], index) }
        }
    }

    /** Extractors as by [inner]; only the AVI one gets the wrapper. Settings are passed on. */
    class Factory(private val inner: ExtractorsFactory, private val note: (String) -> Unit = Diag::note) : ExtractorsFactory {
        override fun createExtractors(): Array<Extractor> = wrap { inner.createExtractors() }
        override fun createExtractors(uri: Uri, responseHeaders: Map<String, List<String>>): Array<Extractor> =
            wrap { inner.createExtractors(uri, responseHeaders) }
        override fun experimentalSetTextTrackTranscodingEnabled(enabled: Boolean): ExtractorsFactory {
            inner.experimentalSetTextTrackTranscodingEnabled(enabled); return this
        }
        override fun setSubtitleParserFactory(f: SubtitleParser.Factory): ExtractorsFactory {
            inner.setSubtitleParserFactory(f); return this
        }
        override fun experimentalSetCodecsToParseWithinGopSampleDependencies(codecs: Int): ExtractorsFactory {
            inner.experimentalSetCodecsToParseWithinGopSampleDependencies(codecs); return this
        }
        override fun setParseHagcMetadata(parse: Boolean): ExtractorsFactory {
            inner.setParseHagcMetadata(parse); return this
        }
        private fun wrap(make: () -> Array<Extractor>): Array<Extractor> {
            val a = make()
            return Array(a.size) { i -> if (isAvi(a[i])) AviIndexExtractor(a[i], { make().first(::isAvi) }, note) else a[i] }
        }
        private fun isAvi(e: Extractor) = e.underlyingImplementation is AviExtractor
    }

    private companion object { const val MISSING = "AVI: the announced index is missing, played without it" }
}

package com.ipvio.stream

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.text.SubtitleParser
import java.lang.ref.WeakReference

/**
 * T-706: Android side of [FilmRateMachine]. Main thread only. Like [LiveRate] it uses the display mode of the window; what it knows about the display is kept in
 * "ipvio_display", which belongs to this device and is not part of a backup.
 */
object FilmRate {
    private const val PREFS = "ipvio_display"
    private val h = Handler(Looper.getMainLooper())
    private val timers = HashMap<String, Runnable>()
    private var app: Context? = null
    private var act = WeakReference<Activity>(null)
    private var switch: FilmRateSwitch? = null

    private val machine = FilmRateMachine(object : FilmRateMachine.Screen {
        private fun display() = act.get()?.window?.decorView?.display
        private fun prefs() = app!!.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        override fun current() = display()?.mode?.let { DisplayRate.dMode(it) }
        override fun modes() = display()?.supportedModes?.map { DisplayRate.dMode(it) } ?: emptyList()
        override fun ask(id: Int) { act.get()?.window?.let { DisplayRate.setMode(it, id) } }
        override fun hold(on: Boolean) { switch?.hold(if (on) FilmRateLogic.HOLD_MAX_MS else 0L) }
        override fun load() = prefs().let {
            FilmRateMachine.Known(it.getInt("film_tv", 0), it.getBoolean("film_ok", false), it.getInt("film_bad", 0), it.getInt("film_missed", 0), it.getBoolean("film_trial", false))
        }
        override fun save(k: FilmRateMachine.Known) {
            prefs().edit().putInt("film_tv", k.tv).putBoolean("film_ok", k.ok).putInt("film_bad", k.bad).putInt("film_missed", k.missed).putBoolean("film_trial", k.trial).apply()
        }
        override fun note(line: String) = Diag.note(line)
        override fun later(key: String, ms: Long, run: () -> Unit) {
            cancel(key)
            val r = Runnable { timers.remove(key); runCatching(run) }
            timers[key] = r
            h.postDelayed(r, ms)
        }
        override fun cancel(key: String) { timers.remove(key)?.let { h.removeCallbacks(it) } }
    })

    /** A movie or an episode begins to load in the player of [to]. [started] = whether it plays already, asked when its rate is known. */
    fun opened(a: Activity?, to: FilmRateSwitch, started: () -> Boolean) {
        val ok = a != null && LiveRate.allowed(a)
        to.look()
        to.on = ok
        if (a == null || !ok) { if (machine.ours) closed(); return }
        app = a.applicationContext; act = WeakReference(a); switch = to
        runCatching { machine.opened() }
        to.onRate = { fps -> h.post { if (switch === to && to.on) runCatching { machine.tell(fps, started()) }.onFailure { to.hold(0L) } } }
    }

    /** The title plays now. */
    fun playing() { if (machine.ours) runCatching { machine.playing() } }

    /** The player screen closes, or a channel opens in it. */
    fun closed() {
        switch?.let { it.on = false; it.onRate = null }
        runCatching { machine.closed() }
        switch = null
    }

    fun stopped() { runCatching { machine.stopped() } }
    fun back() { runCatching { machine.back() } }

    /** The setting was changed by hand; choosing "Automatic" also forgets earlier bad signs. */
    fun chosen(a: Activity?) { closed(); if (a != null && LiveRate.allowed(a)) { app = a.applicationContext; runCatching { machine.forget() } } }
}

/** T-706: reads the times of the first pictures of a movie or an episode while it loads. MKV files do not say how many pictures a second they have. */
@OptIn(UnstableApi::class)
class FilmRateExtractor(private val inner: Extractor, private val switch: FilmRateSwitch) : Extractor {
    private var done = false
    private val tracks = ArrayList<Times>()

    private inner class Times(private val to: TrackOutput) : TrackOutput by to {
        val times = LongArray(FilmRateLogic.PICTURES)
        var n = 0
        // Kotlin's "by" does not forward the default methods of a Java interface
        override fun durationUs(durationUs: Long) = to.durationUs(durationUs)
        override fun sampleMetadata(timeUs: Long, flags: Int, size: Int, offset: Int, cryptoData: TrackOutput.CryptoData?) {
            to.sampleMetadata(timeUs, flags, size, offset, cryptoData)
            if (done) return
            times[n++] = timeUs
            if (n < times.size) return
            n = 0
            val fps = FilmRateLogic.measure(times)
            if (fps > 0f) { done = true; switch.found(fps) }
        }
    }

    override fun sniff(input: ExtractorInput): Boolean = inner.sniff(input)
    override fun getSniffFailureDetails() = inner.sniffFailureDetails
    override fun init(output: ExtractorOutput) = inner.init(object : ExtractorOutput by output {
        override fun track(id: Int, type: Int): TrackOutput {
            val t = output.track(id, type)
            if (type != C.TRACK_TYPE_VIDEO) return t
            return synchronized(tracks) { Times(t).also { tracks.add(it) } }
        }
    })
    override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int = inner.read(input, seekPosition)
    override fun seek(position: Long, timeUs: Long) { tracks.forEach { it.n = 0 }; inner.seek(position, timeUs) }
    override fun release() = inner.release()
    override fun getUnderlyingImplementation(): Extractor = inner.underlyingImplementation

    /** Same shape as [TsSpliceExtractor.Factory]; channels get the extractors as they are. */
    class Factory(private val inner: ExtractorsFactory, private val switch: FilmRateSwitch) : ExtractorsFactory {
        override fun createExtractors(): Array<Extractor> = wrap(inner.createExtractors())
        override fun createExtractors(uri: Uri, responseHeaders: Map<String, List<String>>): Array<Extractor> = wrap(inner.createExtractors(uri, responseHeaders))
        override fun experimentalSetTextTrackTranscodingEnabled(enabled: Boolean): ExtractorsFactory { inner.experimentalSetTextTrackTranscodingEnabled(enabled); return this }
        override fun setSubtitleParserFactory(f: SubtitleParser.Factory): ExtractorsFactory { inner.setSubtitleParserFactory(f); return this }
        override fun experimentalSetCodecsToParseWithinGopSampleDependencies(codecs: Int): ExtractorsFactory {
            inner.experimentalSetCodecsToParseWithinGopSampleDependencies(codecs); return this
        }
        override fun setParseHagcMetadata(parse: Boolean): ExtractorsFactory { inner.setParseHagcMetadata(parse); return this }
        private fun wrap(a: Array<Extractor>) = if (!switch.on) a else Array<Extractor>(a.size) { FilmRateExtractor(a[it], switch) }
    }
}

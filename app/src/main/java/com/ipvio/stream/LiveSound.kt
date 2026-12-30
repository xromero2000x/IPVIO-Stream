package com.ipvio.stream

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import java.nio.ByteBuffer

/** T-723: the sound of a player: whether it can run at another speed, and whether a change of the speed gets a soft seam ([on], a channel). */
@OptIn(UnstableApi::class)
class LiveSound : AnalyticsListener {
    @Volatile var on = false
    /** Decoded sound: undecoded sound for a receiver (AC-3) and tunneling know one speed only. */
    @Volatile var plain = false
        private set

    override fun onAudioTrackInitialized(eventTime: AnalyticsListener.EventTime, audioTrackConfig: AudioSink.AudioTrackConfig) {
        plain = audioTrackConfig.encoding == C.ENCODING_PCM_16BIT && !audioTrackConfig.tunneling && !audioTrackConfig.offload
    }
}

/** Media3's chain (levelling, silence, speed) with [SeamProcessor] behind the speed. */
@OptIn(UnstableApi::class)
class LiveSoundChain(sound: LiveSound?) : DefaultAudioSink.DefaultAudioProcessorChain(AudioLevelProcessor()) {
    private val all = super.getAudioProcessors() + SeamProcessor { sound?.on == true }
    override fun getAudioProcessors(): Array<AudioProcessor> = all
}

/**
 * T-723: when the speed changes, Media3 plays the sound processor to its end and starts it anew; the wave jumps there, which can click. This one holds the last [FADE_MS] back, so that they
 * can be faded out, and fades the beginning after it in. Everything else passes unchanged.
 */
@OptIn(UnstableApi::class)
class SeamProcessor(private val on: () -> Boolean) : BaseAudioProcessor() {
    private var channels = 2
    private var frames = 0          // of one fade
    private var held = ShortArray(0)
    private var count = 0           // samples held
    private var fadeIn = 0          // frames still to fade in
    private var ended = false

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat =
        if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) inputAudioFormat else AudioProcessor.AudioFormat.NOT_SET

    override fun isActive(): Boolean = super.isActive() && on()

    override fun queueInput(inputBuffer: ByteBuffer) {
        val n = inputBuffer.remaining() / 2
        if (n == 0) return
        val give = (count + n - held.size).coerceAtLeast(0)
        val out = replaceOutputBuffer(give * 2)
        val fromHeld = minOf(give, count)
        for (i in 0 until fromHeld) out.putShort(held[i])
        System.arraycopy(held, fromHeld, held, 0, count - fromHeld)
        count -= fromHeld
        for (i in 0 until n) {
            var s = inputBuffer.getShort()
            if (fadeIn > 0) {
                s = (s * (frames - fadeIn) / frames).toShort()
                if (i % channels == channels - 1) fadeIn--
            }
            if (i < n - (held.size - count).coerceAtMost(n)) out.putShort(s) else held[count++] = s
        }
        out.flip()
    }

    override fun onQueueEndOfStream() {
        if (ended) return
        ended = true
        if (count == 0) return
        val out = replaceOutputBuffer(count * 2)
        val total = count / channels
        for (i in 0 until count) out.putShort((held[i] * (total - 1 - i / channels) / total).toShort())
        count = 0
        out.flip()
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        frames = (inputAudioFormat.sampleRate * FADE_MS / 1000).coerceAtLeast(1)
        if (held.size != frames * channels) held = ShortArray(frames * channels)
        fadeIn = if (ended) frames else 0
        ended = false
        count = 0
    }

    override fun onReset() { count = 0; fadeIn = 0; ended = false; held = ShortArray(0) }

    private companion object { const val FADE_MS = 5 }
}

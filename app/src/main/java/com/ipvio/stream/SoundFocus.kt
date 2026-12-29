package com.ipvio.stream

import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

/**
 * T-682: the player of the player screen asks the system for the sound, so another app stops when a title starts, and the title pauses
 * when a call, the voice assistant or another app needs the sound. Media3 does the asking and the pausing. Previews without
 * sound, the second picture and the multi view never ask.
 *
 * Some boxes may refuse the sound to every app. A title would then never start, so after a refusal it plays without asking, as before.
 */
class SoundFocus private constructor(private val player: ExoPlayer) : Player.Listener {
    private val h = Handler(Looper.getMainLooper())
    /** The title was heard since it asked: a loss is then a real one and no refusal. */
    private var heard = false

    override fun onIsPlayingChanged(isPlaying: Boolean) { if (isPlaying) heard = true }

    override fun onPlaybackStateChanged(playbackState: Int) { if (playbackState == Player.STATE_IDLE) heard = false }

    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        if (playWhenReady) return
        val refused = reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS && !heard
        heard = false
        if (!refused) return
        Diag.note("Sound: the device refused it, played without asking")
        player.setAudioAttributes(AudioAttributes.DEFAULT, false)
        player.play()
    }

    companion object {
        private val on = java.util.WeakHashMap<ExoPlayer, SoundFocus>()

        /** Main thread. [player] may already play (the Home preview that becomes the player). */
        fun ask(player: ExoPlayer) {
            release(player)
            val f = SoundFocus(player)
            on[player] = f
            player.addListener(f)
            player.setAudioAttributes(AudioAttributes.DEFAULT, true)
            f.h.postDelayed({ if (on[player] === f && player.isPlaying) f.heard = true }, 1_000L)
        }

        fun release(player: ExoPlayer) {
            on.remove(player)?.let { player.removeListener(it) }
            player.setAudioAttributes(AudioAttributes.DEFAULT, false)
        }
    }
}

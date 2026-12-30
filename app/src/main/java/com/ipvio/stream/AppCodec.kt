package com.ipvio.stream

import android.view.Surface
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean

/**
 * T-692: the native decoder of the app, `libipviocodec.so` (FFmpeg and OpenGL, source and build in `native/picture-decoder/`). It is there for ARM devices;
 * without it, or after it failed to draw, everything is as before: the device decodes or the player says that it cannot.
 */
object AppCodec {
    const val OK = 0
    const val NOTHING = 1
    const val BAD_DATA = -1
    const val FAILED = -2

    @Volatile private var broken = false
    private val news = AtomicBoolean()

    private val loaded: Boolean by lazy {
        runCatching { System.loadLibrary("ipviocodec"); Diag.note("App decoder: ready, FFmpeg " + version()) }
            .onFailure { Diag.note("App decoder: not available (" + it.javaClass.simpleName + ")") }.isSuccess
    }

    val available: Boolean get() = !broken && loaded

    /** It cannot draw on this device: off until the app is closed. */
    fun broke() { if (!broken) { broken = true; news.set(true); Diag.note("App decoder: cannot draw here, switched off") } }

    /** True once after [broke]: the title is worth another try with the decoders of the device. */
    fun justBroke(): Boolean = news.getAndSet(false)

    // Not internal: Kotlin would change the names that the library looks for
    external fun version(): String
    external fun open(kind: Int, extra: ByteArray?, threads: Int, widthOrChannels: Int, heightOrRate: Int, blockAlign: Int, bitRate: Int): Long
    external fun send(decoder: Long, data: ByteBuffer, size: Int, timeUs: Long): Int
    external fun receive(decoder: Long, out: LongArray): Int
    external fun draw(decoder: Long, picture: Long, surface: Surface): Int
    external fun leaveScreen(decoder: Long)
    external fun free(picture: Long)
    external fun flush(decoder: Long)
    external fun light(decoder: Long, on: Boolean)
    external fun close(decoder: Long)
    external fun sound(decoder: Long, data: ByteBuffer, size: Int, out: IntArray): Int
    external fun takeSound(decoder: Long, to: ByteBuffer)
}

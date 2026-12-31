package com.ipvio.stream

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import java.io.IOException
import java.io.InterruptedIOException

/**
 * T-648: waits out a refused connection of the playing movie or episode, see [ConnectionGate]. It lies directly around the HTTP source, below the
 * second attempt with Android's identifier (T-508), so a refusal is not doubled while it waits. The wait runs on the loading thread of the player;
 * another jump or closing the player interrupts it.
 */
@OptIn(UnstableApi::class)
class GateDataSource(private val inner: DataSource, private val gate: ConnectionGate) : DataSource by inner {
    private var live = false
    private var ended = false   // T-724: the server or the line ended the connection
    private var asked: String? = null   // T-669: address whose first bytes are looked at

    // A default method of the Java interface: "by" does not pass it on
    override fun getResponseHeaders(): Map<String, List<String>> = inner.responseHeaders

    /** T-669: an HLS list behind an address that does not say so. */
    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val n = try { inner.read(buffer, offset, length) } catch (e: IOException) { ended = !Thread.currentThread().isInterrupted; throw e }
        if (n < 0) ended = true
        asked?.let { asked = null; if (HlsAnswers.isList(buffer, offset, n)) HlsAnswers.note(it) }
        return n
    }

    override fun open(dataSpec: DataSpec): Long {
        asked = if (dataSpec.position == 0L) dataSpec.uri.toString() else null
        if (!gate.covers(dataSpec.uri.toString())) return inner.open(dataSpec)
        while (true) {
            pause()
            try {
                val n = inner.open(dataSpec)
                live = true; ended = false
                val helped = gate.opened(System.currentTimeMillis())
                if (helped > 0L) Diag.note("Provider: connection accepted again, pause of ${helped / 1000} s before the next ones")
                return n
            } catch (e: HttpDataSource.InvalidResponseCodeException) {
                if (!gate.retry(e.responseCode, System.currentTimeMillis())) {
                    if (gate.exhausted) Diag.note("Provider: connection refused to the end (HTTP ${e.responseCode})")
                    throw e
                }
                Diag.note("Provider: connection refused while a title plays (HTTP ${e.responseCode}), waiting")
                runCatching { inner.close() }
            }
        }
    }

    private fun pause() {
        try {
            val ms = gate.pauseMs(System.currentTimeMillis())
            if (ms > 0L) Thread.sleep(ms)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            throw InterruptedIOException()
        } finally {
            gate.waited()
        }
    }

    override fun close() {
        try { inner.close() } finally { if (live) { live = false; gate.closed(System.currentTimeMillis(), ended) } }
    }
}

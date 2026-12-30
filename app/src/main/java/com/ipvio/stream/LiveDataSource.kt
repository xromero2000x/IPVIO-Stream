package com.ipvio.stream

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener

/** T-722: the player's way to a channel: through [LiveReader], which connects anew behind the picture. Everything else goes to a source of [make] as before. */
@OptIn(UnstableApi::class)
class LiveDataSource(private val make: () -> DataSource, private val line: LiveLine, private val fresh: () -> Unit = {}) : DataSource {
    private val listeners = ArrayList<TransferListener>()
    private val direct by lazy { source() }
    private var reader: LiveReader<DataSpec>? = null
    private var spec: DataSpec? = null

    private fun source() = make().also { s -> listeners.forEach(s::addTransferListener) }

    override fun addTransferListener(transferListener: TransferListener) { listeners += transferListener }

    override fun open(dataSpec: DataSpec): Long {
        spec = dataSpec
        if (dataSpec.position != 0L || dataSpec.length != C.LENGTH_UNSET.toLong() || !line.covers(dataSpec.uri.toString())) { reader = null; return direct.open(dataSpec) }
        val r = LiveReader({ SourceLine(source()) }, line) { e -> (e as? HttpDataSource.InvalidResponseCodeException)?.responseCode ?: -1 }
        reader = r
        fresh()
        return r.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int = if (length == 0) 0 else reader?.read(buffer, offset, length) ?: direct.read(buffer, offset, length)

    override fun getUri(): Uri? = reader.let { r -> if (r == null) direct.uri else r.address?.let(Uri::parse) ?: spec?.uri }

    // A default method of the Java interface
    override fun getResponseHeaders(): Map<String, List<String>> = reader?.headers ?: direct.responseHeaders

    override fun close() { reader?.close() ?: direct.close() }
}

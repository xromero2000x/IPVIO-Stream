package com.ipvio.stream

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener

/**
 * T-721: the player's way to a movie or an episode: from the [FilmReserve] on the storage, everything else (and a reserve that switched itself off)
 * from [direct] as before.
 */
@OptIn(UnstableApi::class)
class ReserveDataSource(private val direct: DataSource, private val reserve: FilmReserve<DataSpec>) : DataSource {
    private var reader: FilmReserve<DataSpec>.Reader? = null
    private var spec: DataSpec? = null
    private var own = false

    override fun addTransferListener(transferListener: TransferListener) = direct.addTransferListener(transferListener)

    override fun open(dataSpec: DataSpec): Long {
        spec = dataSpec
        if (dataSpec.length == C.LENGTH_UNSET.toLong() && dataSpec.httpMethod == DataSpec.HTTP_METHOD_GET && reserve.covers(dataSpec.uri.toString())) {
            val r = reserve.reader()
            reader = r
            val n = r.open(dataSpec, dataSpec.position)
            if (n != FilmReserve.DIRECT.toLong()) return n
            leave()
        }
        own = true
        return direct.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val r = reader ?: return direct.read(buffer, offset, length)
        val n = r.read(buffer, offset, length)
        if (n != FilmReserve.DIRECT) return n
        val at = r.position
        leave()
        own = true
        direct.open(spec!!.buildUpon().setUriPositionOffset(0L).setPosition(at).build())
        return direct.read(buffer, offset, length)
    }

    private fun leave() { reader?.close(); reader = null }

    override fun getUri(): Uri? = if (reader != null) reserve.address?.let { Uri.parse(it) } ?: spec?.uri else direct.uri

    // A default method of the Java interface
    override fun getResponseHeaders(): Map<String, List<String>> = if (reader != null) reserve.headers else direct.responseHeaders

    override fun close() {
        leave()
        if (own) { own = false; direct.close() }
    }
}

/** One connection of the reserve, made like every other one of the player (backup server, identifier of the playlist, waiting after a refusal). */
@OptIn(UnstableApi::class)
class SourceLine(private val source: DataSource) : ReserveLine<DataSpec> {
    override fun open(request: DataSpec, position: Long): Long = source.open(request.buildUpon().setUriPositionOffset(0L).setPosition(position).build())
    override fun read(buffer: ByteArray, length: Int): Int = source.read(buffer, 0, length)
    override fun close() = source.close()
    override val headers: Map<String, List<String>> get() = source.responseHeaders
    override val address: String? get() = source.uri?.toString()
}

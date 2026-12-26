package com.ipvio.stream

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener

/** T-646: tells [count] what the HTTP connections of the main player bring, including the part Media3 drops on the way to a target. */
@OptIn(UnstableApi::class)
class PlayerTransfer(private val count: TransferCount) : TransferListener {
    override fun onTransferInitializing(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {}

    override fun onTransferStart(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) =
        count.open(source, (source as? HttpDataSource)?.responseCode ?: 0, dataSpec.position)

    override fun onBytesTransferred(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean, bytesTransferred: Int) =
        count.add(source, bytesTransferred)

    override fun onTransferEnd(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) = count.close(source)
}

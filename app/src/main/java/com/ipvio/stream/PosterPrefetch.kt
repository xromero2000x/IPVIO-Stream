package com.ipvio.stream

import android.content.Context
import coil.Coil
import coil.request.CachePolicy
import coil.request.ImageRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * T-083: after a playlist load, the playlist pictures of the newest movies and series are loaded into the image cache on
 * disk, newest first, so their cards show at once. Two at a time, paused while something plays; a new list stops the old run.
 */
object PosterPrefetch {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    fun restart(ctx: Context, all: List<Item>) {
        val app = ctx.applicationContext
        val old = job
        job = scope.launch {
            old?.cancelAndJoin()
            if (DemoMode.active || all.isEmpty()) return@launch
            val small = DevicePerf.profile.smallImages
            val n = if (small) 30 else 80
            // Same addresses as the cards ask (card size, T-084), so the cards find them in the cache
            val urls = PosterLogic.newestPictures(all.filter { it.kind == Kind.MOVIE }, all.filter { it.kind == Kind.SERIES }, n, small)
            val loader = Coil.imageLoader(app)
            for (pair in urls.chunked(2)) {
                while (AppNav.playing) delay(2000)
                coroutineScope {
                    pair.map { u ->
                        async {
                            // Small decode size: the picture only has to reach the disk cache; the card decodes its own size
                            runCatching {
                                loader.execute(ImageRequest.Builder(app).data(u).size(240, 360)
                                    .memoryCachePolicy(CachePolicy.DISABLED).build())
                            }
                        }
                    }.awaitAll()
                }
            }
        }
    }
}

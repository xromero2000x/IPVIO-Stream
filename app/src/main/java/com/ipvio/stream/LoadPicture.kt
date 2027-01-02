package com.ipvio.stream

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest

/** T-742: when the picture of a movie or episode stands behind the loading sign. Pure logic. */
object LoadPictureLogic {
    /** Only before the first picture ([ready]): later waits (a jump, a refill) keep the picture of the film. Never for a channel or its archive. */
    fun shows(picture: String?, live: Boolean, archive: Boolean, ready: Boolean, guide: Boolean): Boolean =
        !picture.isNullOrBlank() && !live && !archive && !ready && !guide
}

/**
 * T-742: the wide picture of the detail page, darkened, while a movie or an episode loads. Only from the stored pictures (the detail page
 * has just shown it): the line belongs to the film. A picture that is not stored leaves the screen black, as before.
 */
@Composable
internal fun LoadPicture(url: String) {
    val ctx = LocalContext.current
    val request = remember(url) {
        ImageRequest.Builder(ctx).data(url).networkCachePolicy(CachePolicy.DISABLED).apply { if (DevicePerf.reduceVisuals) size(960, 540) }.build()
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AsyncImage(request, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = 0.55f)
    }
}

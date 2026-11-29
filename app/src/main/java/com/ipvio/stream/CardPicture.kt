package com.ipvio.stream

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger

/**
 * Picture of a movie, series or channel card (T-082 to T-085): the playlist picture first, tried again after a failure
 * (see [PosterLogic.retryDelayMs]), then the TMDB poster, then nothing (the card's placeholder shows). TMDB is asked only
 * when the playlist picture is missing or failed, or when [forceLookup] is set (preview opened).
 * [attempt] changes with every new try: the card wraps its image in `key(attempt)` so the request starts again.
 */
class CardPicture(val img: String?, val meta: MetaState, val attempt: Int, val onError: (url: String, error: Throwable?) -> Unit)

/** At most this many failures per app run go to the diagnostics log (one line each). */
private const val MAX_NOTES = 10
private val notes = AtomicInteger(0)

@Composable
fun rememberCardPicture(item: Item, live: Boolean, forceLookup: Boolean = false): CardPicture {
    val own = PosterLogic.own(item.logo, DevicePerf.profile.smallImages)
    var ownFailed by remember(item.id) { mutableStateOf(false) }
    var tmdbFailed by remember(item.id) { mutableStateOf(false) }
    var attempt by remember(item.id) { mutableIntStateOf(0) }
    val st = rememberMetaState(item, lookup = forceLookup || PosterLogic.needsTmdb(live, item.logo, ownFailed))
    val img = PosterLogic.pick(live, own, ownFailed, st.meta?.poster?.let { cardPoster(it) }, tmdbFailed)
    val scope = rememberCoroutineScope()
    val onError: (String, Throwable?) -> Unit = { url, error ->
        if (url == own && !ownFailed) {
            val wait = PosterLogic.retryDelayMs(attempt)
            if (wait != null) scope.launch { delay(wait); attempt++ }
            else {
                ownFailed = true
                if (notes.incrementAndGet() <= MAX_NOTES) {
                    val code = (error as? coil.network.HttpException)?.response?.code
                    Diag.note(PosterLogic.failureNote(code, error?.javaClass?.simpleName))
                }
            }
        } else if (url != own) tmdbFailed = true
    }
    return CardPicture(img, st, attempt, onError)
}

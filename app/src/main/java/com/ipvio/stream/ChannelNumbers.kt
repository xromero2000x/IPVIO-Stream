package com.ipvio.stream

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** T-719: the channel numbers on screen, those of the channels Live TV shows. null = no numbers: a digit is the position in the list. */
internal object ChannelNumbers {
    var now by mutableStateOf<ChannelNumberLogic.Numbers<Item>?>(null)
        private set

    /** Numbers of [live]; called by Live TV and by the player. */
    suspend fun use(live: List<Item>) {
        if (live.isEmpty()) return
        now = withContext(Dispatchers.Default) { TntOrder.numbers(live) }
    }

    /** The channel with number [n] and the list to switch in: [current] when it holds the channel, otherwise all channels. */
    suspend fun find(c: Context, n: Int, current: List<Item>): Pair<Item, List<Item>>? {
        val nums = now ?: return null
        val ch = nums.channel(n) ?: return null
        val limit = PlaybackPrefs.liveLimit(c)
        val bundle = General.bundleLive
        return withContext(Dispatchers.Default) {
            fun rowIn(rows: List<Item>) = LiveVersionLogic.rowOf(rows, ch.id, if (bundle) ch else null).takeIf { it >= 0 }?.let { rows[it] to rows }
            rowIn(current) ?: rowIn(if (bundle) LiveBundleLogic.bundle(nums.list, limit).list else nums.list) ?: (ch to nums.list)
        }
    }
}

/** Number of [item], 0 = none. */
@Composable
internal fun channelNumber(item: Item?): Int {
    val nums = ChannelNumbers.now
    return remember(nums, item?.id) { if (nums == null || item == null) 0 else nums.of(item.title, item.lang) }
}

/** Name of a channel as it is shown: tidy while there are channel numbers, otherwise as in the playlist. */
@Composable
internal fun channelName(item: Item?, title: String = item?.title.orEmpty(), dropQuality: Boolean = item?.quality != null): String {
    val on = ChannelNumbers.now != null
    return remember(on, title, dropQuality) { if (on) ChannelNumberLogic.name(title, dropQuality) else title }
}

/** The number in front of a channel row. */
@Composable
internal fun ChannelNumberText(number: Int, ink: Color, width: Dp) = Box(Modifier.width(width), contentAlignment = Alignment.CenterEnd) {
    if (number > 0) Text(raw = true, text = number.toString(), color = ink, fontSize = if (number > 999) 17.sp else 22.sp, fontWeight = FontWeight.Bold, style = TNUM, maxLines = 1)
}

/** The digits typed on the remote, at the top right as in the player. */
@Composable
internal fun TypedNumber(digits: String, modifier: Modifier = Modifier) = Text(
    raw = true, text = digits, color = Color.White, fontSize = 56.sp, fontWeight = FontWeight.Bold, style = TNUM, modifier = modifier
)

internal val CHANNEL_NUMBER_WIDTH = 48.dp

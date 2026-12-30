package com.ipvio.stream

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type

/** T-711: the held arrows of the rows on Home, Movies, Series, Favorites, My list and History; and of the pages behind "Show all". */
internal val homeRowsHeld = HeldKeyLogic.Tracker(HeldKeyLogic.LIST_STEP_MS, throttleQuick = false)
internal val browseHeld = HeldKeyLogic.Tracker(HeldKeyLogic.LIST_STEP_MS, throttleQuick = false)

/**
 * T-711: a held arrow moves at most every [HeldKeyLogic.LIST_STEP_MS], as in the channel lists. Only repeats of a held key are taken
 * away, a press never. Measured by the time of the key and not of its arrival: on a slow device the repeats wait in a queue and
 * would all be let through late.
 */
internal fun Modifier.heldArrows(held: HeldKeyLogic.Tracker): Modifier = onPreviewKeyEvent { e ->
    val k = e.nativeKeyEvent
    if (!HeldKeyLogic.isDpad(k.keyCode)) false
    else if (e.type == KeyEventType.KeyDown) held.press(k.keyCode, k.repeatCount, k.eventTime)
    else { if (e.type == KeyEventType.KeyUp) held.release(k.keyCode, k.eventTime); false }
}

package com.ipvio.stream

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** T-703: the question before a download: how much it takes and how much stays free. One window for movies and episodes, shown by [DownloadAskHost]. */
object DownloadAsk {
    /** [ids] and [urls] belong together. [go] starts the download. */
    class Ask(val ids: List<String>, val urls: List<String>, val go: () -> Unit)

    internal var current by mutableStateOf<Ask?>(null)

    fun open(ids: List<String>, urls: List<String>, go: () -> Unit) {
        // what is already there or on its way takes no new room
        val new = ids.indices.filter { DownloadStore.progress[ids[it]].let { p -> p == null || p == DownloadStore.FAILED } }
        if (new.isEmpty()) go() else current = Ask(new.map { ids[it] }, new.map { urls[it] }, go)
    }

    /** The sentences of the window, translated. */
    internal fun lines(r: DownloadSpaceLogic.Room, episodes: Boolean): List<String> {
        fun b(n: Long) = SettingsLogic.fmtBytes(n.coerceAtLeast(0L))
        fun t(s: String, vararg n: Long) = n.foldIndexed(Lang.tr(s)) { i, a, v -> a.replace("{$i}", b(v)) }
        return buildList {
            when (r.verdict) {
                DownloadSpaceLogic.Verdict.FITS -> add(t("Der Download braucht {0}. Danach sind noch {1} frei.", r.need, r.left))
                DownloadSpaceLogic.Verdict.TIGHT -> add(t("Achtung: Der Download braucht {0}. Danach sind nur noch {1} frei. Das kann dein Gerät langsamer machen.", r.need, r.left))
                DownloadSpaceLogic.Verdict.UNKNOWN -> add(t("Der Anbieter nennt die Größe nicht. Frei sind noch {0}. Der Download hält an, bevor weniger als {1} frei ist.", r.free, r.keep))
                DownloadSpaceLogic.Verdict.TOO_BIG -> {
                    add(if (r.need > 0L) t("Der Download braucht {0}, frei sind {1}.", r.need, r.free) else t("Frei sind nur noch {0}.", r.free))
                    add(t("{0} bleiben immer frei, damit die App weiter funktioniert.", r.keep))
                    add(Lang.tr(if (episodes) "Lösche Downloads oder wähle weniger Folgen." else "Lösche Downloads oder Apps, um Platz zu schaffen."))
                }
            }
            if (r.estimated) add(Lang.tr("Die Größe ist aus einigen Folgen geschätzt."))
            if (r.waiting) add(Lang.tr("Wartende Downloads sind mitgerechnet."))
        }
    }
}

/** Sits above the app in `MainActivity`, like [AppToastHost]. */
@Composable
fun DownloadAskHost() {
    val a = DownloadAsk.current ?: return
    val ctx = LocalContext.current
    fun close() { if (DownloadAsk.current === a) DownloadAsk.current = null }
    key(a) {
        var room by remember { mutableStateOf<DownloadSpaceLogic.Room?>(null) }
        LaunchedEffect(Unit) { room = DownloadStore.room(ctx, a.ids, a.urls) }
        AppDialog(::close) {
            DownloadAskWindow(room, a.ids.size > 1, ::close) {
                room?.let { r -> if (r.each > 0L) a.ids.forEach { DownloadStore.expect(it, r.each) } }
                close()
                a.go()
            }
        }
    }
}

/** [room] null = the size is still asked. The cursor starts on "Download", but on "Cancel" when little stays free. */
@Composable
internal fun DownloadAskWindow(room: DownloadSpaceLogic.Room?, episodes: Boolean, onClose: () -> Unit, onOk: () -> Unit) {
    val start = rememberStartFocus(room?.verdict)
    WindowCard(560.dp, scroll = true, gap = 14.dp) {
        val at = Modifier.focusRequester(start)
        when (room?.verdict) {
            null -> {
                WindowTitle("Herunterladen")
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LoadingCircle(24.dp, afterMs = 0L)
                    WindowText("Größe wird geprüft …")
                }
                WindowButtons { PillButton("Abbrechen", at) { onClose() } }
            }
            DownloadSpaceLogic.Verdict.TOO_BIG -> {
                WindowTitle("Nicht genug Speicher frei")
                DownloadAsk.lines(room, episodes).forEach { WindowText(it, raw = true) }
                WindowButtons { PillButton("Schließen", at) { onClose() } }
            }
            DownloadSpaceLogic.Verdict.TIGHT -> {
                WindowTitle("Wenig Speicher frei")
                DownloadAsk.lines(room, episodes).forEach { WindowText(it, raw = true) }
                WindowButtons {
                    PillButton("Abbrechen", at) { onClose() }
                    PillButton("Herunterladen") { onOk() }
                }
            }
            else -> {
                WindowTitle("Herunterladen")
                DownloadAsk.lines(room, episodes).forEach { WindowText(it, raw = true) }
                WindowButtons {
                    PillButton("Herunterladen", at, light = true) { onOk() }
                    PillButton("Abbrechen") { onClose() }
                }
            }
        }
    }
}

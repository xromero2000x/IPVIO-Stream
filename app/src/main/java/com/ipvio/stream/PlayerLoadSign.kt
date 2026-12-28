package com.ipvio.stream

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * T-647: loading sign of a movie or an episode: a circle that always moves while nothing is known and fills as soon as a percentage is, with one
 * line below. [look] is asked once ([LoadSignLogic.paceMs]) or twice a second; [message] is the text of a running new attempt. [visible]
 * is read here, so a seek does not recompose the player.
 */
@Composable
internal fun PlayerLoadSign(message: String?, modifier: Modifier = Modifier, visible: () -> Boolean = { true }, look: (Boolean) -> LoadLook) {
    val weak = DevicePerf.reduceVisuals
    var now by remember { mutableStateOf(LoadLook(LoadLook.Phase.CONNECTING)) }
    LaunchedEffect(weak) { while (true) { now = look(weak); kotlinx.coroutines.delay(LoadSignLogic.paceMs(weak)) } }
    if (!rememberAfter(visible(), LoadingWaitLogic.PLAYER_SHOW_AFTER_MS)) return
    LoadSignBox(now, message, modifier)
}

@Composable
internal fun LoadSignBox(look: LoadLook, message: String?, modifier: Modifier = Modifier) {
    val color = if (message != null || look.phase == LoadLook.Phase.SILENT || look.phase == LoadLook.Phase.REFUSED) DS.Warning else Accent2
    Column(
        modifier.playerSurface().widthIn(min = 220.dp, max = 560.dp).padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val percent = look.percent
        Box(
            Modifier.size(72.dp).semantics {
                progressBarRangeInfo = if (percent == null) ProgressBarRangeInfo.Indeterminate else ProgressBarRangeInfo(percent / 100f, 0f..1f)
            },
            contentAlignment = Alignment.Center
        ) {
            if (percent == null) TurningArc(color)
            else {
                Canvas(Modifier.fillMaxSize()) { arc(color, 3.6f * percent) }
                Text("$percent %", color = Tok.TextHi, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, style = TNUM, raw = true)
            }
        }
        val amount = amountText(look)
        val first = message?.let { Lang.tr(it) } ?: if (look.phase == LoadLook.Phase.FROM_START) Lang.tr(LOAD_FROM_START) else amount
        Text(first, color = Tok.TextHi, fontSize = 16.sp, textAlign = TextAlign.Center, style = TNUM, raw = true)
        if (first != amount) Text(amount, color = PT.T2, fontSize = DS.TextSmall, textAlign = TextAlign.Center, style = TNUM, raw = true)
    }
}

@Composable
private fun TurningArc(color: Color) {
    val p = rememberLoopPhase(1_100, stepMs = LoopAnimLogic.WAIT_STEP_MS, waiting = true)
    Canvas(Modifier.fillMaxSize().graphicsLayer { rotationZ = p.value * 360f }) { arc(color, 100f) }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.arc(color: Color, sweep: Float) {
    val w = size.minDimension * 0.08f
    val at = Offset(w / 2, w / 2)
    val s = Size(size.width - w, size.height - w)
    drawArc(color.copy(alpha = 0.18f), 0f, 360f, false, at, s, style = Stroke(w))
    if (sweep > 0f) drawArc(color, -90f, sweep, false, at, s, style = Stroke(w, cap = StrokeCap.Round))
}

/** The line about the data. The numbers go in after the translation: a new text for every number would fill the memory of the translations. */
internal fun amountText(look: LoadLook): String {
    if (look.phase == LoadLook.Phase.CONNECTING) return Lang.tr(LOAD_CONNECTING)
    if (look.phase == LoadLook.Phase.SILENT) return Lang.tr(LOAD_SILENT).replace("%1", look.silentS.toString())
    if (look.phase == LoadLook.Phase.REFUSED) return Lang.tr(GATE_REFUSED).replace("%1", look.silentS.toString())
    if (look.phase == LoadLook.Phase.PAUSE) return Lang.tr(GATE_PAUSE).replace("%1", look.silentS.toString())
    val sep = java.text.DecimalFormatSymbols.getInstance(Lang.locale()).decimalSeparator
    val mb = LoadSignLogic.number(look.tenths, sep)
    val speed = look.speedTenths ?: return Lang.tr(LOAD_AMOUNT).replace("%1", mb)
    return Lang.tr(LOAD_SPEED).replace("%1", mb).replace("%2", LoadSignLogic.number(speed, sep))
}

package app.vynl.ui.glass

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.vynl.music.SleepTimer
import app.vynl.ui.rememberHaptics
import kotlinx.coroutines.delay
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Minimal round sleep timer: drag around the ring (5 to 120 minutes, in 5-minute steps) or tap a time,
 * choose whether only the music falls asleep or the whole scene with it (the record slows down, the light
 * goes warm and dark - the existing Schlaf-Modus), start. While it runs the ring empties.
 */
@Composable
fun SleepTimerSheet(visible: Boolean, onDismiss: () -> Unit, look: GlassLook = GlassLook(), accent: Color = Color(0xFFFFC78A)) {
    GlassSheet(visible, onDismiss, title = "Schlaf-Timer", look = look) {
        val context = LocalContext.current
        val haptics = rememberHaptics()
        val end by SleepTimer.endAt.collectAsState()
        val dream by SleepTimer.dream.collectAsState()
        var minutes by remember { mutableIntStateOf(30) }
        var withScene by remember { mutableStateOf(false) }
        val now = remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
        LaunchedEffect(end) { while (end != null) { now.longValue = SystemClock.elapsedRealtime(); delay(1000) } }
        val running = end != null

        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
            SleepDial(
                minutes = minutes,
                running = running,
                remaining = { now.longValue; SleepTimer.remainingFraction(now.longValue) },
                accent = accent,
                track = look.content,
                onChange = { m -> if (m != minutes) { minutes = m; haptics.tick() } },
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val big = when {
                    end == SleepTimer.AFTER_SONG -> "♪"
                    running -> "${SleepTimer.minutesLeft(now.longValue) ?: 0}"
                    else -> "$minutes"
                }
                Text(big, style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Light, color = look.content)
                Text(
                    when {
                        end == SleepTimer.AFTER_SONG -> "nach diesem Lied"
                        running -> if (dream != null) "Min. – Szene schläft mit" else "Min. noch"
                        else -> "Minuten"
                    },
                    style = MaterialTheme.typography.labelLarge, color = look.subtle, textAlign = TextAlign.Center,
                )
            }
        }

        if (!running) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15, 30, 45, 60, 90).forEach { m ->
                    GlassChip("$m", minutes == m, { minutes = m; haptics.snap() }, look = look, modifier = Modifier.testTag("sleep$m"))
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip("Nur Musik", !withScene, { withScene = false; haptics.snap() }, Modifier.weight(1f), Icons.Rounded.MusicNote, look)
                GlassChip("Szene schläft mit", withScene, { withScene = true; haptics.snap() }, Modifier.weight(1f), Icons.Rounded.NightsStay, look)
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip("Nach diesem Lied", false, { haptics.confirm(); SleepTimer.afterThisSong(); onDismiss() }, Modifier.weight(1f), look = look)
                GlassChip("Starten", true, {
                    haptics.confirm()
                    if (withScene) SleepTimer.startDream(context, minutes) else SleepTimer.start(context, minutes)
                    onDismiss()
                }, Modifier.weight(1f).testTag("sleepStart"), Icons.Rounded.Bedtime, look)
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (end != SleepTimer.AFTER_SONG) GlassChip("+15 Min.", false, {
                    haptics.tap()
                    val left = SleepTimer.minutesLeft() ?: 0
                    if (dream != null) SleepTimer.startDream(context, left + 15) else SleepTimer.start(context, left + 15)
                }, Modifier.weight(1f), look = look)
                GlassChip("Timer aus", true, { haptics.toggle(false); SleepTimer.cancel() }, Modifier.weight(1f).testTag("sleepOff"), look = look)
            }
        }
    }
}

@Composable
private fun SleepDial(
    minutes: Int,
    running: Boolean,
    remaining: () -> Float?,
    accent: Color,
    track: Color,
    onChange: (Int) -> Unit,
) {
    Canvas(
        Modifier.size(210.dp).pointerInput(running) {
            if (running) return@pointerInput
            fun minutesAt(p: Offset): Int {
                val c = Offset(size.width / 2f, size.height / 2f)
                // 0 at the top, clockwise
                var a = Math.toDegrees(atan2((p.x - c.x).toDouble(), (c.y - p.y).toDouble())).toFloat()
                if (a < 0) a += 360f
                return ((a / 360f * 120f / 5f).roundToInt() * 5).coerceIn(5, 120)
            }
            awaitEachGesture {
                val down = awaitFirstDown()
                down.consume()
                onChange(minutesAt(down.position))
                drag(down.id) { c -> c.consume(); onChange(minutesAt(c.position)) }
            }
        },
    ) {
        val stroke = 12.dp.toPx()
        val r = size.minDimension / 2 - stroke
        val tl = Offset(center.x - r, center.y - r)
        val sz = Size(2 * r, 2 * r)
        drawArc(track.copy(alpha = 0.14f), 0f, 360f, false, tl, sz, style = Stroke(stroke))
        // fine minute marks every 15 min
        for (i in 0 until 8) {
            val a = Math.toRadians(i * 45.0 - 90.0)
            val o = Offset(center.x + (r - stroke * 1.4f) * cos(a).toFloat(), center.y + (r - stroke * 1.4f) * sin(a).toFloat())
            drawCircle(track.copy(alpha = 0.3f), 1.6.dp.toPx(), o)
        }
        val frac = if (running) remaining() ?: 1f else minutes / 120f
        val sweep = 360f * frac
        val brush = Brush.sweepGradient(listOf(accent.copy(alpha = 0.55f), accent, accent.copy(alpha = 0.55f)), center)
        // glow under the arc
        drawArc(accent.copy(alpha = 0.18f), -90f, sweep, false, Offset(tl.x - 3, tl.y - 3), Size(sz.width + 6, sz.height + 6), style = Stroke(stroke * 2f, cap = StrokeCap.Round))
        drawArc(brush, -90f, sweep, false, tl, sz, style = Stroke(stroke, cap = StrokeCap.Round))
        if (!running) {
            val a = Math.toRadians(sweep - 90.0)
            val k = Offset(center.x + r * cos(a).toFloat(), center.y + r * sin(a).toFloat())
            drawCircle(Color.Black.copy(alpha = 0.18f), stroke * 0.95f, k + Offset(0f, 2.dp.toPx()))
            drawCircle(Color.White, stroke * 0.85f, k)
        }
    }
}

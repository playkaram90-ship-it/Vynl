package app.vynl.ui.glass

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import app.vynl.ui.fmt
import app.vynl.ui.rememberHaptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Song progress that reacts to the finger: thin (4 dp) and quiet while resting; touched, it springs up to
 * 10 dp, lights up in the cover colour, ticks softly every 5 % and shows a little glass bubble with the
 * time over the thumb. Let go = jump there.
 *
 * Only this bar redraws while the song plays (4× per second) - the screen around it stays as it is.
 * TV: focus it, then left / right jump 10 s.
 */
@Composable
fun ElasticScrubber(
    durationMs: Long,
    canSeek: Boolean,
    isPlaying: Boolean,
    position: () -> Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    glow: Color = Color.White,
    content: Color = Color.White,
    showTimes: Boolean = true,
) {
    val haptics = rememberHaptics()
    val tick = remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(isPlaying, durationMs) {
        tick.longValue = SystemClock.elapsedRealtime()
        while (isPlaying) {
            delay(250)
            tick.longValue = SystemClock.elapsedRealtime()
        }
    }
    val pos = rememberUpdatedState(position)
    var dragFrac by remember { mutableStateOf<Float?>(null) }
    // after letting go the music app needs a moment to report the new position: hold the new spot until then
    var hold by remember { mutableStateOf<Pair<Float, Long>?>(null) }
    var active by remember { mutableStateOf(false) }
    val grow = remember { Animatable(0f) }
    val bubble = remember { Animatable(0f) }
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    LaunchedEffect(active || focused) {
        val on = active || focused
        launch { grow.animateTo(if (on) 1f else 0f, Springs.grow()) }
        launch { bubble.animateTo(if (active) 1f else 0f, Springs.press()) }
    }
    var width by remember { mutableIntStateOf(0) }
    val dur = durationMs.coerceAtLeast(1)

    fun shownFraction(): Float {
        @Suppress("UNUSED_EXPRESSION") tick.longValue
        dragFrac?.let { return it }
        hold?.let { (f, at) -> if (SystemClock.elapsedRealtime() - at < 1500) return f }
        return (pos.value().toFloat() / dur).coerceIn(0f, 1f)
    }

    val seekable = canSeek && durationMs > 0
    Column(modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth().height(30.dp)
                .onSizeChanged { width = it.width }
                .testTag("scrubber")
                .semantics { contentDescription = "Fortschritt" }
                .onKeyEvent { e ->
                    if (!seekable || e.type != KeyEventType.KeyDown) return@onKeyEvent false
                    val d = when (e.key) { Key.DirectionLeft -> -10_000L; Key.DirectionRight -> 10_000L; else -> return@onKeyEvent false }
                    val t = (pos.value() + d).coerceIn(0L, durationMs)
                    hold = (t.toFloat() / dur) to SystemClock.elapsedRealtime()
                    haptics.tick(); onSeek(t); true
                }
                .focusable(seekable, interaction)
                .pointerInput(seekable, durationMs) {
                    if (!seekable) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        fun frac(x: Float) = (x / size.width).coerceIn(0f, 1f)
                        var f = frac(down.position.x)
                        dragFrac = f
                        active = true
                        haptics.grab()
                        var step = (f * 20).toInt()
                        drag(down.id) { c ->
                            c.consume()
                            f = frac(c.position.x)
                            dragFrac = f
                            val s = (f * 20).toInt()
                            if (s != step) { step = s; haptics.tick() }
                        }
                        hold = f to SystemClock.elapsedRealtime()
                        dragFrac = null
                        active = false
                        onSeek((f * durationMs).toLong())
                        haptics.confirm()
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Canvas(Modifier.fillMaxWidth().height(30.dp)) {
                val g = grow.value
                val t = lerp(4.dp, 10.dp, g).toPx()
                val y = size.height / 2
                val f = shownFraction()
                val r = CornerRadius(t / 2)
                // track
                drawRoundRect(content.copy(alpha = 0.22f + 0.08f * g), Offset(0f, y - t / 2), Size(size.width, t), r)
                // soft glow under the played part while touched
                if (g > 0.01f) {
                    for (i in 3 downTo 1) {
                        val e = i * 3.dp.toPx() * g
                        drawRoundRect(glow.copy(alpha = 0.10f * g), Offset(-e / 2, y - t / 2 - e), Size(size.width * f + e, t + 2 * e), CornerRadius(t / 2 + e))
                    }
                }
                // played part
                val fill = if (g > 0.01f) androidx.compose.ui.graphics.lerp(content.copy(alpha = 0.78f), Color.White, g) else content.copy(alpha = 0.78f)
                drawRoundRect(fill, Offset(0f, y - t / 2), Size((size.width * f).coerceAtLeast(t), t), r)
            }
            // the time bubble floats above the thumb (it may stick out over the dock's edge)
            Box(
                Modifier
                    .layout { m, _ ->
                        val p = m.measure(Constraints())
                        layout(0, 0) {
                            val x = (width * (dragFrac ?: 0f) - p.width / 2f).coerceIn(0f, (width - p.width).toFloat().coerceAtLeast(0f))
                            p.place(x.toInt(), -p.height - 6.dp.roundToPx())
                        }
                    }
                    .graphicsLayer {
                        val b = bubble.value.coerceIn(0f, 1.2f)
                        alpha = b.coerceAtMost(1f)
                        scaleX = 0.7f + 0.3f * b
                        scaleY = 0.7f + 0.3f * b
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                    },
            ) {
                Text(
                    fmt(((dragFrac ?: 0f) * durationMs).toLong()),
                    color = Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.liquidGlass(GlassLook(dark = true), RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
        if (showTimes && durationMs > 0) TimeRow(tick, dur, { shownFraction() }, content)
    }
}

/** "1:23 ............ -2:41" - its own little scope, so only these two texts change every second. */
@Composable
private fun TimeRow(tick: MutableLongState, dur: Long, fraction: () -> Float, color: Color) {
    @Suppress("UNUSED_EXPRESSION") tick.longValue
    val now = (fraction() * dur).toLong()
    Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
        Text(fmt(now), style = MaterialTheme.typography.labelSmall, color = color.copy(alpha = 0.62f))
        Spacer(Modifier.weight(1f))
        Text("-" + fmt((dur - now).coerceAtLeast(0)), style = MaterialTheme.typography.labelSmall, color = color.copy(alpha = 0.62f))
    }
}

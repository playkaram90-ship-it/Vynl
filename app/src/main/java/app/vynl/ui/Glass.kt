package app.vynl.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.composed
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import app.vynl.ui.glass.liquidGlass

/** Colours for "liquid glass" controls on a light or dark backdrop. */
data class GlassColors(val dark: Boolean) {
    val content: Color = if (dark) Color.White else Color(0xFF1C1C1E)
    val subtle: Color = content.copy(alpha = 0.6f)
    val fillTop: Color = if (dark) Color(0xFF3E3E42).copy(alpha = 0.86f) else Color.White.copy(alpha = 0.94f)
    val fillBottom: Color = if (dark) Color(0xFF1C1C1E).copy(alpha = 0.84f) else Color(0xFFF2F2F7).copy(alpha = 0.9f)
    val rimTop: Color = Color.White.copy(alpha = if (dark) 0.55f else 0.95f)
    val rimBottom: Color = Color.White.copy(alpha = if (dark) 0.08f else 0.3f)
    val selected: Color = if (dark) Color.White.copy(alpha = 0.3f) else Color.Black.copy(alpha = 0.08f)
}

/**
 * Frosted glass in the style of iOS 26 "Liquid Glass": the scene behind is blurred live (where the device can),
 * with fine grain, a lens gloss and the diagonal light edge; a soft shadow only around it.
 * Without live blur (older Android, TV, switched off) the glass is filled denser instead.
 */
fun Modifier.glass(g: GlassColors, shape: Shape = RoundedCornerShape(50), tint: Color = Color.Unspecified): Modifier =
    this.liquidGlass(app.vynl.ui.glass.GlassLook(dark = g.dark, tint = tint), shape)

/** Swallows touches that reach this area so they don't also hide the controls / skip songs behind it. */
fun Modifier.blockParentGestures(): Modifier = pointerInput(Unit) {
    // Taking every tiny finger wobble away would also cancel the button under the finger (Android cancels a
    // press when its movement gets consumed) - so presses and lifts are always taken, movement only once it
    // is a real drag. Before that, the screen behind ignores it anyway (it waits for the same distance).
    val slop = viewConfiguration.touchSlop * 0.8f
    awaitPointerEventScope {
        val downs = HashMap<androidx.compose.ui.input.pointer.PointerId, androidx.compose.ui.geometry.Offset>()
        while (true) {
            val ev = awaitPointerEvent(PointerEventPass.Main)
            ev.changes.forEach { c ->
                when {
                    c.pressed && !c.previousPressed -> { downs[c.id] = c.position; c.consume() }
                    !c.pressed -> { downs.remove(c.id); c.consume() }
                    else -> {
                        val d0 = downs[c.id]
                        if (d0 == null || (c.position - d0).getDistance() > slop) { downs.remove(c.id); c.consume() }
                    }
                }
            }
        }
    }
}

/** iOS-style slider: thin track, filled part in the content colour, big white round knob. */
@androidx.compose.runtime.Composable
fun GlassSlider(
    value: Float,
    onChange: (Float) -> Unit,
    range: ClosedFloatingPointRange<Float>,
    g: GlassColors,
    modifier: Modifier = Modifier,
) {
    val cb = androidx.compose.runtime.rememberUpdatedState(onChange)
    val r = androidx.compose.runtime.rememberUpdatedState(range)
    val valueState = androidx.compose.runtime.rememberUpdatedState(value)
    // TV remote: arrow left / right move the knob in small steps, the ring shows which slider is chosen
    var focused by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.foundation.Canvas(
        modifier.fillMaxWidth().height(40.dp)
            .onFocusChanged { focused = it.isFocused }
            .onKeyEvent { e ->
                if (e.type != androidx.compose.ui.input.key.KeyEventType.KeyDown) return@onKeyEvent false
                val step = (r.value.endInclusive - r.value.start) / 20f
                val dir = when (e.key) {
                    androidx.compose.ui.input.key.Key.DirectionLeft -> -1f
                    androidx.compose.ui.input.key.Key.DirectionRight -> 1f
                    else -> return@onKeyEvent false
                }
                cb.value((valueState.value + dir * step).coerceIn(r.value.start, r.value.endInclusive))
                true
            }
            .focusable()
            .pointerInput(Unit) {
                // Touch anywhere on the slider - on the knob or further along - and move sideways: the knob follows
                // the finger / S Pen from where it is (no need to hit the small knob). A short tap jumps there.
                // Moving clearly up or down first leaves the gesture to the panel, so it still scrolls.
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val knob = 14.dp.toPx()
                    val span = (size.width - 2 * knob).coerceAtLeast(1f)
                    fun fracOf(v: Float) = ((v - r.value.start) / (r.value.endInclusive - r.value.start)).coerceIn(0f, 1f)
                    fun set(f: Float) = cb.value(r.value.start + f.coerceIn(0f, 1f) * (r.value.endInclusive - r.value.start))
                    val onKnob = kotlin.math.abs(down.position.x - (knob + fracOf(valueState.value) * span)) < knob + 14.dp.toPx()
                    if (onKnob) down.consume()
                    val slop = 3.dp.toPx()
                    var dragging = onKnob
                    var startFrac = fracOf(valueState.value)
                    var startX = down.position.x
                    while (true) {
                        val e = awaitPointerEvent()
                        val c = e.changes.firstOrNull { it.id == down.id } ?: break
                        if (!c.pressed) {
                            // a tap without moving: jump there
                            if (!dragging && !c.isConsumed && (c.position - down.position).getDistance() < viewConfiguration.touchSlop)
                                set((down.position.x - knob) / span)
                            if (dragging) c.consume()
                            break
                        }
                        if (!dragging) {
                            if (c.isConsumed) break // the panel took it (scrolling)
                            val d = c.position - down.position
                            if (kotlin.math.abs(d.x) > slop && kotlin.math.abs(d.x) > kotlin.math.abs(d.y)) {
                                dragging = true; startFrac = fracOf(valueState.value); startX = c.position.x
                            } else if (kotlin.math.abs(d.y) > viewConfiguration.touchSlop) break
                        }
                        if (dragging) {
                            set(startFrac + (c.position.x - startX) / span)
                            c.consume()
                        }
                    }
                }
            },
    ) {
        val knob = 14.dp.toPx()
        val f = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
        val y = size.height / 2
        val x = knob + f * (size.width - 2 * knob)
        val th = 5.dp.toPx()
        if (focused) drawRoundRect(g.content.copy(alpha = 0.9f), style = androidx.compose.ui.graphics.drawscope.Stroke(2.5f.dp.toPx()),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2))
        drawRoundRect(g.content.copy(alpha = 0.16f), androidx.compose.ui.geometry.Offset(knob, y - th / 2),
            androidx.compose.ui.geometry.Size(size.width - 2 * knob, th), androidx.compose.ui.geometry.CornerRadius(th / 2))
        drawRoundRect(g.content.copy(alpha = 0.85f), androidx.compose.ui.geometry.Offset(knob, y - th / 2),
            androidx.compose.ui.geometry.Size(x - knob, th), androidx.compose.ui.geometry.CornerRadius(th / 2))
        drawCircle(Color.Black.copy(alpha = 0.12f), knob + 1.5f, androidx.compose.ui.geometry.Offset(x, y + 2.dp.toPx()))
        drawCircle(Color.White, knob - 1f, androidx.compose.ui.geometry.Offset(x, y))
        drawCircle(Color.Black.copy(alpha = 0.08f), knob - 1f, androidx.compose.ui.geometry.Offset(x, y),
            style = androidx.compose.ui.graphics.drawscope.Stroke(1f))
    }
}

/**
 * Scroll area for the glass panels: as tall as the screen allows, scrolls with a normal swipe anywhere,
 * and shows a thin scroll bar so you can see there is more below.
 */
@androidx.compose.runtime.Composable
fun Modifier.panelScroll(reserve: androidx.compose.ui.unit.Dp = 190.dp): Modifier {
    val state = androidx.compose.foundation.rememberScrollState()
    val maxH = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp - reserve).coerceAtLeast(240.dp)
    return this
        .heightIn(max = maxH)
        .drawWithContent {
            drawContent()
            val max = state.maxValue
            if (max > 0) {
                val track = size.height - 24.dp.toPx()
                val thumb = (track * size.height / (size.height + max)).coerceAtLeast(28.dp.toPx())
                val y = 12.dp.toPx() + (track - thumb) * state.value / max
                drawRoundRect(Color.Gray.copy(alpha = 0.6f), androidx.compose.ui.geometry.Offset(size.width - 8.dp.toPx(), y),
                    androidx.compose.ui.geometry.Size(5.dp.toPx(), thumb), androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()))
            }
        }
        .pointerInput(Unit) {
            // the scroll bar can be grabbed (great with the S Pen): the empty strip along the right edge drags the panel
            val scope = this
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                if (state.maxValue <= 0 || down.position.x < scope.size.width - 16.dp.toPx()) return@awaitEachGesture
                down.consume()
                val h = scope.size.height.toFloat()
                fun jump(y: Float) {
                    val f = ((y - 12.dp.toPx()) / (h - 24.dp.toPx())).coerceIn(0f, 1f)
                    state.dispatchRawDelta(f * state.maxValue - state.value)
                }
                jump(down.position.y)
                while (true) {
                    val e = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                    val c = e.changes.firstOrNull { it.id == down.id } ?: break
                    c.consume()
                    if (!c.pressed) break
                    jump(c.position.y)
                }
            }
        }
        .verticalScroll(state)
}

/** Panels: as wide as there is room on a phone, at most [max] on a tablet. */
fun Modifier.panelWidth(max: androidx.compose.ui.unit.Dp): Modifier = this.widthIn(max = max).fillMaxWidth()

/**
 * Button touch: reacts right away on release, with a short vibration so you feel the tap went through.
 * Use instead of a bare clickable for the small glass buttons.
 */
fun Modifier.tap(onClick: () -> Unit): Modifier = composed {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val cb = androidx.compose.runtime.rememberUpdatedState(onClick)
    focusRing(RoundedCornerShape(14.dp)).clickable {
        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
        cb.value()
    }
}

/** Compact slider line: name and value on the left, the slider right next to it. */
@androidx.compose.runtime.Composable
fun SliderRow(label: String, value: String, g: GlassColors, slider: @androidx.compose.runtime.Composable (Modifier) -> Unit) {
    androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        androidx.compose.foundation.layout.Column(Modifier.weight(0.36f).padding(end = 6.dp)) {
            androidx.compose.material3.Text(label, color = g.subtle, style = androidx.compose.material3.MaterialTheme.typography.labelMedium, maxLines = 2)
            androidx.compose.material3.Text(value, color = g.content, style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, maxLines = 1)
        }
        slider(Modifier.weight(0.64f))
    }
}

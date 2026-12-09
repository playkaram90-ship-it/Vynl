package app.vynl.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.clickable
import androidx.compose.ui.composed
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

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

/** Frosted, slightly glossy surface with a light rim and soft shadow - in the style of iOS 26 "Liquid Glass". */
fun Modifier.glass(g: GlassColors, shape: Shape = RoundedCornerShape(50)): Modifier = this
    .shadow(18.dp, shape, clip = false, ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.25f))
    .clip(shape)
    .background(Brush.verticalGradient(listOf(g.fillTop, g.fillBottom)))
    .border(1.dp, Brush.verticalGradient(listOf(g.rimTop, g.rimBottom)), shape)

/** Swallows touches that reach this area so they don't also hide the controls / skip songs behind it. */
fun Modifier.blockParentGestures(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            awaitPointerEvent(PointerEventPass.Main).changes.forEach { it.consume() }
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
    androidx.compose.foundation.Canvas(
        modifier.fillMaxWidth().height(40.dp)
            .pointerInput(Unit) {
                // finger on the knob: it sticks to the finger right away, in any direction (no fight with scrolling).
                // Elsewhere on the track: a sideways drag or a tap moves it - swiping up/down scrolls the panel instead.
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val knob = 14.dp.toPx()
                    fun xOf(v: Float): Float {
                        val f = ((v - r.value.start) / (r.value.endInclusive - r.value.start)).coerceIn(0f, 1f)
                        return knob + f * (size.width - 2 * knob)
                    }
                    fun upd(x: Float) {
                        val f = ((x - knob) / (size.width - 2 * knob)).coerceIn(0f, 1f)
                        cb.value(r.value.start + f * (r.value.endInclusive - r.value.start))
                    }
                    val onKnob = kotlin.math.abs(down.position.x - xOf(valueState.value)) < knob + 18.dp.toPx()
                    if (onKnob) {
                        down.consume()
                        // keep the spot where the knob was grabbed, so it does not jump under the finger
                        val grab = down.position.x - xOf(valueState.value)
                        while (true) {
                            val e = awaitPointerEvent()
                            val c = e.changes.firstOrNull { it.id == down.id } ?: break
                            if (!c.pressed) { c.consume(); break }
                            if (c.position.x != c.previousPosition.x) upd(c.position.x - grab)
                            c.consume()
                        }
                        return@awaitEachGesture
                    }
                    val start = awaitHorizontalTouchSlopOrCancellation(down.id) { c, _ -> c.consume() }
                    if (start != null) {
                        upd(start.position.x)
                        horizontalDrag(start.id) { upd(it.position.x); it.consume() }
                    } else {
                        // released without moving and nobody scrolled: a tap
                        val up = currentEvent.changes.firstOrNull { it.id == down.id }
                        if (up != null && !up.pressed && !up.isConsumed &&
                            (up.position - down.position).getDistance() < viewConfiguration.touchSlop) upd(down.position.x)
                    }
                }
            },
    ) {
        val knob = 14.dp.toPx()
        val f = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
        val y = size.height / 2
        val x = knob + f * (size.width - 2 * knob)
        val th = 5.dp.toPx()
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
    clickable {
        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
        cb.value()
    }
}

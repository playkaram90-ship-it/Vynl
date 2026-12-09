package app.vynl.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
    val fillTop: Color = if (dark) Color(0xFF4A4A4E).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.88f)
    val fillBottom: Color = if (dark) Color(0xFF1C1C1E).copy(alpha = 0.66f) else Color(0xFFF2F2F7).copy(alpha = 0.72f)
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
    androidx.compose.foundation.Canvas(
        modifier.fillMaxWidth().height(32.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    val knob = 14.dp.toPx()
                    fun upd(x: Float) {
                        val f = ((x - knob) / (size.width - 2 * knob)).coerceIn(0f, 1f)
                        cb.value(r.value.start + f * (r.value.endInclusive - r.value.start))
                    }
                    upd(down.position.x)
                    drag(down.id) { upd(it.position.x); it.consume() }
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

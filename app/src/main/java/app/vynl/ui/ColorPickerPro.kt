package app.vynl.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.Color as AColor

/**
 * Full colour picker: saturation/brightness field, rainbow hue bar, hex code and quick colours
 * (the first ones are taken from the album cover).
 */
@Composable
fun ColorPickerPro(color: Int, onChange: (Int) -> Unit, suggestions: List<Int>, g: GlassColors, modifier: Modifier = Modifier) {
    // keep our own HSV so the hue survives while dragging into grey/black
    var hsv by remember { mutableStateOf(FloatArray(3).also { AColor.colorToHSV(color, it) }) }
    var lastEmitted by remember { mutableStateOf(color) }
    if (color != lastEmitted) {
        hsv = FloatArray(3).also { AColor.colorToHSV(color, it) }
        lastEmitted = color
    }
    val change = rememberUpdatedState(onChange)
    fun emit(h: Float, s: Float, v: Float) {
        hsv = floatArrayOf(h, s, v)
        val c = AColor.HSVToColor(hsv)
        lastEmitted = c
        change.value(c)
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // saturation / brightness
        val hueColor = Color.hsv(hsv[0], 1f, 1f)
        Box(
            Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(16.dp))
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        fun upd(p: Offset) = emit(hsv[0], (p.x / size.width).coerceIn(0f, 1f), 1f - (p.y / size.height).coerceIn(0f, 1f))
                        upd(down.position)
                        drag(down.id) { upd(it.position); it.consume() }
                    }
                },
        ) {
            Canvas(Modifier.matchParentSize()) {
                drawRect(hueColor)
                drawRect(Brush.horizontalGradient(listOf(Color.White, Color.Transparent)))
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                val c = Offset(hsv[1] * size.width, (1f - hsv[2]) * size.height)
                drawCircle(Color(AColor.HSVToColor(hsv)), 11.dp.toPx(), c)
                drawCircle(Color.White, 12.dp.toPx(), c, style = Stroke(3.dp.toPx()))
                drawCircle(Color.Black.copy(alpha = 0.25f), 13.5f.dp.toPx(), c, style = Stroke(1.dp.toPx()))
            }
        }
        // hue
        Box(
            Modifier.fillMaxWidth().height(28.dp)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        fun upd(p: Offset) = emit((p.x / size.width).coerceIn(0f, 1f) * 359.9f, hsv[1].coerceAtLeast(0.25f), hsv[2].coerceAtLeast(0.3f))
                        upd(down.position)
                        drag(down.id) { upd(it.position); it.consume() }
                    }
                },
        ) {
            Canvas(Modifier.matchParentSize()) {
                val h = size.height
                drawRoundRect(
                    Brush.horizontalGradient((0..6).map { Color.hsv(it * 60f % 360f, 1f, 1f) }),
                    topLeft = Offset(0f, h * 0.2f), size = androidx.compose.ui.geometry.Size(size.width, h * 0.6f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(h * 0.3f),
                )
                val c = Offset(hsv[0] / 360f * size.width, h / 2)
                drawCircle(Color.hsv(hsv[0], 1f, 1f), h * 0.42f, c)
                drawCircle(Color.White, h * 0.44f, c, style = Stroke(3.dp.toPx()))
            }
        }
        // hex + quick colours
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(Color(AColor.HSVToColor(hsv)))
                .border(1.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(9.dp)))
            Text("#%06X".format(0xFFFFFF and AColor.HSVToColor(hsv)), color = g.content, fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.padding(start = 4.dp)) {
                items(suggestions) { s ->
                    Box(
                        Modifier.size(24.dp).clip(CircleShape).background(Color(s))
                            .border(1.dp, g.content.copy(alpha = 0.25f), CircleShape)
                            .clickable { val a = FloatArray(3); AColor.colorToHSV(s, a); emit(a[0], a[1], a[2]) },
                    )
                }
            }
        }
    }
}

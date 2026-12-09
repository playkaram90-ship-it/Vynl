package app.vynl.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixOff
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Undo
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.vynl.data.VinylAssets
import app.vynl.data.VinylDesign
import app.vynl.render.ColorUtil
import app.vynl.render.VinylRenderer
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val PX = 1024

private enum class Brush(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    PEN("Stift", Icons.Rounded.Edit), NEON("Neon", Icons.Rounded.Lightbulb),
    RAINBOW("Regenbogen", Icons.Rounded.Gradient), SPRAY("Spray", Icons.Rounded.BlurOn),
    ERASE("Radierer", Icons.Rounded.AutoFixOff),
}

private val PAINT_COLORS = listOf(
    0xFFFFFFFF, 0xFF111111, 0xFFFF2D92, 0xFFFF4F4F, 0xFFFF9F1A, 0xFFFFE14D, 0xFF5BFF8F,
    0xFF22E6FF, 0xFF3F7BFF, 0xFFB15BFF, 0xFFC9A227,
).map { it.toInt() }

/**
 * Paint right on the record: pens, glowing neon, rainbow and spray; mirror the strokes around the centre
 * for mandala patterns that look great while the record turns. Saved as a see-through layer of the design.
 */
@Composable
fun VinylPaintDialog(design: VinylDesign, art: Bitmap?, onDone: (String?) -> Unit, onCancel: () -> Unit) {
    val under = remember(design, art) { VinylRenderer.renderDisc(720, design.copy(drawing = null), art).asImageBitmap() }
    val layer = remember {
        Bitmap.createBitmap(PX, PX, Bitmap.Config.ARGB_8888).also { b ->
            VinylAssets.load(design.drawing)?.let { old -> android.graphics.Canvas(b).drawBitmap(old, null, android.graphics.Rect(0, 0, PX, PX), null) }
        }
    }
    val undo = remember { ArrayDeque<Bitmap>() }
    var tick by remember { mutableIntStateOf(0) }
    var brush by remember { mutableStateOf(Brush.PEN) }
    var color by remember { mutableIntStateOf(0xFFFF2D92.toInt()) }
    var width by remember { mutableFloatStateOf(0.25f) }
    var mirror by remember { mutableIntStateOf(1) }
    var hue by remember { mutableFloatStateOf(0f) }
    val palette = remember(art) { (PAINT_COLORS + ColorUtil.palette(art, 4)).distinct() }
    val canvas = remember { android.graphics.Canvas(layer) }
    val rnd = remember { kotlin.random.Random(3) }

    fun stroke(a: Offset, b: Offset) {
        val sw = PX * (0.004f + width * 0.05f)
        val c = if (brush == Brush.RAINBOW) { hue = (hue + 3f) % 360f; android.graphics.Color.HSVToColor(floatArrayOf(hue, 0.85f, 1f)) } else color
        val cxy = PX / 2f
        for (k in 0 until mirror) {
            val ang = (Math.PI * 2 * k / mirror)
            fun rot(o: Offset) = Offset(
                (cxy + (o.x - cxy) * cos(ang) - (o.y - cxy) * sin(ang)).toFloat(),
                (cxy + (o.x - cxy) * sin(ang) + (o.y - cxy) * cos(ang)).toFloat(),
            )
            val p1 = rot(a); val p2 = rot(b)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; style = Paint.Style.STROKE; strokeWidth = sw; this.color = c }
            when (brush) {
                Brush.ERASE -> { p.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR); p.strokeWidth = sw * 1.6f; canvas.drawLine(p1.x, p1.y, p2.x, p2.y, p) }
                Brush.NEON -> {
                    p.maskFilter = BlurMaskFilter(sw * 1.4f, BlurMaskFilter.Blur.NORMAL); p.strokeWidth = sw * 2.2f; p.alpha = 170
                    canvas.drawLine(p1.x, p1.y, p2.x, p2.y, p)
                    val core = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; style = Paint.Style.STROKE; strokeWidth = sw * 0.45f; this.color = 0xFFFFFFFF.toInt() }
                    canvas.drawLine(p1.x, p1.y, p2.x, p2.y, core)
                }
                Brush.SPRAY -> {
                    p.style = Paint.Style.FILL
                    repeat(14) {
                        val t = rnd.nextFloat(); val rr = sw * 1.8f * kotlin.math.sqrt(rnd.nextFloat()); val an = rnd.nextFloat() * 6.283f
                        p.alpha = 60 + rnd.nextInt(120)
                        canvas.drawCircle(p1.x + (p2.x - p1.x) * t + cos(an) * rr, p1.y + (p2.y - p1.y) * t + sin(an) * rr, sw * 0.12f, p)
                    }
                }
                else -> canvas.drawLine(p1.x, p1.y, p2.x, p2.y, p)
            }
        }
        tick++
    }

    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val g = GlassColors(dark = true)
        Box(Modifier.fillMaxSize().background(Color(0xF0101014)), contentAlignment = Alignment.Center) {
            BoxWithConstraints(Modifier.fillMaxSize().padding(12.dp)) {
                val wide = maxWidth > maxHeight
                val disc = @Composable { m: Modifier ->
                    Box(m.aspectRatio(1f), contentAlignment = Alignment.Center) {
                        Canvas(
                            Modifier.fillMaxSize().clip(CircleShape).pointerInput(Unit) {
                                awaitEachGesture {
                                    val down = awaitFirstDown()
                                    undo.addLast(layer.copy(Bitmap.Config.ARGB_8888, true)); if (undo.size > 12) undo.removeFirst()
                                    val k = PX / size.width.toFloat()
                                    var last = down.position * k
                                    stroke(last, last + Offset(0.5f, 0.5f))
                                    while (true) {
                                        val e = awaitPointerEvent()
                                        val ch = e.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!ch.pressed) break
                                        val now = ch.position * k
                                        stroke(last, now); last = now
                                        ch.consume()
                                    }
                                }
                            },
                        ) {
                            @Suppress("UNUSED_EXPRESSION") tick
                            val s = IntSize(size.width.roundToInt(), size.height.roundToInt())
                            drawImage(under, dstOffset = IntOffset.Zero, dstSize = s)
                            drawImage(layer.asImageBitmap(), dstOffset = IntOffset.Zero, dstSize = s)
                        }
                    }
                }
                val tools = @Composable { m: Modifier ->
                    Column(m.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Auf der Platte malen", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Brush.entries.forEach { b -> IconChip(b.icon, b.label, brush == b, g, Modifier) { brush = b } }
                        }
                        if (brush != Brush.RAINBOW && brush != Brush.ERASE) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            palette.forEach { c ->
                                Box(Modifier.size(34.dp).clip(CircleShape).background(Color(c))
                                    .border(if (c == color) 3.dp else 1.dp, if (c == color) Color.White else Color.White.copy(alpha = 0.3f), CircleShape)
                                    .tap { color = c })
                            }
                        }
                        Text("Pinselgröße", color = g.subtle, style = MaterialTheme.typography.labelMedium)
                        GlassSlider(width, { width = it }, 0f..1f, g)
                        Text("Spiegeln im Kreis – Muster, die sich mitdrehen", color = g.subtle, style = MaterialTheme.typography.labelMedium)
                        Segmented(listOf("Aus", "2×", "4×", "6×", "8×"), listOf(1, 2, 4, 6, 8).indexOf(mirror), g) { i -> mirror = listOf(1, 2, 4, 6, 8)[i] }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IconChip(Icons.Rounded.Undo, "Zurück", false, g, Modifier.weight(1f)) {
                                undo.removeLastOrNull()?.let { prev -> layer.eraseColor(0); canvas.drawBitmap(prev, 0f, 0f, null); tick++ }
                            }
                            IconChip(Icons.Rounded.DeleteOutline, "Alles weg", false, g, Modifier.weight(1f)) {
                                undo.addLast(layer.copy(Bitmap.Config.ARGB_8888, true)); layer.eraseColor(0); tick++
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LayoutChip("Abbrechen", false, g, Modifier.weight(1f), onCancel)
                            IconChip(Icons.Rounded.Check, "Auf die Platte", true, g, Modifier.weight(1f)) {
                                val empty = run { val px = IntArray(64 * 64); Bitmap.createScaledBitmap(layer, 64, 64, true).getPixels(px, 0, 64, 0, 0, 64, 64); px.none { (it ushr 24) > 8 } }
                                onDone(if (empty) null else VinylAssets.store(layer.copy(Bitmap.Config.ARGB_8888, false), png = true))
                            }
                        }
                    }
                }
                if (wide) Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    disc(Modifier.weight(1f).fillMaxSize().padding(8.dp))
                    tools(Modifier.widthIn(max = 380.dp).fillMaxWidth(0.42f))
                } else Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    disc(Modifier.fillMaxWidth().padding(4.dp))
                    tools(Modifier.fillMaxWidth().weight(1f))
                }
            }
        }
    }
}

@Suppress("unused") private fun Color.argbInt() = toArgb()

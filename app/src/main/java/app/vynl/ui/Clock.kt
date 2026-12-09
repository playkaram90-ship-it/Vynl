package app.vynl.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import app.vynl.R
import app.vynl.data.ClockEffect
import app.vynl.data.ClockFont
import app.vynl.data.ClockColor
import app.vynl.data.Settings
import app.vynl.music.SleepTimer
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ClockFonts {
    private val anton = FontFamily(Font(R.font.anton))
    private val dmSerif = FontFamily(Font(R.font.dm_serif_display))
    private val pacifico = FontFamily(Font(R.font.pacifico))
    private val marker = FontFamily(Font(R.font.permanent_marker))

    fun family(f: ClockFont): FontFamily = when (f) {
        ClockFont.MODERN -> FontFamily.SansSerif
        ClockFont.THIN -> FontFamily.SansSerif
        ClockFont.CLASSIC -> FontFamily.Serif
        ClockFont.ELEGANT -> dmSerif
        ClockFont.POSTER -> anton
        ClockFont.HAND -> pacifico
        ClockFont.MARKER -> marker
        ClockFont.DIGITAL -> FontFamily.Monospace
    }

    fun weight(f: ClockFont): FontWeight = when (f) {
        ClockFont.MODERN -> FontWeight.Bold
        ClockFont.THIN -> FontWeight.Thin
        ClockFont.CLASSIC -> FontWeight.Bold
        ClockFont.DIGITAL -> FontWeight.Medium
        else -> FontWeight.Normal
    }
}

/** The clock's main colour and a second one for gradients. */
fun clockColors(s: Settings, art: Bitmap?, onBg: Color): Pair<Color, Color> {
    val dark = onBg.red > 0.5f
    return when (s.clockColorMode) {
        ClockColor.WHITE -> onBg to onBg.copy(alpha = 0.75f)
        ClockColor.AUTO -> autoLyricsColors(art, dark).let { Color(it.first) to Color(it.second) }
        ClockColor.DARK -> darkCoverColors(art, dark)
        ClockColor.CUSTOM -> {
            val hsv = FloatArray(3); android.graphics.Color.colorToHSV(s.clockColor, hsv); hsv[0] = (hsv[0] + 40f) % 360f
            Color(s.clockColor) to Color(android.graphics.Color.HSVToColor(hsv))
        }
    }
}

/**
 * Deep, dark tones of the cover (e.g. dark wine red, night blue, forest green). On a dark background they
 * are lifted just enough to stay readable.
 */
fun darkCoverColors(art: Bitmap?, darkBg: Boolean): Pair<Color, Color> {
    val pal = app.vynl.render.ColorUtil.palette(art, 5).sortedByDescending { app.vynl.render.ColorUtil.saturation(it) }
    fun deep(c: Int): Color {
        val hsv = FloatArray(3); android.graphics.Color.colorToHSV(c, hsv)
        hsv[1] = hsv[1].coerceIn(0.45f, 0.85f)
        hsv[2] = if (darkBg) 0.62f else 0.3f
        return Color(android.graphics.Color.HSVToColor(hsv))
    }
    val a = pal.firstOrNull() ?: 0xFF5A3A6A.toInt()
    val b = pal.getOrNull(1) ?: a
    return deep(a) to deep(b)
}

/**
 * Big clock for the deco view, with the date below. Font, colour and effect (neon, reflection, …) come from
 * the settings. [alignEnd] / [center] align the lines when the clock sits on the right or in the middle.
 */
@Composable
fun ClockView(s: Settings, art: Bitmap?, onBg: Color, fontSize: TextUnit, center: Boolean, alignEnd: Boolean, modifier: Modifier = Modifier) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(s.clockSeconds) {
        while (isActive) {
            now = System.currentTimeMillis()
            delay(if (s.clockSeconds) 1000 - now % 1000 else 60_000 - now % 60_000)
        }
    }
    val sleepEnd by SleepTimer.endAt.collectAsState()
    val pattern = (if (s.clock24h) "HH:mm" else "h:mm") + (if (s.clockSeconds) ":ss" else "")
    val time = remember(now, pattern) { SimpleDateFormat(pattern, Locale.GERMAN).format(Date(now)) }
    val date = remember(now / 60_000) { SimpleDateFormat("EEEE, d. MMMM", Locale.GERMAN).format(Date(now)) }
    val sleep = when {
        sleepEnd == null -> null
        sleepEnd == SleepTimer.AFTER_SONG -> "Schlaf-Timer: nach diesem Lied"
        else -> "Schlaf-Timer: noch ${SleepTimer.minutesLeft()} Min."
    }
    val (c1, c2) = remember(s.clockColorMode, s.clockColor, art, onBg) { clockColors(s, art, onBg) }
    val neon = s.clockEffect == ClockEffect.NEON
    val flicker = if (neon) rememberInfiniteTransition(label = "neon").animateFloat(0.82f, 1f, infiniteRepeatable(tween(2600), RepeatMode.Reverse), label = "n").value else 1f

    val measurer = rememberTextMeasurer()
    val family = ClockFonts.family(s.clockFont)
    val timeStyle = TextStyle(fontFamily = family, fontWeight = ClockFonts.weight(s.clockFont), fontSize = fontSize,
        letterSpacing = if (s.clockFont == ClockFont.THIN) (-0.02).em else 0.em)
    val smallStyle = TextStyle(fontFamily = if (s.clockFont == ClockFont.DIGITAL) family else FontFamily.SansSerif,
        fontWeight = FontWeight.Medium, fontSize = fontSize * 0.24f, letterSpacing = 0.04.em)
    val tl = measurer.measure(time, timeStyle)
    val extra = listOfNotNull(if (s.clockDate) date else null, sleep).joinToString("\n")
    val dl = if (extra.isNotEmpty()) measurer.measure(extra, smallStyle) else null

    val density = LocalDensity.current
    val fpx = with(density) { fontSize.toPx() }
    val pad = fpx * (if (neon) 0.45f else 0.2f)
    val reflect = s.clockEffect == ClockEffect.REFLECT
    val reflH = if (reflect) tl.size.height * 0.55f else 0f
    val contentW = maxOf(tl.size.width, dl?.size?.width ?: 0).toFloat()
    val totalW = contentW + pad * 2
    val totalH = tl.size.height + (dl?.size?.height ?: 0) + reflH + pad * 2
    fun x(w: Int) = pad + when { center -> (contentW - w) / 2f; alignEnd -> contentW - w; else -> 0f }

    Canvas(modifier.size(with(density) { totalW.toDp() }, with(density) { totalH.toDp() })) {
        val timeTop = pad
        val brush = when (s.clockEffect) {
            ClockEffect.GRADIENT -> Brush.linearGradient(listOf(c1, c2), Offset(x(tl.size.width), timeTop), Offset(x(tl.size.width) + tl.size.width, timeTop + tl.size.height))
            else -> null
        }
        val topLeft = Offset(x(tl.size.width), timeTop)
        when (s.clockEffect) {
            ClockEffect.PLAIN -> drawText(tl, c1, topLeft)
            ClockEffect.SHADOW -> drawText(tl, c1, topLeft, shadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, fpx * 0.04f), fpx * 0.18f))
            ClockEffect.NEON -> neonText(tl, c1, topLeft, fpx, flicker)
            ClockEffect.OUTLINE -> {
                drawText(tl, c1.copy(alpha = 0.12f), topLeft)
                drawText(tl, c1, topLeft, drawStyle = Stroke(fpx * 0.022f))
            }
            ClockEffect.GRADIENT -> drawText(tl, brush!!, topLeft, shadow = Shadow(Color.Black.copy(alpha = 0.3f), Offset(0f, fpx * 0.03f), fpx * 0.12f))
            ClockEffect.REFLECT -> {
                drawText(tl, c1, topLeft, shadow = Shadow(Color.Black.copy(alpha = 0.25f), Offset(0f, fpx * 0.02f), fpx * 0.08f))
                // mirror image under the time, fading out like on a glossy table
                val pivot = timeTop + tl.lastBaseline + fpx * 0.05f
                scale(1f, -1f, Offset(0f, pivot)) {
                    drawText(tl, Brush.verticalGradient(listOf(c1.copy(alpha = 0f), c1.copy(alpha = 0.06f), c1.copy(alpha = 0.38f)),
                        startY = timeTop + tl.size.height * 0.25f, endY = timeTop + tl.lastBaseline), topLeft)
                }
            }
        }
        if (dl != null) {
            val top = timeTop + tl.size.height + reflH * 0.95f - (if (reflect) 0f else fpx * 0.05f)
            val o = Offset(x(dl.size.width), top)
            val small = lerp(c1, onBg, 0.35f).copy(alpha = 0.85f)
            if (neon) neonText(dl, c1, o, fpx * 0.3f, flicker)
            else drawText(dl, small, o, shadow = if (s.clockEffect == ClockEffect.PLAIN) null else Shadow(Color.Black.copy(alpha = 0.35f), Offset(0f, 2f), fpx * 0.06f))
        }
    }
}

/** Glowing tube look: wide soft glow, tighter glow, then an almost white core. */
private fun DrawScope.neonText(tl: TextLayoutResult, c: Color, o: Offset, fpx: Float, flicker: Float) {
    drawText(tl, c.copy(alpha = 0.55f * flicker), o, shadow = Shadow(c.copy(alpha = flicker), Offset.Zero, fpx * 0.45f))
    drawText(tl, c.copy(alpha = 0.8f), o, shadow = Shadow(c, Offset.Zero, fpx * 0.16f))
    drawText(tl, lerp(c, Color.White, 0.65f), o, shadow = Shadow(c, Offset.Zero, fpx * 0.05f))
}

/** A ready-made neon colour palette for the colour picker. */
val NeonColors = listOf(0xFFFF2BD6, 0xFF22E6FF, 0xFFB6FF3B, 0xFFFF8A00, 0xFFFF3B5C, 0xFF8A5CFF, 0xFFFFFFFF).map { it.toInt() }

fun clockBaseSize(minDimDp: Float): Float = (minDimDp * 0.11f).coerceIn(36f, 110f)

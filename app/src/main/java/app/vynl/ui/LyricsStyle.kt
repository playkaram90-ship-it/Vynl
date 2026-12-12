package app.vynl.ui

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.vynl.R
import app.vynl.data.ArabicFont
import app.vynl.data.LyricsAlign
import app.vynl.data.LyricsColorMode
import app.vynl.data.LyricsFont
import app.vynl.data.Settings
import app.vynl.render.ColorUtil
import android.graphics.Color as AColor

/** How the lyrics look: colours of the sung part (a gradient), fonts for Latin and Arabic, alignment. */
data class LyricsLook(
    val base: Color,
    val sungA: Color,
    val sungB: Color,
    val font: LyricsFontSpec,
    val align: LyricsAlign = LyricsAlign.AUTO,
) {
    val glow: Color get() = sungA.copy(alpha = 0.45f)
    companion object {
        fun plain(c: Color) = LyricsLook(c, c, c, LyricsFontSpec.of(LyricsFont.CLASSIC))
    }
}

data class LyricsFontSpec(
    val latin: FontFamily, val latinWeight: FontWeight,
    val arabic: FontFamily, val arabicWeight: FontWeight,
    val latinScale: Float = 1f, val arabicScale: Float = 1.08f,
) {
    fun family(rtl: Boolean) = if (rtl) arabic else latin
    fun weight(rtl: Boolean) = if (rtl) arabicWeight else latinWeight
    fun scale(rtl: Boolean) = if (rtl) arabicScale else latinScale

    companion object {
        private val anton = FontFamily(Font(R.font.anton))
        private val lalezar = FontFamily(Font(R.font.lalezar))
        private val pacifico = FontFamily(Font(R.font.pacifico))
        private val ruqaa = FontFamily(Font(R.font.aref_ruqaa_bold, FontWeight.Bold))
        private val dmSerif = FontFamily(Font(R.font.dm_serif_display))
        private val amiri = FontFamily(Font(R.font.amiri_bold, FontWeight.Bold))
        private val marker = FontFamily(Font(R.font.permanent_marker))
        private val rakkas = FontFamily(Font(R.font.rakkas))

        /** [f] with the Arabic / Persian font the user picked ("Passend" keeps the partner of [f]). */
        fun of(f: LyricsFont, ar: ArabicFont): LyricsFontSpec {
            val spec = of(f)
            return when (ar) {
                ArabicFont.AUTO -> spec
                ArabicFont.AMIRI -> spec.copy(arabic = amiri, arabicWeight = FontWeight.Bold, arabicScale = 1.1f)
                ArabicFont.RUQAA -> spec.copy(arabic = ruqaa, arabicWeight = FontWeight.Bold, arabicScale = 1.15f)
                ArabicFont.LALEZAR -> spec.copy(arabic = lalezar, arabicWeight = FontWeight.Normal, arabicScale = 1.12f)
                ArabicFont.RAKKAS -> spec.copy(arabic = rakkas, arabicWeight = FontWeight.Normal, arabicScale = 1.08f)
            }
        }

        fun of(f: LyricsFont): LyricsFontSpec = when (f) {
            LyricsFont.CLASSIC -> LyricsFontSpec(FontFamily.Serif, FontWeight.Bold, FontFamily.Serif, FontWeight.Bold)
            LyricsFont.MODERN -> LyricsFontSpec(FontFamily.SansSerif, FontWeight.ExtraBold, FontFamily.SansSerif, FontWeight.Bold)
            LyricsFont.POSTER -> LyricsFontSpec(anton, FontWeight.Normal, lalezar, FontWeight.Normal, latinScale = 1.12f, arabicScale = 1.12f)
            LyricsFont.ELEGANT -> LyricsFontSpec(dmSerif, FontWeight.Normal, amiri, FontWeight.Bold, latinScale = 1.06f, arabicScale = 1.1f)
            LyricsFont.HAND -> LyricsFontSpec(pacifico, FontWeight.Normal, ruqaa, FontWeight.Bold, latinScale = 0.95f, arabicScale = 1.15f)
            LyricsFont.MARKER -> LyricsFontSpec(marker, FontWeight.Normal, rakkas, FontWeight.Normal, latinScale = 1f, arabicScale = 1.08f)
        }
    }
}

private fun hsv(c: Int) = FloatArray(3).also { AColor.colorToHSV(c, it) }

/** Make a colour readable on the background: bright and vivid on dark, deep on light backgrounds. */
private fun fit(c: Int, darkBg: Boolean): Int {
    val h = hsv(c)
    return if (darkBg) AColor.HSVToColor(floatArrayOf(h[0], h[1].coerceIn(0.4f, 0.8f), h[2].coerceAtLeast(0.95f)))
    else AColor.HSVToColor(floatArrayOf(h[0], h[1].coerceAtLeast(0.65f), h[2].coerceIn(0.35f, 0.6f)))
}

internal fun shiftHue(c: Int, deg: Float): Int { val h = hsv(c); h[0] = (h[0] + deg + 360f) % 360f; return AColor.HSVToColor(h) }

/** Two colours for the sung part, picked from the cover. Grey covers get a soft silver/graphite look. */
fun autoLyricsColors(art: Bitmap?, darkBg: Boolean): Pair<Int, Int> {
    val pal = ColorUtil.palette(art, 6)
    val vivid = pal.filter { ColorUtil.saturation(it) > 0.25f }.sortedByDescending { ColorUtil.saturation(it) }
    if (vivid.isEmpty()) {
        return if (darkBg) 0xFFFFFFFF.toInt() to 0xFFB9C6D6.toInt() else 0xFF111111.toInt() to 0xFF55606E.toInt()
    }
    val a = fit(vivid[0], darkBg)
    val second = vivid.drop(1).firstOrNull { hueDistance(it, vivid[0]) > 25f }
    val b = fit(second ?: shiftHue(vivid[0], 40f), darkBg)
    return a to b
}

private fun hueDistance(a: Int, b: Int): Float {
    val d = kotlin.math.abs(hsv(a)[0] - hsv(b)[0])
    return minOf(d, 360f - d)
}

@Composable
fun rememberLyricsLook(settings: Settings, art: Bitmap?, onBg: Color): LyricsLook {
    val dark = onBg.red > 0.5f
    return remember(settings.lyricsColorMode, settings.lyricsColor, settings.lyricsFont, settings.lyricsAlign, settings.arabicFont, art, dark) {
        val font = LyricsFontSpec.of(settings.lyricsFont, settings.arabicFont)
        val (a, b) = when (settings.lyricsColorMode) {
            LyricsColorMode.WHITE -> onBg.toArgbInt() to onBg.toArgbInt()
            LyricsColorMode.AUTO -> autoLyricsColors(art, dark)
            LyricsColorMode.CUSTOM -> settings.lyricsColor to shiftHue(settings.lyricsColor, 35f)
        }
        LyricsLook(onBg, Color(a), Color(b), font, settings.lyricsAlign)
    }
}

private fun Color.toArgbInt(): Int = AColor.argb((alpha * 255).toInt(), (red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt())

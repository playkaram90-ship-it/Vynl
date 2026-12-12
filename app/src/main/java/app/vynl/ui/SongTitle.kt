package app.vynl.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import app.vynl.data.Settings
import app.vynl.data.SongInfo
import app.vynl.data.TitleFont

/**
 * Song title and artist, the way the user wants them: plain, in the cover's gradient, or "Eigene" -
 * own colour (or own two-colour gradient), own font (the lyrics fonts, Arabic titles get the Arabic partner)
 * and own size.
 */
@Composable
fun SongTitleText(
    title: String,
    artist: String,
    settings: Settings,
    art: Bitmap?,
    onBg: Color,
    titleSp: Float,
    modifier: Modifier = Modifier,
    center: Boolean = false,
    /** Plain = like "Schlicht" even if the setting says otherwise (e.g. the big title at the bottom keeps its serif look). */
    serif: Boolean = false,
) {
    val mode = settings.songInfo
    val (c1, c2) = remember(art, onBg) { autoLyricsColors(art, onBg.red > 0.5f).let { Color(it.first) to Color(it.second) } }
    val custom = mode == SongInfo.CUSTOM
    val brush: Brush? = when {
        custom && settings.songGradient -> Brush.linearGradient(listOf(Color(settings.songColorA), Color(settings.songColorB)))
        custom -> null
        mode == SongInfo.GRADIENT -> Brush.linearGradient(listOf(c1, c2))
        else -> null
    }
    val solid = if (custom && !settings.songGradient) Color(settings.songColorA) else onBg
    val k = if (custom) settings.songScale else 1f
    val font = if (custom) settings.songFont.lyrics?.let { LyricsFontSpec.of(it, settings.arabicFont) } else null
    fun family(t: String): FontFamily? = font?.family(isRtl(t)) ?: if (serif) FontFamily.Serif else null
    fun weight(t: String, title: Boolean): FontWeight = font?.weight(isRtl(t)) ?: if (title) FontWeight.SemiBold else FontWeight.Normal
    fun scale(t: String): Float = font?.scale(isRtl(t)) ?: 1f
    val align = if (center) TextAlign.Center else TextAlign.Start
    Column(modifier, horizontalAlignment = if (center) Alignment.CenterHorizontally else Alignment.Start) {
        val ts = TextStyle(
            fontFamily = family(title), fontWeight = weight(title, true), fontSize = (titleSp * k * scale(title)).sp,
            letterSpacing = 0.01.em, textAlign = align, textDirection = TextDirection.Content,
        )
        val asty = TextStyle(
            fontFamily = family(artist), fontWeight = weight(artist, false), fontSize = (titleSp * 0.78f * k * scale(artist)).sp,
            letterSpacing = 0.04.em, textAlign = align, textDirection = TextDirection.Content,
        )
        if (brush != null) {
            Text(title, style = ts.copy(brush = brush), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(artist, style = asty.copy(brush = brush, alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        } else {
            Text(title, style = ts, color = solid.copy(alpha = if (custom) 1f else 0.9f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(artist, style = asty, color = solid.copy(alpha = if (custom) 0.8f else 0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** For the panel: a few nice starting colours. */
internal val SongSwatches = listOf(
    0xFFFFFFFF, 0xFFFFC2D6, 0xFFFF5A8A, 0xFFFF9F0A, 0xFFFFD36E, 0xFF34C759, 0xFF40C8E0, 0xFF0A84FF, 0xFF9D8CFF, 0xFFBF5AF2, 0xFF161616,
).map { it.toInt() }

/** Tiny check whether a [TitleFont] has an own face (for the chips' "Aa"). */
internal fun TitleFont.sample(): LyricsFontSpec? = lyrics?.let { LyricsFontSpec.of(it) }

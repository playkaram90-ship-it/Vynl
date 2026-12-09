package app.vynl.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.vynl.lyrics.LyricsState
import kotlin.math.abs

/** True when the first letter of the text belongs to a right-to-left script (Arabic, Hebrew, Persian, Urdu …). */
fun isRtl(text: String): Boolean {
    for (ch in text) {
        when (Character.getDirectionality(ch)) {
            Character.DIRECTIONALITY_RIGHT_TO_LEFT, Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> return true
            Character.DIRECTIONALITY_LEFT_TO_RIGHT -> return false
        }
    }
    return false
}

/**
 * Karaoke-style lyrics: the current line is big, glows and fills up while it is sung - left to right for
 * Latin text, right to left for Arabic. Tap a line to jump there in the song; scroll freely, after a few
 * seconds the view follows the song again.
 */
@Composable
fun LyricsView(
    state: LyricsState,
    positionMs: Long,
    look: LyricsLook,
    centered: Boolean,
    modifier: Modifier = Modifier,
    onSeek: ((Long) -> Unit)? = null,
    onSearch: (() -> Unit)? = null,
) {
    val color = look.base
    val glow = Shadow(look.glow, blurRadius = 30f)
    when (state) {
        is LyricsState.Synced -> {
            val lines = state.lines
            // Arabic songs look best centred; Latin text sits at the side in landscape
            val rtlSong = remember(lines) { lines.count { isRtl(it.text) } * 2 > lines.count { it.text.isNotBlank() } }
            val center = when (look.align) {
                app.vynl.data.LyricsAlign.CENTER -> true
                app.vynl.data.LyricsAlign.START -> false
                app.vynl.data.LyricsAlign.AUTO -> centered || rtlSong
            }
            val idx = lines.indexOfLast { it.timeMs <= positionMs + 250 }.coerceAtLeast(0)
            val list = rememberLazyListState()
            // follow the song, except while / shortly after the user scrolls by hand
            var userAt by remember { mutableLongStateOf(0L) }
            var dragging by remember { mutableStateOf(false) }
            LaunchedEffect(list) {
                list.interactionSource.interactions.collect {
                    when (it) {
                        is DragInteraction.Start -> dragging = true
                        is DragInteraction.Stop, is DragInteraction.Cancel -> { dragging = false; userAt = System.currentTimeMillis() }
                    }
                }
            }
            var resume by remember { mutableStateOf(0) }
            LaunchedEffect(userAt) { if (userAt != 0L) { kotlinx.coroutines.delay(4000); resume++ } }
            val following = !dragging && System.currentTimeMillis() - userAt >= 4000
            LaunchedEffect(idx, following, resume) { if (following) list.animateScrollToItem(idx) }
            BoxWithConstraints(modifier) {
                val pad = (maxHeight / 2 - 30.dp).coerceAtLeast(0.dp)
                LazyColumn(
                    state = list,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = pad, bottom = pad),
                ) {
                    itemsIndexed(lines) { i, line ->
                        val dist = abs(i - idx)
                        val current = i == idx && positionMs + 250 >= line.timeMs
                        val scale by animateFloatAsState(if (current) 1f else 0.78f, tween(450), label = "s")
                        val alpha by animateFloatAsState(
                            when { current -> 1f; dist == 1 -> 0.5f; dist == 2 -> 0.3f; else -> 0.16f }, tween(450), label = "a",
                        )
                        val text = line.text.ifBlank { "♪ ♪ ♪" }
                        val rtl = remember(text) { isRtl(text) }
                        val origin = when {
                            center -> TransformOrigin(0.5f, 0.5f)
                            rtl -> TransformOrigin(1f, 0.5f)
                            else -> TransformOrigin(0f, 0.5f)
                        }
                        val progress = if (current) {
                            val end = lines.getOrNull(i + 1)?.timeMs ?: (line.timeMs + 4000)
                            ((positionMs - line.timeMs).toFloat() / (end - line.timeMs).coerceAtLeast(1)).coerceIn(0f, 1f)
                        } else 0f
                        val k = look.font.scale(rtl)
                        val style = TextStyle(
                            fontFamily = look.font.family(rtl),
                            fontWeight = look.font.weight(rtl),
                            fontSize = (if (centered) 30.sp else 36.sp) * k,
                            lineHeight = (if (centered) 38.sp else 46.sp) * k,
                            textAlign = if (center) TextAlign.Center else TextAlign.Start,
                            textDirection = TextDirection.Content,
                            color = color,
                        )
                        Box(
                            Modifier.fillMaxWidth()
                                .clickable(
                                    enabled = onSeek != null,
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) { userAt = 0L; onSeek?.invoke(line.timeMs) }
                                .padding(vertical = 7.dp)
                                .graphicsLayer { scaleX = scale; scaleY = scale; this.alpha = alpha; transformOrigin = origin },
                        ) {
                            if (current) KaraokeText(text, style, look, glow, progress, rtl)
                            else Text(text, Modifier.fillMaxWidth(), style = style)
                        }
                    }
                }
            }
        }
        is LyricsState.Plain -> {
            Box(modifier) {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 40.dp)) {
                    itemsIndexed(state.lines) { _, l ->
                        Text(l, color = color.copy(alpha = 0.85f), fontFamily = FontFamily.Serif, fontSize = 20.sp, lineHeight = 28.sp,
                            style = TextStyle(textDirection = TextDirection.Content),
                            textAlign = if (centered || look.align == app.vynl.data.LyricsAlign.CENTER || isRtl(l)) TextAlign.Center else TextAlign.Start,
                            modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
        else -> {
            val msg = when (state) {
                LyricsState.Loading -> "Lyrics werden geladen …"
                LyricsState.NotFound -> "Keine Lyrics automatisch gefunden."
                LyricsState.Instrumental -> "♪  Instrumental  ♪"
                LyricsState.Offline -> "Keine Internetverbindung – Lyrics brauchen Internet."
                else -> "Starte einen Song, um die Lyrics zu sehen."
            }
            Box(modifier, contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(msg, color = color.copy(alpha = 0.6f), fontFamily = FontFamily.Serif, fontSize = 20.sp, textAlign = TextAlign.Center)
                    if (onSearch != null && (state == LyricsState.NotFound || state == LyricsState.Offline)) {
                        Text(
                            "Lyrics selbst suchen",
                            color = color,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.glass(GlassColors(color.red > 0.5f), RoundedCornerShape(50))
                                .clickable(onClick = onSearch).padding(horizontal = 18.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * The sung part of the line is drawn in full colour on top of a dimmed copy. The fill runs through the
 * wrapped lines one after the other and follows the reading direction of each line.
 */
@Composable
private fun KaraokeText(text: String, style: TextStyle, look: LyricsLook, glow: Shadow, progress: Float, rtl: Boolean) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    // gradient over the width of the text itself, running in reading direction
    val brush = layout?.let { l ->
        val left = (0 until l.lineCount).minOf { l.getLineLeft(it) }
        val right = (0 until l.lineCount).maxOf { l.getLineRight(it) }
        val cs = if (rtl) listOf(look.sungB, look.sungA) else listOf(look.sungA, look.sungB)
        Brush.horizontalGradient(cs, startX = left, endX = right.coerceAtLeast(left + 1f))
    } ?: SolidColor(look.sungA)
    Box(Modifier.fillMaxWidth()) {
        Text(text, Modifier.fillMaxWidth(), style = style.copy(color = look.base.copy(alpha = 0.42f)), onTextLayout = { layout = it })
        Text(
            text,
            Modifier.fillMaxWidth().drawWithContent {
                val l = layout ?: return@drawWithContent
                val widths = (0 until l.lineCount).map { l.getLineRight(it) - l.getLineLeft(it) }
                var left = widths.sum() * progress
                val bleed = 40f
                for (i in 0 until l.lineCount) {
                    if (left <= 0f) break
                    val fill = minOf(left, widths[i])
                    left -= fill
                    val rtl = l.getParagraphDirection(l.getLineStart(i)) == ResolvedTextDirection.Rtl
                    val top = l.getLineTop(i) - if (i == 0) bleed else 0f
                    val bottom = l.getLineBottom(i) + if (i == l.lineCount - 1) bleed else 0f
                    val x0 = if (rtl) l.getLineRight(i) - fill else l.getLineLeft(i) - bleed
                    val x1 = if (rtl) l.getLineRight(i) + bleed else l.getLineLeft(i) + fill
                    clipRect(x0, top, x1, bottom) { this@drawWithContent.drawContent() }
                }
            },
            style = style.copy(brush = brush, shadow = glow),
        )
    }
}

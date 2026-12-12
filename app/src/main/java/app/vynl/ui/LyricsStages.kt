package app.vynl.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.vynl.lyrics.LyricsState

/**
 * "Untertitel": the record keeps the whole stage, the sung line runs along at the bottom like film subtitles
 * (with the karaoke fill), the next line already waits small below it. A soft shade behind keeps it readable
 * on any record and background.
 */
@Composable
fun SubtitleLyrics(
    state: LyricsState,
    positionMs: Long,
    look: LyricsLook,
    position: () -> Long,
    modifier: Modifier = Modifier,
    big: Boolean = false,
    scale: Float = 1f,
    clean: Boolean = true,
) {
    val lines = (state as? LyricsState.Synced)?.lines ?: return
    val idx = lines.indexOfLast { it.timeMs <= positionMs + 250 }
    val darkBg = look.base.red > 0.5f
    val shade = if (darkBg) Color.Black else Color.White
    Box(
        modifier.fillMaxWidth().testTag("subtitleLyrics")
            .drawBehind {
                // shade from nothing (top) to soft at the bottom: the record stays visible above
                val top = -size.height * 0.6f
                drawRect(Brush.verticalGradient(0f to Color.Transparent, 0.5f to shade.copy(alpha = 0.25f), 1f to shade.copy(alpha = 0.55f),
                    startY = top, endY = size.height), topLeft = Offset(0f, top), size = androidx.compose.ui.geometry.Size(size.width, size.height - top))
            }
            .padding(horizontal = 24.dp, vertical = 14.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedContent(
            idx,
            transitionSpec = {
                (fadeIn(tween(380)) + slideInVertically(tween(420, easing = FastOutSlowInEasing)) { it / 4 }) togetherWith
                    (fadeOut(tween(200)) + slideOutVertically(tween(260)) { -it / 5 })
            },
            contentAlignment = Alignment.BottomCenter, label = "subtitle",
        ) { i ->
            Column(Modifier.fillMaxWidth().widthIn(max = 900.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                val line = lines.getOrNull(i)
                if (line != null) {
                    val text = line.text.ifBlank { "♪" }
                    val rtl = remember(text) { isRtl(text) }
                    val k = look.font.scale(rtl) * scale
                    val style = TextStyle(
                        fontFamily = look.font.family(rtl), fontWeight = look.font.weight(rtl),
                        fontSize = (if (big) 38.sp else 28.sp) * k,
                        lineHeight = (if (big) 48.sp else 36.sp) * k * (if (rtl) RtlLineHeight else 1f),
                        textAlign = TextAlign.Center, textDirection = TextDirection.Content, color = look.base,
                        shadow = Shadow(shade.copy(alpha = 0.55f), blurRadius = 18f),
                    )
                    val end = lines.getOrNull(i + 1)?.timeMs ?: (line.timeMs + 4000)
                    KaraokeText(text, style, look, Shadow(shade.copy(alpha = 0.5f), blurRadius = 16f), line.timeMs, end, position, rtl, clean)
                }
                val next = lines.getOrNull(i + 1)?.text?.takeIf { it.isNotBlank() }
                if (next != null) {
                    val rtl = remember(next) { isRtl(next) }
                    Text(
                        next, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        style = TextStyle(
                            fontFamily = look.font.family(rtl), fontWeight = look.font.weight(rtl),
                            fontSize = (if (big) 22.sp else 17.sp) * look.font.scale(rtl) * scale,
                            textAlign = TextAlign.Center, textDirection = TextDirection.Content,
                            color = look.base.copy(alpha = 0.55f), shadow = Shadow(shade.copy(alpha = 0.4f), blurRadius = 12f),
                        ),
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }
        }
    }
}

/**
 * "Poster": the sung line stands huge like a quote on a poster - big quote mark, the line in the lyrics font
 * (sized to fit), song and artist small under a hairline. The record stays dimmed in the background.
 */
@Composable
fun PosterLyrics(
    state: LyricsState,
    positionMs: Long,
    look: LyricsLook,
    title: String,
    artist: String,
    modifier: Modifier = Modifier,
    big: Boolean = false,
    scale: Float = 1f,
) {
    val lines = (state as? LyricsState.Synced)?.lines
    val plain = (state as? LyricsState.Plain)?.lines
    val idx = lines?.indexOfLast { it.timeMs <= positionMs + 250 } ?: -1
    // plain lyrics have no timing: show their first real line as the quote
    val text = when {
        lines != null -> lines.getOrNull(idx)?.text?.ifBlank { "♪" } ?: "♪"
        plain != null -> plain.firstOrNull { it.isNotBlank() } ?: return
        else -> return
    }
    val darkBg = look.base.red > 0.5f
    val shade = if (darkBg) Color.Black else Color.White
    val layoutRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Box(
        modifier.fillMaxSize().testTag("posterLyrics")
            .drawBehind {
                // dim the record a lot, but leave a glimpse of it
                drawRect(Brush.radialGradient(listOf(shade.copy(alpha = 0.5f), shade.copy(alpha = 0.72f)),
                    center = Offset(size.width * 0.5f, size.height * 0.45f), radius = maxOf(size.width, size.height) * 0.75f))
            },
    ) {
        AnimatedContent(
            text,
            transitionSpec = {
                (fadeIn(tween(520)) + scaleIn(tween(620, easing = FastOutSlowInEasing), initialScale = 0.96f) +
                    slideInVertically(tween(620, easing = FastOutSlowInEasing)) { it / 10 }) togetherWith fadeOut(tween(260))
            },
            modifier = Modifier.fillMaxSize(),
            label = "poster",
        ) { t ->
            val rtl = remember(t) { isRtl(t) }
            // the quote stands at the side the text starts from
            val side = if (rtl == layoutRtl) Alignment.Start else Alignment.End
            Box(Modifier.fillMaxSize().padding(horizontal = if (big) 72.dp else 32.dp, vertical = 48.dp), contentAlignment = Alignment.Center) {
                Column(Modifier.fillMaxWidth().widthIn(max = 980.dp), horizontalAlignment = side, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        if (rtl) "”" else "“",
                        style = TextStyle(fontFamily = look.font.family(false), fontWeight = FontWeight.Bold, fontSize = (if (big) 150.sp else 110.sp),
                            lineHeight = (if (big) 110.sp else 80.sp), brush = Brush.linearGradient(listOf(look.sungA, look.sungB))),
                        modifier = Modifier.height(if (big) 86.dp else 64.dp),
                    )
                    val k = look.font.scale(rtl) * scale
                    BasicText(
                        t,
                        style = TextStyle(
                            fontFamily = look.font.family(rtl), fontWeight = look.font.weight(rtl),
                            textAlign = TextAlign.Start, textDirection = TextDirection.Content,
                            lineHeight = 1.12.em * (if (rtl) RtlLineHeight else 1f),
                            brush = Brush.linearGradient(listOf(look.base, look.base, look.sungA)),
                            shadow = Shadow(shade.copy(alpha = 0.35f), blurRadius = 20f),
                        ),
                        maxLines = 5,
                        autoSize = TextAutoSize.StepBased(minFontSize = 22.sp, maxFontSize = (if (big) 76.sp else 54.sp) * k, stepSize = 2.sp),
                        modifier = Modifier.fillMaxWidth().heightIn(max = if (big) 420.dp else 320.dp),
                    )
                    if (title.isNotBlank()) Row(
                        Modifier.padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(Modifier.width(34.dp).height(1.5.dp).background(look.sungA))
                        Text(
                            (if (artist.isNotBlank()) "$title  ·  $artist" else title).uppercase(),
                            color = look.base.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = TextStyle(fontSize = if (big) 15.sp else 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.18.em,
                                textDirection = TextDirection.Content),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Lyrics a bit too early or too late? Half-second steps, remembered for this song.
 * (+ = the lines come later.)
 */
@Composable
fun LyricsTimingPill(g: GlassColors, modifier: Modifier = Modifier, onInteract: () -> Unit = {}) {
    val lyr by app.vynl.lyrics.LyricsRepo.state.collectAsState()
    if (lyr !is LyricsState.Synced) return
    // a shift makes a new lyrics state, so this follows every step (and every new song)
    val off = remember(lyr) { app.vynl.lyrics.LyricsRepo.offset }
    val haptics = rememberHaptics()
    fun step(ms: Long) { onInteract(); haptics.tick(); app.vynl.lyrics.LyricsRepo.shift(ms) }
    Row(
        modifier.glass(g).blockParentGestures().padding(3.dp).testTag("lyricsTiming"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val label = MaterialTheme.typography.labelMedium
        Text("− früher", color = g.content, style = label, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(50)).tap { step(-500) }.padding(horizontal = 12.dp, vertical = 8.dp).testTag("timingEarlier"))
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 4.dp)) {
            Text("Lyrics-Timing", color = g.subtle, style = MaterialTheme.typography.labelSmall)
            Text(if (off == 0L) "passt" else String.format(java.util.Locale.GERMAN, "%+.1f s", off / 1000f),
                color = g.content, style = label)
        }
        Text("später +", color = g.content, style = label, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(50)).tap { step(500) }.padding(horizontal = 12.dp, vertical = 8.dp).testTag("timingLater"))
    }
}

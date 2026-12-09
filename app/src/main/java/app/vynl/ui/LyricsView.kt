package app.vynl.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.vynl.lyrics.LyricsState
import kotlin.math.abs

/**
 * Karaoke-style lyrics: the current line is big, glows and fills up from left to right while it is sung,
 * the neighbouring lines fade out with distance.
 */
@Composable
fun LyricsView(state: LyricsState, positionMs: Long, color: Color, centered: Boolean, modifier: Modifier = Modifier) {
    val align = if (centered) TextAlign.Center else TextAlign.Start
    val origin = if (centered) TransformOrigin(0.5f, 0.5f) else TransformOrigin(0f, 0.5f)
    val glow = Shadow(color.copy(alpha = 0.45f), blurRadius = 28f)
    when (state) {
        is LyricsState.Synced -> {
            val lines = state.lines
            val idx = lines.indexOfLast { it.timeMs <= positionMs + 250 }.coerceAtLeast(0)
            val list = rememberLazyListState()
            LaunchedEffect(idx) { list.animateScrollToItem(idx) }
            BoxWithConstraints(modifier) {
                val pad = (maxHeight / 2 - 30.dp).coerceAtLeast(0.dp)
                LazyColumn(
                    state = list,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = pad, bottom = pad),
                    userScrollEnabled = false,
                ) {
                    itemsIndexed(lines) { i, line ->
                        val dist = abs(i - idx)
                        val current = i == idx && positionMs + 250 >= line.timeMs
                        val scale by animateFloatAsState(if (current) 1f else 0.78f, tween(450), label = "s")
                        val alpha by animateFloatAsState(
                            when { current -> 1f; dist == 1 -> 0.5f; dist == 2 -> 0.3f; else -> 0.16f }, tween(450), label = "a",
                        )
                        val text = line.text.ifBlank { "♪ ♪ ♪" }
                        val brush = if (current) {
                            val end = lines.getOrNull(i + 1)?.timeMs ?: (line.timeMs + 4000)
                            val p = ((positionMs - line.timeMs).toFloat() / (end - line.timeMs).coerceAtLeast(1)).coerceIn(0f, 1f)
                            Brush.horizontalGradient(0f to color, p to color, (p + 0.04f).coerceAtMost(1f) to color.copy(alpha = 0.45f), 1f to color.copy(alpha = 0.45f))
                        } else null
                        Text(
                            text,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 7.dp)
                                .graphicsLayer { scaleX = scale; scaleY = scale; this.alpha = alpha; transformOrigin = origin },
                            style = TextStyle(
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (centered) 30.sp else 36.sp,
                                lineHeight = if (centered) 36.sp else 42.sp,
                                textAlign = align,
                                color = color,
                                shadow = if (current) glow else null,
                            ).let { if (brush != null) it.copy(brush = brush) else it },
                        )
                    }
                }
            }
        }
        is LyricsState.Plain -> {
            val list = rememberLazyListState()
            Box(modifier) {
                LazyColumn(state = list, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 40.dp)) {
                    itemsIndexed(state.lines) { _, l ->
                        Text(l, color = color.copy(alpha = 0.85f), fontFamily = FontFamily.Serif, fontSize = 20.sp, lineHeight = 28.sp,
                            textAlign = align, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
        else -> {
            val msg = when (state) {
                LyricsState.Loading -> "Lyrics werden geladen …"
                LyricsState.NotFound -> "Für diesen Song gibt es keine Lyrics."
                LyricsState.Instrumental -> "♪  Instrumental  ♪"
                LyricsState.Offline -> "Keine Internetverbindung – Lyrics brauchen Internet."
                else -> "Starte einen Song, um die Lyrics zu sehen."
            }
            Box(modifier, contentAlignment = Alignment.Center) {
                Text(msg, color = color.copy(alpha = 0.6f), fontFamily = FontFamily.Serif, fontSize = 20.sp, textAlign = TextAlign.Center)
            }
        }
    }
}

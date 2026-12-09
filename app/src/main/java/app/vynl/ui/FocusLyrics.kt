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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.vynl.lyrics.LyricLine
import kotlin.math.pow

/**
 * "Fokus" lyrics: one big line in the middle. Its words appear one after the other while they are sung -
 * they rise up, sharpen and light up in the cover colours (right to left for Arabic). The next line waits
 * small below; at the line change the old line floats away upwards.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusLyrics(
    lines: List<LyricLine>,
    positionMs: Long,
    look: LyricsLook,
    big: Boolean,
    position: () -> Long,
    modifier: Modifier = Modifier,
    scale: Float = 1f,
    clean: Boolean = true,
) {
    val idx = lines.indexOfLast { it.timeMs <= positionMs + 250 }
    val size = (if (big) 52.sp else 40.sp) * scale
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(22.dp)) {
            AnimatedContent(
                targetState = idx,
                transitionSpec = {
                    (slideInVertically(tween(650, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(tween(500)) + scaleIn(tween(650), 0.9f))
                        .togetherWith(slideOutVertically(tween(650, easing = FastOutSlowInEasing)) { -it / 2 } + fadeOut(tween(400)))
                },
                label = "focus",
            ) { i ->
                if (i < 0) {
                    Text("♪", style = TextStyle(color = look.base.copy(alpha = 0.5f), fontSize = size))
                } else {
                    val line = lines[i]
                    val end = lines.getOrNull(i + 1)?.timeMs ?: (line.timeMs + 4000)
                    WordLine(line.text.ifBlank { "♪ ♪ ♪" }, line.timeMs, end, look, size, position, clean)
                }
            }
            val next = lines.getOrNull(idx + 1)?.text?.takeIf { it.isNotBlank() }
            AnimatedContent(targetState = next, transitionSpec = { fadeIn(tween(600)).togetherWith(fadeOut(tween(300))) }, label = "next") { t ->
                if (t != null) {
                    val rtl = isRtl(t)
                    Text(
                        t,
                        style = TextStyle(
                            fontFamily = look.font.family(rtl), fontWeight = look.font.weight(rtl),
                            fontSize = size * 0.5f * look.font.scale(rtl), color = look.base.copy(alpha = 0.4f), textAlign = TextAlign.Center,
                        ),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordLine(text: String, start: Long, end: Long, look: LyricsLook, size: TextUnit, position: () -> Long, clean: Boolean) {
    val rtl = remember(text) { isRtl(text) }
    val words = remember(text) { text.split(Regex("\\s+")).filter { it.isNotEmpty() } }
    // each word gets a share of the line time by its length (+1 for the pause between words)
    val weights = remember(words) { words.map { it.length + 1f } }
    val total = weights.sum()
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { while (true) withFrameMillis { frame = it } }
    val rise = with(LocalDensity.current) { 14.dp.toPx() }
    CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        FlowRow(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(size.value.dp * 0.28f, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            var acc = 0f
            words.forEachIndexed { wi, word ->
                val from = acc / total
                acc += weights[wi]
                val to = acc / total
                val tint = if (clean) look.sungA else lerp(look.sungA, look.sungB, if (words.size > 1) wi / (words.size - 1f) else 0f)
                val ts = TextStyle(fontFamily = look.font.family(rtl), fontWeight = look.font.weight(rtl), fontSize = size * look.font.scale(rtl))
                val amount = {
                    val p = ((position() - start).toFloat() / ((end - start) * 0.92f).coerceAtLeast(1f)).coerceIn(0f, 1f)
                    // a word starts appearing a little before its turn
                    val w = ((p - from + 0.05f) / ((to - from) + 0.05f)).coerceIn(0f, 1f)
                    1f - (1f - w).pow(3)
                }
                Box(
                    Modifier.graphicsLayer {
                        frame // re-run every frame (layer only, no recomposition)
                        val e = amount()
                        translationY = (1f - e) * rise
                        val sc = 0.92f + 0.08f * e
                        scaleX = sc; scaleY = sc
                        if (!clean) alpha = 0.22f + 0.78f * e
                    },
                ) {
                    if (clean) {
                        // not sung yet: plain dim text; sung: the same letters fade into colour, nothing spills onto other words
                        Text(word, style = ts.copy(color = look.base.copy(alpha = 0.38f)))
                        Text(word, style = ts.copy(color = tint, shadow = Shadow(tint.copy(alpha = 0.3f), blurRadius = 12f)),
                            modifier = Modifier.graphicsLayer { frame; alpha = amount() })
                    } else {
                        Text(word, style = ts.copy(color = tint, shadow = Shadow(tint.copy(alpha = 0.55f), blurRadius = 26f)))
                    }
                }
            }
        }
    }
}

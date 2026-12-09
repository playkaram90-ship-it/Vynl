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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.background
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.em
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.key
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
    mode: app.vynl.data.LyricsMode = app.vynl.data.LyricsMode.FOCUS,
) {
    val idx = lines.indexOfLast { it.timeMs <= positionMs + 250 }
    val size = (if (big) 52.sp else 40.sp) * scale
    if (mode == app.vynl.data.LyricsMode.COLLAGE) {
        CollageLyrics(lines, idx, look, size, position, modifier)
        return
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(22.dp)) {
            AnimatedContent(
                targetState = idx,
                // every style changes lines its own way
                transitionSpec = {
                    when (mode) {
                        app.vynl.data.LyricsMode.STORY -> // like tapping to the next story
                            (androidx.compose.animation.slideInHorizontally(tween(420, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(250)))
                                .togetherWith(androidx.compose.animation.slideOutHorizontally(tween(420, easing = FastOutSlowInEasing)) { -it / 2 } + fadeOut(tween(300)))
                        app.vynl.data.LyricsMode.TYPE, app.vynl.data.LyricsMode.DECODE -> // a hard cut, like a new page
                            fadeIn(tween(90)).togetherWith(fadeOut(tween(90)))
                        app.vynl.data.LyricsMode.KINO -> // you fly through the old line into the new one
                            (scaleIn(tween(700, easing = FastOutSlowInEasing), 0.55f) + fadeIn(tween(500)))
                                .togetherWith(androidx.compose.animation.scaleOut(tween(600), 2.2f) + fadeOut(tween(450)))
                        app.vynl.data.LyricsMode.FALL -> // the old line falls down out of the picture
                            fadeIn(tween(200)).togetherWith(slideOutVertically(tween(700, easing = androidx.compose.animation.core.FastOutLinearInEasing)) { it * 2 } + fadeOut(tween(650)))
                        else ->
                            (slideInVertically(tween(650, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(tween(500)) + scaleIn(tween(650), 0.9f))
                                .togetherWith(slideOutVertically(tween(650, easing = FastOutSlowInEasing)) { -it / 2 } + fadeOut(tween(400)))
                    }
                },
                label = "focus",
            ) { i ->
                if (i < 0) {
                    Text("♪", style = TextStyle(color = look.base.copy(alpha = 0.5f), fontSize = size))
                } else {
                    val line = lines[i]
                    val end = lines.getOrNull(i + 1)?.timeMs ?: (line.timeMs + 4000)
                    val text = line.text.ifBlank { "♪ ♪ ♪" }
                    when {
                        mode == app.vynl.data.LyricsMode.POP -> PopLine(text, line.timeMs, end, look, size, position)
                        mode == app.vynl.data.LyricsMode.STORY -> StoryLine(text, line.timeMs, end, look, size, position, i)
                        mode == app.vynl.data.LyricsMode.TYPE -> TypeLine(text, line.timeMs, end, look, size, position)
                        mode == app.vynl.data.LyricsMode.KARAOKE -> KaraokeLine(text, line.timeMs, end, look, size, position)
                        mode == app.vynl.data.LyricsMode.KINO -> KinoLine(text, line.timeMs, end, look, size, position)
                        mode == app.vynl.data.LyricsMode.FALL -> FallLine(text, line.timeMs, end, look, size, position, i)
                        mode == app.vynl.data.LyricsMode.DECODE -> DecodeLine(text, line.timeMs, end, look, size, position)
                        // letter by letter would tear Arabic letters apart: those keep the word animation
                        mode == app.vynl.data.LyricsMode.WAVE && !isRtl(text) -> WaveLine(text, line.timeMs, end, look, size, position)
                        else -> WordLine(text, line.timeMs, end, look, size, position, clean)
                    }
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

/** Share of the line time each word gets (by its length, +1 for the pause) as from..to fractions. */
private fun wordSpans(words: List<String>): List<Pair<Float, Float>> {
    val weights = words.map { it.length + 1f }
    val total = weights.sum().coerceAtLeast(1f)
    var acc = 0f
    return weights.map { w -> val f = acc / total; acc += w; f to acc / total }
}

private fun lineProgress(position: Long, start: Long, end: Long) =
    ((position - start).toFloat() / ((end - start) * 0.92f).coerceAtLeast(1f)).coerceIn(0f, 1f)

/** Ease with a little overshoot: grows a bit too big, then settles. */
private fun backOut(t: Float): Float { val x = t - 1f; return 1f + 2.4f * x * x * x + 1.4f * x * x }

/**
 * "Wort-Pop": nothing is there before it is sung. Each word pops up out of nothing at its moment -
 * springs a little too big, turns straight from a small tilt and settles in the cover colours.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PopLine(text: String, start: Long, end: Long, look: LyricsLook, size: TextUnit, position: () -> Long) {
    val rtl = remember(text) { isRtl(text) }
    val words = remember(text) { text.split(Regex("\\s+")).filter { it.isNotEmpty() } }
    val spans = remember(words) { wordSpans(words) }
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { while (true) withFrameMillis { frame = it } }
    val drop = with(LocalDensity.current) { 18.dp.toPx() }
    CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        FlowRow(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(size.value.dp * 0.28f, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            words.forEachIndexed { wi, word ->
                val (from, to) = spans[wi]
                val tint = lerp(look.sungA, look.sungB, if (words.size > 1) wi / (words.size - 1f) else 0f)
                val ts = TextStyle(fontFamily = look.font.family(rtl), fontWeight = look.font.weight(rtl), fontSize = size * look.font.scale(rtl),
                    color = tint, shadow = Shadow(tint.copy(alpha = 0.45f), blurRadius = 22f))
                val tilt = if (wi % 2 == 0) -14f else 11f
                Text(word, style = ts, modifier = Modifier.graphicsLayer {
                    frame
                    val p = lineProgress(position(), start, end)
                    // the pop takes a short moment right when the word starts
                    val e = ((p - from + 0.02f) / ((to - from) * 0.6f + 0.02f)).coerceIn(0f, 1f)
                    val sc = if (e <= 0f) 0f else backOut(e)
                    scaleX = sc; scaleY = sc
                    alpha = (e * 2.5f).coerceIn(0f, 1f)
                    rotationZ = (1f - e) * tilt
                    translationY = (1f - e) * drop
                })
            }
        }
    }
}

/**
 * "Farbwelle": the line waits dim; a wave of colour runs through it letter by letter while it is sung,
 * every letter hops up once as the wave reaches it, and the colours drift along the cover's tones.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WaveLine(text: String, start: Long, end: Long, look: LyricsLook, size: TextUnit, position: () -> Long) {
    val words = remember(text) { text.split(Regex("\\s+")).filter { it.isNotEmpty() } }
    val spans = remember(words) { wordSpans(words) }
    val letters = remember(words) { words.sumOf { it.length }.coerceAtLeast(1) }
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { while (true) withFrameMillis { frame = it } }
    val hop = with(LocalDensity.current) { 12.dp.toPx() }
    val a = look.sungA; val b = look.sungB
    val c = remember(a) { androidx.compose.ui.graphics.Color(shiftHue(a.toArgb(), 40f)) }
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(size.value.dp * 0.28f, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        var li = 0
        words.forEachIndexed { wi, word ->
            val (from, to) = spans[wi]
            androidx.compose.foundation.layout.Row {
                word.forEachIndexed { ci, ch ->
                    val k = li++
                    val cf = from + (to - from) * ci / word.length
                    val ct = from + (to - from) * (ci + 1) / word.length
                    // three colours flowing along the line
                    val u = k.toFloat() / letters
                    val tint = if (u < 0.5f) lerp(a, b, u * 2f) else lerp(b, c, (u - 0.5f) * 2f)
                    val ts = TextStyle(fontFamily = look.font.family(false), fontWeight = look.font.weight(false), fontSize = size * look.font.scale(false))
                    Box {
                        Text(ch.toString(), style = ts.copy(color = look.base.copy(alpha = 0.3f)))
                        Text(ch.toString(), style = ts.copy(color = tint, shadow = Shadow(tint.copy(alpha = 0.5f), blurRadius = 18f)),
                            modifier = Modifier.graphicsLayer {
                                frame
                                val p = lineProgress(position(), start, end)
                                val e = ((p - cf) / (ct - cf).coerceAtLeast(0.004f)).coerceIn(0f, 1f)
                                alpha = e
                                // hop once while the wave passes
                                val hopE = ((p - cf) / ((ct - cf) * 3f).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
                                translationY = -kotlin.math.sin(hopE * Math.PI).toFloat() * hop
                                val sc = 1f + 0.12f * kotlin.math.sin(hopE * Math.PI).toFloat()
                                scaleX = sc; scaleY = sc
                            })
                    }
                }
            }
        }
    }
}


/** Readable text colour on top of [bg]. */
private fun onColor(bg: androidx.compose.ui.graphics.Color) =
    if (bg.luminance() > 0.55f) androidx.compose.ui.graphics.Color(0xFF141414) else androidx.compose.ui.graphics.Color.White

/**
 * "Story": like the lyrics sticker in an Instagram story. Every word sits in its own little colour box;
 * the box jumps up at the word's moment with a small spring. The whole line hangs a bit crooked, every
 * other line the other way, and the boxes take turns between the cover's two colours.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StoryLine(text: String, start: Long, end: Long, look: LyricsLook, size: TextUnit, position: () -> Long, lineIndex: Int) {
    val rtl = remember(text) { isRtl(text) }
    val words = remember(text) { text.split(Regex("\\s+")).filter { it.isNotEmpty() } }
    val spans = remember(words) { wordSpans(words) }
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { while (true) withFrameMillis { frame = it } }
    val rise = with(LocalDensity.current) { 26.dp.toPx() }
    val tilt = if (lineIndex % 2 == 0) -2.5f else 2f
    val fs = size * 0.82f
    CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        FlowRow(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).graphicsLayer { rotationZ = tilt },
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            words.forEachIndexed { wi, word ->
                val (from, to) = spans[wi]
                val box = if (wi % 3 == 1) look.sungB else look.sungA
                val ts = TextStyle(fontFamily = look.font.family(rtl), fontWeight = look.font.weight(rtl), fontSize = fs * look.font.scale(rtl), color = onColor(box))
                val wobble = ((wi * 37 + lineIndex * 11) % 7 - 3) * 0.9f
                Text(word, style = ts, modifier = Modifier
                    .graphicsLayer {
                        frame
                        val p = lineProgress(position(), start, end)
                        val e = ((p - from + 0.03f) / ((to - from) * 0.5f + 0.03f)).coerceIn(0f, 1f)
                        val sc = if (e <= 0f) 0.001f else 0.55f + 0.45f * backOut(e)
                        scaleX = sc; scaleY = sc
                        alpha = (e * 3f).coerceIn(0f, 1f)
                        translationY = (1f - e) * rise
                        rotationZ = wobble * (1f - e * 0.6f)
                        shadowElevation = 6.dp.toPx() * e
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp)
                        clip = true
                    }
                    .background(box, androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 2.dp))
            }
        }
    }
}

/**
 * "Tippen": the line is typed live, letter by letter, with a blinking cursor - like the typewriter text in
 * stories. The whole line is laid out from the start (just invisible), so nothing jumps while it grows.
 * Arabic stays joined: it is always the beginning of the real text that shows.
 */
@Composable
private fun TypeLine(text: String, start: Long, end: Long, look: LyricsLook, size: TextUnit, position: () -> Long) {
    val rtl = remember(text) { isRtl(text) }
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { while (true) withFrameMillis { frame = it } }
    frame
    val p = ((position() - start).toFloat() / ((end - start) * 0.75f).coerceAtLeast(1f)).coerceIn(0f, 1f)
    val n = (p * text.length).toInt().coerceIn(0, text.length)
    val shown = androidx.compose.ui.text.buildAnnotatedString {
        withStyle(androidx.compose.ui.text.SpanStyle(color = look.sungA, shadow = Shadow(look.sungA.copy(alpha = 0.35f), blurRadius = 16f))) { append(text.substring(0, n)) }
        withStyle(androidx.compose.ui.text.SpanStyle(color = androidx.compose.ui.graphics.Color.Transparent)) { append(text.substring(n)) }
    }
    var layout by remember(text) { androidx.compose.runtime.mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null) }
    val blinkOn = (frame / 480) % 2 == 0L || n < text.length
    val cursor = look.sungB
    Text(
        shown,
        style = TextStyle(fontFamily = look.font.family(rtl), fontWeight = look.font.weight(rtl), fontSize = size * 0.9f * look.font.scale(rtl),
            textAlign = TextAlign.Center,
            textDirection = if (rtl) androidx.compose.ui.text.style.TextDirection.Rtl else androidx.compose.ui.text.style.TextDirection.Ltr),
        onTextLayout = { layout = it },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).drawBehind {
            val l = layout ?: return@drawBehind
            if (!blinkOn) return@drawBehind
            val r = l.getCursorRect(n.coerceAtMost(l.layoutInput.text.length))
            val w = 3.dp.toPx()
            drawRect(cursor, androidx.compose.ui.geometry.Offset(r.left - w / 2, r.top + r.height * 0.12f),
                androidx.compose.ui.geometry.Size(w, r.height * 0.76f))
        },
    )
}

/**
 * "Karaoke": the whole line is there right away, dim. The colour sweeps through each word exactly while
 * it is sung (right to left for Arabic) and the word being sung lifts a tiny bit.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KaraokeLine(text: String, start: Long, end: Long, look: LyricsLook, size: TextUnit, position: () -> Long) {
    val rtl = remember(text) { isRtl(text) }
    val words = remember(text) { text.split(Regex("\\s+")).filter { it.isNotEmpty() } }
    val spans = remember(words) { wordSpans(words) }
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { while (true) withFrameMillis { frame = it } }
    val lift = with(LocalDensity.current) { 5.dp.toPx() }
    CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        FlowRow(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(size.value.dp * 0.26f, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            words.forEachIndexed { wi, word ->
                val (from, to) = spans[wi]
                val tint = lerp(look.sungA, look.sungB, if (words.size > 1) wi / (words.size - 1f) else 0f)
                val ts = TextStyle(fontFamily = look.font.family(rtl), fontWeight = look.font.weight(rtl), fontSize = size * look.font.scale(rtl))
                val amount = { ((lineProgress(position(), start, end) - from) / (to - from).coerceAtLeast(0.01f)).coerceIn(0f, 1f) }
                Box(Modifier.graphicsLayer {
                    frame
                    val e = amount()
                    val active = if (e > 0f && e < 1f) 1f else 0f
                    translationY = -lift * active
                    val sc = 1f + 0.05f * active
                    scaleX = sc; scaleY = sc
                }) {
                    Text(word, style = ts.copy(color = look.base.copy(alpha = 0.35f)))
                    Text(word, style = ts.copy(color = tint, shadow = Shadow(tint.copy(alpha = 0.5f), blurRadius = 18f)),
                        modifier = Modifier.drawWithContent {
                            frame
                            val e = amount()
                            if (e <= 0f) return@drawWithContent
                            val w = this.size.width * e
                            if (rtl) clipRect(left = this.size.width - w) { this@drawWithContent.drawContent() }
                            else clipRect(right = w) { this@drawWithContent.drawContent() }
                        })
                }
            }
        }
    }
}


/** Word timing helper: 0 before the word, 1 once it has fully arrived (taking [share] of its time slot). */
private fun wordIn(p: Float, from: Float, to: Float, share: Float = 0.6f, lead: Float = 0.02f) =
    ((p - from + lead) / ((to - from) * share + lead)).coerceIn(0f, 1f)

/** Bounce like a ball landing (the classic "bounce out"). */
private fun bounceOut(t: Float): Float {
    val n = 7.5625f; val d = 2.75f
    return when {
        t < 1f / d -> n * t * t
        t < 2f / d -> { val x = t - 1.5f / d; n * x * x + 0.75f }
        t < 2.5f / d -> { val x = t - 2.25f / d; n * x * x + 0.9375f }
        else -> { val x = t - 2.625f / d; n * x * x + 0.984375f }
    }
}

/**
 * "Kino": every word comes flying out of the depth - huge, blurred and see-through - and lands sharp in
 * its place, like the title of a film. Words that are already there glow softly.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KinoLine(text: String, start: Long, end: Long, look: LyricsLook, size: TextUnit, position: () -> Long) {
    val rtl = remember(text) { isRtl(text) }
    val words = remember(text) { text.split(Regex("\\s+")).filter { it.isNotEmpty() } }
    val spans = remember(words) { wordSpans(words) }
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { while (true) withFrameMillis { frame = it } }
    CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        FlowRow(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(size.value.dp * 0.3f, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            words.forEachIndexed { wi, word ->
                val (from, to) = spans[wi]
                val tint = lerp(look.sungA, look.sungB, if (words.size > 1) wi / (words.size - 1f) else 0f)
                val ts = TextStyle(fontFamily = look.font.family(rtl), fontWeight = look.font.weight(rtl), fontSize = size * look.font.scale(rtl),
                    color = tint, shadow = Shadow(tint.copy(alpha = 0.5f), blurRadius = 24f), letterSpacing = 0.04.em)
                Text(word, style = ts, modifier = Modifier.graphicsLayer {
                    frame
                    val e = wordIn(lineProgress(position(), start, end), from, to, 0.7f)
                    val k = (1f - e) * (1f - e)
                    val sc = 1f + 2.2f * k
                    scaleX = sc; scaleY = sc
                    alpha = e
                    translationY = -k * 30.dp.toPx()
                    if (android.os.Build.VERSION.SDK_INT >= 31 && k > 0.01f) {
                        renderEffect = androidx.compose.ui.graphics.BlurEffect(28f * k, 28f * k)
                    } else renderEffect = null
                })
            }
        }
    }
}

/**
 * "Fallen": the words drop in from above, one after the other, and bounce on the line like little balls,
 * each a bit crooked; when the line is over it falls down out of the picture.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FallLine(text: String, start: Long, end: Long, look: LyricsLook, size: TextUnit, position: () -> Long, lineIndex: Int) {
    val rtl = remember(text) { isRtl(text) }
    val words = remember(text) { text.split(Regex("\\s+")).filter { it.isNotEmpty() } }
    val spans = remember(words) { wordSpans(words) }
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { while (true) withFrameMillis { frame = it } }
    val drop = with(LocalDensity.current) { 220.dp.toPx() }
    CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        FlowRow(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(size.value.dp * 0.28f, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            words.forEachIndexed { wi, word ->
                val (from, to) = spans[wi]
                val tint = lerp(look.sungA, look.sungB, if (words.size > 1) wi / (words.size - 1f) else 0f)
                val ts = TextStyle(fontFamily = look.font.family(rtl), fontWeight = look.font.weight(rtl), fontSize = size * look.font.scale(rtl),
                    color = tint, shadow = Shadow(Color.Black.copy(alpha = 0.35f), offset = androidx.compose.ui.geometry.Offset(0f, 6f), blurRadius = 10f))
                val tilt = (((wi + lineIndex) * 53) % 9 - 4).toFloat()
                Text(word, style = ts, modifier = Modifier.graphicsLayer {
                    frame
                    val e = wordIn(lineProgress(position(), start, end), from, to, 0.9f, 0.04f)
                    translationY = -(1f - bounceOut(e)) * drop
                    alpha = if (e <= 0f) 0f else 1f
                    rotationZ = tilt * (0.4f + 0.6f * (1f - e))
                    // squash a little at every landing
                    val land = bounceOut(e)
                    scaleY = 1f - 0.08f * (1f - kotlin.math.abs(land * 2f - 1f)).coerceIn(0f, 1f) * (1f - e)
                })
            }
        }
    }
}

private const val GLYPHS = "ABCDEFGHJKLMNPQRSTUVWXYZ0123456789#%&*+=?!<>/\\@$"

/**
 * "Decode": before they are sung, the letters flicker as random signs with a red/blue split, like a code
 * being cracked; at their moment they snap into the right letter and light up. Arabic keeps whole words
 * (letters must stay joined) - those flicker and shift until they lock in.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DecodeLine(text: String, start: Long, end: Long, look: LyricsLook, size: TextUnit, position: () -> Long) {
    val rtl = remember(text) { isRtl(text) }
    val words = remember(text) { text.split(Regex("\\s+")).filter { it.isNotEmpty() } }
    val spans = remember(words) { wordSpans(words) }
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { while (true) withFrameMillis { frame = it } }
    val p = lineProgress(position(), start, end)
    val tick = (frame / 70).toInt()
    val ts = TextStyle(fontFamily = look.font.family(rtl), fontWeight = look.font.weight(rtl), fontSize = size * look.font.scale(rtl))
    val red = Color(0xFFFF3B6B); val cyan = Color(0xFF3BE7FF)
    CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        FlowRow(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(size.value.dp * 0.28f, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            words.forEachIndexed { wi, word ->
                val (from, to) = spans[wi]
                val tint = lerp(look.sungA, look.sungB, if (words.size > 1) wi / (words.size - 1f) else 0f)
                if (rtl) {
                    val done = p >= from + (to - from) * 0.3f
                    val jx = if (done) 0f else (((tick + wi * 3) % 5) - 2) * 2f
                    Box(Modifier.graphicsLayer { translationX = jx }) {
                        if (!done) {
                            Text(word, style = ts.copy(color = red.copy(alpha = 0.45f)), modifier = Modifier.graphicsLayer { translationX = 4f })
                            Text(word, style = ts.copy(color = cyan.copy(alpha = 0.45f)), modifier = Modifier.graphicsLayer { translationX = -4f })
                        }
                        Text(word, style = ts.copy(color = if (done) tint else look.base.copy(alpha = if ((tick + wi) % 3 == 0) 0.15f else 0.3f),
                            shadow = if (done) Shadow(tint.copy(alpha = 0.5f), blurRadius = 18f) else null))
                    }
                } else {
                    androidx.compose.foundation.layout.Row {
                        word.forEachIndexed { ci, ch ->
                            val at = from + (to - from) * ci / word.length
                            val done = p >= at
                            val near = !done && p >= from - 0.25f
                            val shown = if (done || !ch.isLetterOrDigit()) ch else GLYPHS[(tick * 7 + ci * 13 + wi * 31) % GLYPHS.length]
                            Box {
                                if (near) {
                                    Text(shown.toString(), style = ts.copy(color = red.copy(alpha = 0.5f)), modifier = Modifier.graphicsLayer { translationX = 3f })
                                    Text(shown.toString(), style = ts.copy(color = cyan.copy(alpha = 0.5f)), modifier = Modifier.graphicsLayer { translationX = -3f })
                                }
                                Text(shown.toString(), style = ts.copy(
                                    color = when { done -> tint; near -> look.base.copy(alpha = 0.75f); else -> look.base.copy(alpha = 0.2f) },
                                    shadow = if (done) Shadow(tint.copy(alpha = 0.5f), blurRadius = 16f) else null,
                                ))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * "Collage": every new line slams onto the screen like a sticker - somewhere else each time, a bit crooked,
 * sometimes big, sometimes small, in a box or bare. The last few lines stay behind, pale and smaller,
 * so the screen fills up like a mood board while the song goes on.
 */
@Composable
private fun CollageLyrics(lines: List<LyricLine>, idx: Int, look: LyricsLook, size: TextUnit, position: () -> Long, modifier: Modifier) {
    // a fixed tour around the screen: the last four lines always sit in four different, far-apart spots
    val spots = listOf(0.04f to 0.06f, 0.46f to 0.42f, 0.08f to 0.58f, 0.44f to 0.04f, 0.24f to 0.30f, 0.48f to 0.62f, 0.02f to 0.34f, 0.30f to 0.00f)
    androidx.compose.foundation.layout.BoxWithConstraints(modifier) {
        val w = maxWidth; val h = maxHeight
        val shown = (maxOf(0, idx - 3)..idx).filter { it >= 0 && lines[it].text.isNotBlank() }
        shown.forEach { li ->
            key(li) {
                val age = idx - li
                val line = lines[li]
                val seed = li * 2654435761L
                val spot = spots[(li * 3) % spots.size]
                val tilt = (((seed ushr 3) % 15) - 7).toFloat()
                val big = (seed ushr 11) % 3 == 0L
                val boxed = (seed ushr 13) % 2 == 0L
                val rtl = isRtl(line.text)
                val bg = if ((seed ushr 5) % 2 == 0L) look.sungA else look.sungB
                val slam = remember { androidx.compose.animation.core.Animatable(if (age == 0) 0f else 1f) }
                LaunchedEffect(Unit) { slam.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 420f)) }
                val fade by androidx.compose.animation.core.animateFloatAsState(when (age) { 0 -> 1f; 1 -> 0.42f; 2 -> 0.26f; else -> 0.14f }, tween(700), label = "age")
                val fs = size * (if (big) 0.95f else 0.66f) * look.font.scale(rtl)
                Text(
                    line.text,
                    style = TextStyle(fontFamily = look.font.family(rtl), fontWeight = look.font.weight(rtl), fontSize = fs,
                        color = if (boxed) onColor(bg) else bg, textAlign = TextAlign.Center,
                        shadow = if (boxed) null else Shadow(bg.copy(alpha = 0.5f), blurRadius = 20f)),
                    modifier = Modifier
                        .offset(x = w * spot.first, y = h * spot.second)
                        .widthIn(max = w * 0.5f)
                        .graphicsLayer {
                            val e = slam.value
                            val sc = (2.1f - 1.1f * e) * (if (age == 0) 1f else 0.9f)
                            scaleX = sc; scaleY = sc
                            alpha = (e * 2f).coerceIn(0f, 1f) * fade
                            rotationZ = tilt * (2f - e)
                            shadowElevation = if (boxed && age == 0) 10.dp.toPx() * e else 0f
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp); clip = boxed
                        }
                        .then(if (boxed) Modifier.background(bg, androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 4.dp) else Modifier),
                )
            }
        }
        if (shown.isEmpty()) Text("♪", style = TextStyle(color = look.base.copy(alpha = 0.5f), fontSize = size), modifier = Modifier.align(Alignment.Center))
    }
}

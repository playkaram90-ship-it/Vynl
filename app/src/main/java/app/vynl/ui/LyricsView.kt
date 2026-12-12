package app.vynl.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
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
    /** Exact playback position for every frame, so the karaoke fill moves smoothly. */
    livePosition: (() -> Long)? = null,
    mode: app.vynl.data.LyricsMode = app.vynl.data.LyricsMode.LIST,
    /** Fullscreen lyrics: bigger text. */
    big: Boolean = false,
    /** User size factor for the text. */
    scale: Float = 1f,
    fill: app.vynl.data.LyricsFill = app.vynl.data.LyricsFill.CLEAN,
    /** Long press on a line: share lyrics as a picture, starting with that line. */
    onShareLine: ((Int) -> Unit)? = null,
    /** Depth of field: lines away from the sung one go soft (Android 12+), all sharp again while scrolling. */
    depth: Boolean = false,
) {
    val color = look.base
    val clean = fill == app.vynl.data.LyricsFill.CLEAN
    val glow = if (clean) Shadow(look.sungA.copy(alpha = 0.28f), blurRadius = 14f) else Shadow(look.glow, blurRadius = 30f)
    when (state) {
        is LyricsState.Synced -> if (mode != app.vynl.data.LyricsMode.LIST) {
            FocusLyrics(state.lines, positionMs, look, big, livePosition ?: { positionMs }, modifier, scale, clean, mode)
        } else {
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
            val haptics = rememberHaptics()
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
            // 1 = focused on the sung line (others blurred), 0 = reading freely (everything sharp and brighter)
            val focus by animateFloatAsState(if (following && depth) 1f else 0f, tween(if (following) 900 else 250), label = "focus")
            LaunchedEffect(idx, following, resume) {
                if (!following) return@LaunchedEffect
                // glide the current line into the middle (instead of jumping item by item)
                val info = list.layoutInfo
                val item = info.visibleItemsInfo.firstOrNull { it.index == idx }
                if (item == null) {
                    list.animateScrollToItem(idx)
                } else {
                    val mid = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                    val delta = item.offset + item.size / 2f - mid
                    if (abs(delta) > 1f) list.animateScrollBy(delta, tween(700, easing = FastOutSlowInEasing))
                }
            }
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
                        val scale by animateFloatAsState(if (current) 1f else 0.8f, tween(650, easing = FastOutSlowInEasing), label = "s")
                        val alpha by animateFloatAsState(
                            when { current -> 1f; dist == 1 -> 0.5f; dist == 2 -> 0.3f; else -> 0.16f }, tween(650, easing = FastOutSlowInEasing), label = "a",
                        )
                        // blur in dp: the further from the sung line, the softer
                        val blur by animateFloatAsState(
                            if (!depth || current || !BlurOk) 0f else when (dist) { 1 -> 2f; 2 -> 3f; else -> 4f }, tween(650, easing = FastOutSlowInEasing), label = "b",
                        )
                        val text = line.text.ifBlank { "♪ ♪ ♪" }
                        val rtl = remember(text) { isRtl(text) }
                        val origin = when {
                            center -> TransformOrigin(0.5f, 0.5f)
                            rtl -> TransformOrigin(1f, 0.5f)
                            else -> TransformOrigin(0f, 0.5f)
                        }
                        val end = lines.getOrNull(i + 1)?.timeMs ?: (line.timeMs + 4000)
                        val k = look.font.scale(rtl) * scale
                        val style = TextStyle(
                            fontFamily = look.font.family(rtl),
                            fontWeight = look.font.weight(rtl),
                            fontSize = (if (big) 44.sp else if (centered) 30.sp else 36.sp) * k,
                            // Arabic letters reach far up and down: a bit more room between wrapped lines
                            lineHeight = (if (big) 54.sp else if (centered) 38.sp else 46.sp) * k * (if (rtl) RtlLineHeight else 1f),
                            textAlign = if (center) TextAlign.Center else TextAlign.Start,
                            textDirection = TextDirection.Content,
                            color = color,
                        )
                        Box(
                            Modifier.fillMaxWidth()
                                .combinedClickable(
                                    enabled = onSeek != null || onShareLine != null,
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onLongClick = onShareLine?.let { share -> { haptics.grab(); share(i) } },
                                ) { userAt = 0L; onSeek?.invoke(line.timeMs) }
                                .padding(vertical = 1.dp)
                                .graphicsLayer {
                                    scaleX = scale; scaleY = scale; transformOrigin = origin
                                    // while reading freely the far lines come up a bit, so the whole text is readable
                                    val free = if (depth) 1f - focus else 0f
                                    this.alpha = alpha + (0.7f - alpha).coerceAtLeast(0f) * free
                                    val r = (blur * focus).dp.toPx()
                                    renderEffect = if (r > 0.3f) BlurEffect(r, r, TileMode.Decal) else null
                                },
                        ) {
                            if (current) KaraokeText(text, style, look, glow, line.timeMs, end, livePosition ?: { positionMs }, rtl, clean)
                            else Text(text, Modifier.fillMaxWidth().padding(LinePad), style = style)
                        }
                    }
                }
            }
        }
        is LyricsState.Plain -> {
            Box(modifier) {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 40.dp)) {
                    itemsIndexed(state.lines) { i, l ->
                        Text(l, color = color.copy(alpha = 0.85f), fontFamily = FontFamily.Serif, fontSize = 20.sp, lineHeight = 28.sp,
                            style = TextStyle(textDirection = TextDirection.Content),
                            textAlign = if (centered || look.align == app.vynl.data.LyricsAlign.CENTER || isRtl(l)) TextAlign.Center else TextAlign.Start,
                            modifier = Modifier.fillMaxWidth().then(
                                if (onShareLine != null) Modifier.combinedClickable(onLongClick = { onShareLine(i) }, onClick = {}) else Modifier,
                            ))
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

private val LinePad = PaddingValues(horizontal = 12.dp, vertical = 6.dp)

/** Blur needs RenderEffect (Android 12+); older phones just keep the soft fading. */
private val BlurOk = android.os.Build.VERSION.SDK_INT >= 31

/** Extra line height for Arabic / Persian lines (tall letters and dots above and below). */
internal const val RtlLineHeight = 1.14f

/**
 * The sung part of the line is drawn in full colour on top of a dimmed copy. It is revealed every frame
 * through a soft-edged mask, so the fill glides through the words (also through connected Arabic letters)
 * instead of stepping. The fill runs through wrapped lines one after the other, in reading direction.
 */
@Composable
internal fun KaraokeText(
    text: String, style: TextStyle, look: LyricsLook, glow: Shadow,
    start: Long, end: Long, position: () -> Long, rtl: Boolean, clean: Boolean = true,
) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { while (true) withFrameMillis { frame = it } }
    val brush = layout?.let { l ->
        val left = (0 until l.lineCount).minOf { l.getLineLeft(it) }
        val right = (0 until l.lineCount).maxOf { l.getLineRight(it) }
        val cs = if (rtl) listOf(look.sungB, look.sungA) else listOf(look.sungA, look.sungB)
        // clean: one colour, exactly on the letters; soft: gradient across the line
        if (clean) SolidColor(look.sungA) else Brush.horizontalGradient(cs, startX = left, endX = right.coerceAtLeast(left + 1f))
    } ?: SolidColor(look.sungA)
    Box(Modifier.fillMaxWidth()) {
        Text(text, Modifier.fillMaxWidth().padding(LinePad), style = style.copy(color = look.base.copy(alpha = if (clean) 0.5f else 0.42f)), onTextLayout = { layout = it })
        Text(
            text,
            Modifier.fillMaxWidth()
                .drawWithContent {
                    frame // redraw every frame (draw phase only, no recomposition)
                    val l = layout ?: return@drawWithContent
                    // the fill is done a bit before the next line starts (singers pause at line ends)
                    val dur = ((end - start) * 0.92f).coerceAtLeast(1f)
                    val progress = ((position() - start).toFloat() / dur).coerceIn(0f, 1f)
                    val canvas = drawContext.canvas
                    canvas.saveLayer(androidx.compose.ui.geometry.Rect(-60f, -60f, size.width + 60f, size.height + 60f), androidx.compose.ui.graphics.Paint())
                    drawContent()
                    val ox = 12.dp.toPx()
                    val oy = 6.dp.toPx()
                    val feather = (if (clean) 7.dp else 34.dp).toPx()
                    val widths = (0 until l.lineCount).map { l.getLineRight(it) - l.getLineLeft(it) }
                    var remaining = widths.sum() * progress
                    for (i in 0 until l.lineCount) {
                        val w = widths[i].coerceAtLeast(1f)
                        val t = (remaining / w).coerceIn(0f, 1f)
                        remaining -= w
                        val lineRtl = l.getParagraphDirection(l.getLineStart(i)) == ResolvedTextDirection.Rtl
                        val top = if (i == 0) 0f else oy + l.getLineTop(i)
                        val bottom = if (i == l.lineCount - 1) size.height else oy + l.getLineBottom(i)
                        val mask = if (lineRtl) {
                            val edge = ox + l.getLineRight(i) - t * (w + feather)
                            Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), startX = edge, endX = edge + feather)
                        } else {
                            val edge = ox + l.getLineLeft(i) + t * (w + feather)
                            Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = edge - feather, endX = edge)
                        }
                        val t0 = if (i == 0) -60f else top
                        val b0 = if (i == l.lineCount - 1) size.height + 60f else bottom
                        drawRect(mask, topLeft = Offset(-60f, t0), size = Size(size.width + 120f, b0 - t0), blendMode = BlendMode.DstIn)
                    }
                    canvas.restore()
                }
                .padding(LinePad),
            style = style.copy(brush = brush, shadow = glow),
        )
    }
}

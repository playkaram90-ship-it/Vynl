package app.vynl.ui.glass

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.vynl.music.MediaHub
import app.vynl.music.PlayerState
import app.vynl.ui.rememberHaptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** Big white play button; while music plays a soft light in the cover colour breathes behind it. */
@Composable
fun GlowPlayButton(isPlaying: Boolean, glow: Color, size: Dp = 68.dp, onPress: () -> Unit = {}) {
    val pulse = remember { Animatable(0f) }
    val strength = remember { Animatable(if (isPlaying) 1f else 0.35f) }
    LaunchedEffect(isPlaying) {
        launch { strength.animateTo(if (isPlaying) 1f else 0.35f, Springs.calm()) }
        if (isPlaying) while (true) {
            pulse.animateTo(1f, tween(1600, easing = FastOutSlowInEasing))
            pulse.animateTo(0f, tween(1600, easing = FastOutSlowInEasing))
        } else pulse.animateTo(0f, Springs.calm())
    }
    Box(
        Modifier.size(size)
            .drawBehind {
                val s = strength.value
                val r = this.size.minDimension * (0.95f + 0.18f * pulse.value)
                drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = 0.55f * s), glow.copy(alpha = 0.18f * s), Color.Transparent), center, r), r, center)
            }
            .pressable({ onPress(); MediaHub.playPause() }, CircleShape, PressFeel.CONFIRM, label = "Play/Pause")
            .clip(CircleShape)
            .background(Color.White),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            isPlaying,
            transitionSpec = {
                (scaleIn(Springs.press(), initialScale = 0.6f) + fadeIn()) togetherWith (scaleOut(Springs.press(), targetScale = 0.6f) + fadeOut())
            },
            label = "pp",
        ) { playing ->
            Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/Pause", Modifier.size(size * 0.56f), tint = Color(0xFF111114))
        }
    }
}

/**
 * The small console of the Deko-Modus: song progress (grab it to jump) and back / play / next.
 * [scale] makes everything bigger or smaller (setting "Größe").
 */
@Composable
fun DecoTransport(
    st: PlayerState,
    look: GlassLook,
    glow: Color,
    onPoke: () -> Unit,
    modifier: Modifier = Modifier,
    scale: Float = 1f,
    showTimes: Boolean = true,
    top: (@Composable () -> Unit)? = null,
) {
    val k = scale.coerceIn(0.6f, 1.4f)
    val stState = rememberUpdatedState(st)
    CompositionLocalProvider(LocalContentColor provides look.content) {
        GlassSurface(modifier.testTag("decoTransport"), look = look, cornerRadius = 24.dp * k) {
            Column(Modifier.padding(horizontal = 8.dp * k, vertical = 6.dp * k)) {
                top?.invoke()
                ElasticScrubber(
                    durationMs = st.track?.durationMs ?: 0L,
                    canSeek = st.canSeek,
                    isPlaying = st.isPlaying,
                    position = { stState.value.currentPosition() },
                    onSeek = { onPoke(); MediaHub.seekTo(it) },
                    glow = glow,
                    content = look.content,
                    showTimes = showTimes,
                    modifier = Modifier.padding(horizontal = 8.dp * k),
                )
                Row(
                    Modifier.fillMaxWidth().padding(top = 2.dp * k),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // compact: small side keys, a modest play button (size follows the "Größe" setting)
                    GlassIconButton(Icons.Rounded.SkipPrevious, "Zurück", { onPoke(); MediaHub.previous() }, size = 38.dp * k, iconSize = 22.dp * k, look = look)
                    Spacer(Modifier.width(12.dp * k))
                    GlowPlayButton(st.isPlaying, glow, 44.dp * k, onPress = onPoke)
                    Spacer(Modifier.width(12.dp * k))
                    GlassIconButton(Icons.Rounded.SkipNext, "Weiter", { onPoke(); MediaHub.next() }, size = 38.dp * k, iconSize = 22.dp * k, look = look)
                }
            }
        }
    }
}

/**
 * "Mini-Pille": always there, but quiet - after 4 s without touching it fades to 25 %.
 * Play button on the left, song in the middle (tap = all buttons), arrow on the right.
 */
@Composable
fun MicroPill(
    st: PlayerState,
    look: GlassLook,
    glow: Color,
    maxAlpha: Float,
    scale: Float,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var wake by remember { mutableIntStateOf(0) }
    val alpha = remember { Animatable(maxAlpha) }
    LaunchedEffect(wake, st.track?.key, maxAlpha) {
        alpha.animateTo(maxAlpha, tween(250))
        delay(4000)
        alpha.animateTo(0.25f * maxAlpha.coerceAtLeast(0.4f), tween(900))
    }
    val k = scale.coerceIn(0.7f, 1.4f)
    val t = st.track
    CompositionLocalProvider(LocalContentColor provides look.content) {
        Row(
            modifier
                .testTag("microPill")
                .graphicsLayer { this.alpha = alpha.value }
                // any touch on it wakes it up again
                .pointerInput(Unit) {
                    awaitPointerEventScope { while (true) { awaitPointerEvent(PointerEventPass.Initial); wake++ } }
                }
                .liquidGlass(look, RoundedCornerShape(50))
                .padding(start = 6.dp * k, end = 6.dp * k, top = 6.dp * k, bottom = 6.dp * k)
                .widthIn(max = 340.dp * k),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlowPlayButton(st.isPlaying, glow, 40.dp * k)
            Column(
                Modifier.weight(1f, fill = false).padding(horizontal = 12.dp * k)
                    .pressable(onOpen, RoundedCornerShape(14.dp), PressFeel.TAP, pressedScale = 0.96f, label = "Alle Knöpfe"),
            ) {
                Text(
                    t?.title ?: "Nichts läuft", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, color = look.content,
                )
                if (t != null && t.artist.isNotBlank()) Text(
                    t.artist, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = look.subtle,
                )
            }
            GlassIconButton(Icons.Rounded.ExpandLess, "Alle Knöpfe", onOpen, size = 36.dp * k, iconSize = 22.dp * k, look = look, filled = true)
        }
    }
}

/**
 * "Frei": the console floats where you put it. Drag it anywhere; let go and it snaps to the nearest
 * edge or the middle when it is close. Position is kept as a fraction of the screen.
 */
@Composable
fun FreeConsole(
    st: PlayerState,
    look: GlassLook,
    glow: Color,
    x: Float,
    y: Float,
    scale: Float,
    maxAlpha: Float,
    onPoke: () -> Unit,
    onMoved: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        var size by remember { mutableStateOf(IntSize.Zero) }
        val pos = remember { Animatable(Offset(x * w, y * h), Offset.VectorConverter) }
        var dragging by remember { mutableStateOf(false) }
        // settings changed from outside (reset, other screen size): glide there
        LaunchedEffect(x, y, w, h) { if (!dragging) pos.animateTo(Offset(x * w, y * h), Springs.slide()) }
        val alpha = remember { Animatable(maxAlpha) }
        var wake by remember { mutableIntStateOf(0) }
        LaunchedEffect(wake, maxAlpha) {
            alpha.animateTo(1f, tween(200))
            delay(3500)
            alpha.animateTo(maxAlpha, tween(800))
        }
        val margin = with(density) { 12.dp.toPx() }
        fun clampC(c: Offset): Offset {
            val hw = size.width / 2f + margin
            val hh = size.height / 2f + margin
            return Offset(c.x.coerceIn(hw.coerceAtMost(w / 2), (w - hw).coerceAtLeast(w / 2)), c.y.coerceIn(hh.coerceAtMost(h / 2), (h - hh).coerceAtLeast(h / 2)))
        }
        Box(
            Modifier
                .offset { val c = clampC(pos.value); IntOffset((c.x - size.width / 2f).roundToInt(), (c.y - size.height / 2f).roundToInt()) }
                .onSizeChanged { size = it }
                .graphicsLayer {
                    this.alpha = alpha.value
                    val s = if (dragging) 1.04f else 1f
                    scaleX = s; scaleY = s
                }
                .pointerInput(w, h) {
                    awaitPointerEventScope { while (true) { awaitPointerEvent(PointerEventPass.Initial); wake++ } }
                }
                .pointerInput(w, h) {
                    detectDragGestures(
                        onDragStart = { dragging = true; haptics.grab(); onPoke() },
                        onDragEnd = {
                            dragging = false
                            val c = clampC(pos.value)
                            // snap to the edges / the middle when close
                            val hw = size.width / 2f + margin
                            val hh = size.height / 2f + margin
                            val xs = listOf(hw, w / 2f, w - hw)
                            val ys = listOf(hh, h / 2f, h - hh)
                            val sx = xs.minBy { abs(it - c.x) }.let { if (abs(it - c.x) < w * 0.12f) it else c.x }
                            val sy = ys.minBy { abs(it - c.y) }.let { if (abs(it - c.y) < h * 0.08f) it else c.y }
                            if (sx != c.x || sy != c.y) haptics.snap()
                            val target = Offset(sx, sy)
                            scope.launch { pos.snapTo(c); pos.animateTo(target, Springs.slide()) }
                            onMoved((sx / w).coerceIn(0f, 1f), (sy / h).coerceIn(0f, 1f))
                        },
                        onDragCancel = { dragging = false },
                    ) { change, amount ->
                        change.consume()
                        scope.launch { pos.snapTo(clampC(pos.value + amount)) }
                    }
                },
        ) {
            DecoTransport(
                st, look, glow, onPoke, Modifier.width(300.dp * scale.coerceIn(0.7f, 1.4f)).testTag("freeConsole"), scale, showTimes = false,
                top = {
                    // grab line: shows that it can be moved
                    // a generous strip, so grabbing it never lands on the song bar below
                    Box(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 10.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(width = 30.dp, height = 4.dp).background(look.content.copy(alpha = 0.3f), RoundedCornerShape(50)))
                    }
                },
            )
        }
    }
}

/** Big round play / pause sign in the middle that pops up and fades, as feedback for a double tap. */
@Composable
fun PlayFlash(trigger: Int, playing: Boolean, look: GlassLook, modifier: Modifier = Modifier) {
    val a = remember { Animatable(0f) }
    val s = remember { Animatable(0.7f) }
    LaunchedEffect(trigger) {
        if (trigger == 0) return@LaunchedEffect
        a.snapTo(1f); s.snapTo(0.7f)
        launch { s.animateTo(1.1f, tween(650, easing = FastOutSlowInEasing)) }
        delay(280)
        a.animateTo(0f, tween(420))
    }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(96.dp).graphicsLayer { alpha = a.value; scaleX = s.value; scaleY = s.value }
                .liquidGlass(look, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (playing) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, null, Modifier.size(52.dp), tint = look.content)
        }
    }
}

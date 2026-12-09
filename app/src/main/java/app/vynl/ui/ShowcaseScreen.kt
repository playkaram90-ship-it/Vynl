package app.vynl.ui

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.vynl.data.BgMode
import app.vynl.data.DesignStore
import app.vynl.data.Prefs
import app.vynl.music.MediaHub
import app.vynl.music.Track
import app.vynl.render.ColorUtil
import app.vynl.render.VinylRenderer
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Background colour for a cover in the given mode. */
fun backdropColor(mode: BgMode, art: Bitmap?): Int {
    val dom = ColorUtil.palette(art).firstOrNull() ?: 0xFF8A8A8A.toInt()
    return when (mode) {
        BgMode.COVER_LIGHT, BgMode.BLUR -> if (art == null) 0xFFE4E1DC.toInt() else ColorUtil.pastel(dom)
        BgMode.COVER_DARK -> if (art == null) 0xFF1C1A18.toInt() else ColorUtil.darkTint(dom, 0.2f)
        BgMode.BLACK -> 0xFF000000.toInt()
        BgMode.WHITE -> 0xFFF4F3F1.toInt()
    }
}

private fun blurred(art: Bitmap): Bitmap {
    val tiny = Bitmap.createScaledBitmap(art, 8, 8, true)
    val mid = Bitmap.createScaledBitmap(tiny, 32, 32, true)
    return Bitmap.createScaledBitmap(mid, 256, 256, true)
}

/** Rotation that spins up / slows down like a real platter. */
@Composable
fun rememberSpin(isPlaying: Boolean, rpm: Float): State<Float> {
    val angle = remember { mutableFloatStateOf(0f) }
    val spin = animateFloatAsState(if (isPlaying) 1f else 0f, tween(if (isPlaying) 900 else 1600), label = "spin")
    val spinState = rememberUpdatedState(spin)
    LaunchedEffect(isPlaying, rpm) {
        var last = 0L
        while (isActive) {
            val keep = withFrameNanos { t ->
                if (last != 0L) angle.floatValue = (angle.floatValue + (t - last) / 1e9f * rpm * 6f * spinState.value.value) % 360f
                last = t
                isPlaying || spinState.value.value > 0.01f
            }
            if (!keep) break
        }
    }
    return angle
}

/**
 * The "deco" view: album sleeve with the record sliding out and spinning, colours taken from the cover.
 * Made to sit on a tablet/phone while music plays in the background.
 */
@Composable
fun ShowcaseScreen(interactive: Boolean = true, onOpenMenu: () -> Unit = {}) {
    val st by MediaHub.state.collectAsStateWithLifecycle()
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val designs by DesignStore.designs.collectAsStateWithLifecycle()
    val design = designs.firstOrNull { it.id == settings.selectedDesignId } ?: designs.first()
    val context = LocalContext.current

    // --- track change: record slides into the sleeve, sleeve swaps, record slides out again ---
    var shown by remember { mutableStateOf<Track?>(st.track) }
    val slide = remember { Animatable(0f) }
    val latest = rememberUpdatedState(st.track)
    LaunchedEffect(st.track?.key) {
        if (shown?.key != latest.value?.key && slide.value > 0.05f) slide.animateTo(0f, tween(500, easing = FastOutSlowInEasing))
        shown = latest.value
        delay(150)
        slide.animateTo(1f, tween(1100, easing = FastOutSlowInEasing))
    }
    val track = if (shown?.key == st.track?.key) st.track else shown
    val art = track?.art

    val bgTarget = Color(backdropColor(settings.bgMode, art))
    val bg by animateColorAsState(bgTarget, tween(1200), label = "bg")
    val blur = remember(art, settings.bgMode) { if (settings.bgMode == BgMode.BLUR && art != null) blurred(art).asImageBitmap() else null }
    val onBg = if (bg.luminance() > 0.5f && blur == null) Color(0xFF1A1A1A) else Color.White

    val angle by rememberSpin(st.isPlaying, settings.speed.rpm)
    val armTarget = if (slide.value > 0.95f && settings.showTonearm) armAngle(st.isPlaying, st.progress()) else -3f
    val arm by animateFloatAsState(armTarget, tween(1200), label = "arm")

    // gentle drift so nothing burns into OLED screens
    var drift by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current
    LaunchedEffect(settings.burnInShift) {
        if (!settings.burnInShift) { drift = Offset.Zero; return@LaunchedEffect }
        val amp = with(density) { 8.dp.toPx() }
        while (isActive) {
            val t = System.currentTimeMillis() / 1000.0
            drift = Offset((sin(t / 97.0) * amp).toFloat(), (cos(t / 131.0) * amp).toFloat())
            delay(15_000)
        }
    }

    var controls by remember { mutableStateOf(false) }
    var poke by remember { mutableIntStateOf(0) }
    LaunchedEffect(controls, poke) { if (controls) { delay(5000); controls = false } }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(bg)
            .then(
                if (!interactive) Modifier else Modifier
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { controls = !controls },
                            onDoubleTap = { MediaHub.playPause() },
                        )
                    }
                    .pointerInput(settings.swipeToSkip) {
                        if (!settings.swipeToSkip) return@pointerInput
                        var dx = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { dx = 0f },
                            onDragEnd = {
                                if (abs(dx) > size.width * 0.15f) { if (dx < 0) MediaHub.next() else MediaHub.previous() }
                            },
                        ) { ch, d -> ch.consume(); dx += d }
                    },
            ),
    ) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val titleSpace = if (settings.showTitle) with(density) { 72.dp.toPx() } else 0f
        val base = VinylRenderer.sceneLayout(w * 0.92f, (h - titleSpace) * 0.9f, 1f)
        val discPx = (base.r * 2).roundToInt().coerceAtLeast(1)
        val disc = rememberDisc(discPx, design, art, track?.title, track?.artist)
        val sheen = remember(discPx) { VinylRenderer.renderSheen(discPx).asImageBitmap() }
        val nativePaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }

        if (blur != null) {
            Canvas(Modifier.fillMaxSize()) {
                val s = maxOf(size.width, size.height)
                drawImage(blur, dstOffset = IntOffset(((size.width - s) / 2).roundToInt(), ((size.height - s) / 2).roundToInt()),
                    dstSize = IntSize(s.roundToInt(), s.roundToInt()))
                drawRect(Color.Black.copy(alpha = 0.18f))
            }
        }

        Canvas(Modifier.fillMaxSize()) {
            val ox = w * 0.04f + drift.x
            val oy = (h - titleSpace) * 0.05f + drift.y
            val l = VinylRenderer.sceneLayout(w * 0.92f, (h - titleSpace) * 0.9f, slide.value)
            val cx = l.cx + ox
            val cy = l.cy + oy
            val r = l.r
            drawCircle(Color.Black.copy(alpha = 0.18f), r, Offset(cx + r * 0.02f, cy + r * 0.04f))
            drawDisc(disc, sheen, cx, cy, r, discPx, angle)
            drawIntoCanvas { c ->
                val rect = android.graphics.RectF(l.sleeve.left + ox, l.sleeve.top + oy, l.sleeve.right + ox, l.sleeve.bottom + oy)
                VinylRenderer.drawSleeve(c.nativeCanvas, rect, art, nativePaint)
            }
            if (settings.showTonearm) {
                if (l.vertical) rotate(90f, Offset(cx, cy)) { drawTonearm(cx, cy, r, arm) } else drawTonearm(cx, cy, r, arm)
            }
        }

        if (settings.showTitle && track != null) {
            Column(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp).widthIn(max = 600.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(track.title, color = onBg, style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                Text(track.artist, color = onBg.copy(alpha = 0.7f), style = MaterialTheme.typography.bodyLarge, fontFamily = FontFamily.Serif,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        if (interactive && !st.hasPermission) {
            Box(Modifier.align(Alignment.TopCenter).padding(16.dp).widthIn(max = 520.dp)) {
                CompositionLocalProvider(LocalContentColor provides Color.White) { PermissionCard() }
            }
        }

        if (interactive) {
            AnimatedVisibility(controls, Modifier.fillMaxSize(), enter = fadeIn(), exit = fadeOut()) {
                CompositionLocalProvider(LocalContentColor provides onBg) {
                    Box(Modifier.fillMaxSize().padding(16.dp)) {
                        val pill = Modifier.clip(RoundedCornerShape(50)).background(onBg.copy(alpha = 0.1f))
                        // top right: menu + share
                        Row(pill.align(Alignment.TopEnd)) {
                            IconButton(onClick = { ShareUtil.shareNowPlaying(context, design, track, settings.bgMode) }) { Icon(Icons.Rounded.Share, "Teilen") }
                            IconButton(onClick = onOpenMenu) { Icon(Icons.Rounded.GridView, "Menü") }
                        }
                        // bottom left: backdrop swatches + design switch
                        Row(
                            pill.align(Alignment.BottomStart).padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BgMode.entries.forEach { m ->
                                val sel = settings.bgMode == m
                                Box(
                                    Modifier.size(26.dp).clip(CircleShape)
                                        .background(Color(backdropColor(m, art)))
                                        .border(if (sel) 2.5.dp else 1.dp, if (sel) MaterialTheme.colorScheme.primary else onBg.copy(alpha = 0.3f), CircleShape)
                                        .clickable { poke++; Prefs.update { it.copy(bgMode = m) } },
                                    contentAlignment = Alignment.Center,
                                ) { if (m == BgMode.BLUR) Icon(Icons.Rounded.BlurOn, null, Modifier.size(16.dp), tint = Color(0x99000000)) }
                            }
                            Spacer(Modifier.size(4.dp))
                            Row(
                                Modifier.clip(RoundedCornerShape(50)).background(onBg.copy(alpha = 0.12f)).clickable {
                                    poke++
                                    val i = designs.indexOfFirst { it.id == design.id }
                                    Prefs.update { it.copy(selectedDesignId = designs[(i + 1) % designs.size].id) }
                                }.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Album, null, Modifier.size(16.dp))
                                Text(" " + design.name.substringBefore(" –"), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        }
                        // bottom right: transport
                        Row(pill.align(Alignment.BottomEnd), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { poke++; MediaHub.previous() }) { Icon(Icons.Rounded.SkipPrevious, "Zurück") }
                            IconButton(onClick = { poke++; MediaHub.playPause() }) {
                                Icon(if (st.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/Pause")
                            }
                            IconButton(onClick = { poke++; MediaHub.next() }) { Icon(Icons.Rounded.SkipNext, "Weiter") }
                        }
                    }
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawDisc(
    disc: ImageBitmap?, sheen: ImageBitmap, cx: Float, cy: Float, r: Float, px: Int, angle: Float,
) {
    val off = IntOffset((cx - r).roundToInt(), (cy - r).roundToInt())
    if (disc != null) {
        rotate(angle, Offset(cx, cy)) { drawImage(disc, dstOffset = off, dstSize = IntSize(px, px)) }
    } else {
        drawCircle(Color(0xFF151515), r, Offset(cx, cy))
    }
    drawImage(sheen, dstOffset = off, dstSize = IntSize(px, px))
}


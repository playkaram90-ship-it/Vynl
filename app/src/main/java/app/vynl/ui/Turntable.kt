package app.vynl.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import app.vynl.data.VinylDesign
import app.vynl.render.VinylRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

/** Renders a record bitmap off the main thread. */
private val renderDispatcher = kotlinx.coroutines.Dispatchers.Default.limitedParallelism(2)

@Composable
fun rememberDisc(sizePx: Int, design: VinylDesign, art: Bitmap?, labelTitle: String?, labelArtist: String? = null): ImageBitmap? {
    val state = produceState<ImageBitmap?>(null, sizePx, design, art, labelTitle, labelArtist) {
        if (sizePx <= 0) return@produceState
        value = withContext(renderDispatcher) {
            VinylRenderer.renderDisc(sizePx, design, art, labelTitle, labelArtist).asImageBitmap()
        }
    }
    return state.value
}

/** Current disc plus the previous one fading out, so design changes blend instead of jumping. */
class DiscFade(val current: ImageBitmap?, val previous: ImageBitmap?, val mix: Float)

@Composable
fun rememberDiscFade(sizePx: Int, design: VinylDesign, art: Bitmap?, labelTitle: String?, labelArtist: String? = null): DiscFade {
    val disc = rememberDisc(sizePx, design, art, labelTitle, labelArtist)
    val holder = remember { arrayOf<ImageBitmap?>(null, null) } // [current, previous]
    val mix = remember { Animatable(1f) }
    LaunchedEffect(disc) {
        if (disc == null || disc === holder[0]) return@LaunchedEffect
        holder[1] = holder[0]
        holder[0] = disc
        if (holder[1] != null) {
            mix.snapTo(0f)
            mix.animateTo(1f, tween(320))
        }
        holder[1] = null
    }
    return DiscFade(holder[0] ?: disc, holder[1], mix.value)
}

@Composable
fun Turntable(
    design: VinylDesign,
    art: Bitmap?,
    labelTitle: String?,
    isPlaying: Boolean,
    progress: Float,
    rpm: Float,
    showTonearm: Boolean,
    modifier: Modifier = Modifier,
    onTap: () -> Unit = {},
    onSwipe: ((direction: Int) -> Unit)? = null,
    labelArtist: String? = null,
) {
    val armStyle = app.vynl.data.Prefs.settings.collectAsState().value.tonearmStyle
    BoxWithConstraints(modifier.aspectRatio(1f)) {
        val w = constraints.maxWidth
        val discPx = (w * if (showTonearm) 0.86f else 0.96f).roundToInt()
        val disc = rememberDisc(discPx, design, art, labelTitle, labelArtist)
        val sheenStrength = app.vynl.data.Prefs.settings.collectAsState().value.sheen
        val sheen = remember(discPx, sheenStrength) { if (discPx > 0) VinylRenderer.renderSheen(discPx, sheenStrength).asImageBitmap() else null }

        var angle by remember { mutableFloatStateOf(0f) }
        val spin = animateFloatAsState(if (isPlaying) 1f else 0f, tween(if (isPlaying) 900 else 1400), label = "spin")
        val spinState = rememberUpdatedState(spin)
        LaunchedEffect(isPlaying, rpm) {
            var last = 0L
            while (isActive) {
                val keepGoing = withFrameNanos { t ->
                    if (last != 0L) {
                        val dt = (t - last) / 1_000_000_000f
                        angle = (angle + dt * rpm * 6f * spinState.value.value) % 360f
                    }
                    last = t
                    isPlaying || spinState.value.value > 0.01f
                }
                if (!keepGoing) break
            }
        }

        val armTarget = armAngle(isPlaying, progress)
        val arm by animateFloatAsState(armTarget, tween(1100), label = "arm")

        val swipeOffset = remember { Animatable(0f) }
        val scope = rememberCoroutineScope()
        val threshold = with(LocalDensity.current) { (w * 0.25f) }
        val onSwipeState = rememberUpdatedState(onSwipe)
        val onTapState = rememberUpdatedState(onTap)

        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures(onTap = { onTapState.value() }) }
                .pointerInput(onSwipe != null) {
                    if (onSwipe == null) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val dx = swipeOffset.value
                            scope.launch {
                                if (abs(dx) > threshold) {
                                    onSwipeState.value?.invoke(if (dx < 0) 1 else -1)
                                }
                                swipeOffset.animateTo(0f, spring(dampingRatio = 0.6f))
                            }
                        },
                        onDragCancel = { scope.launch { swipeOffset.animateTo(0f) } },
                    ) { change, drag ->
                        change.consume()
                        scope.launch { swipeOffset.snapTo((swipeOffset.value + drag).coerceIn(-w * 0.5f, w * 0.5f)) }
                    }
                },
        ) {
            val r = discPx / 2f
            val cx = size.width * (if (showTonearm) 0.45f else 0.5f) + swipeOffset.value
            val cy = size.height * 0.5f
            // platter shadow
            drawCircle(
                Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent), Offset(cx, cy + r * 0.06f), r * 1.12f),
                r * 1.12f, Offset(cx, cy + r * 0.06f),
            )
            if (disc != null) {
                rotate(angle, Offset(cx, cy)) {
                    drawImage(disc, dstOffset = IntOffset((cx - r).roundToInt(), (cy - r).roundToInt()), dstSize = IntSize(discPx, discPx))
                }
            } else {
                drawCircle(Color(0xFF151515), r, Offset(cx, cy))
            }
            sheen?.let { drawImage(it, dstOffset = IntOffset((cx - r).roundToInt(), (cy - r).roundToInt()), dstSize = IntSize(discPx, discPx)) }
            if (showTonearm) drawTonearm(cx - swipeOffset.value, cy, r, arm, armStyle)
        }
    }
}

fun DrawScope.drawTonearm(cx: Float, cy: Float, r: Float, theta: Float, style: app.vynl.data.TonearmStyle = app.vynl.data.TonearmStyle.WHITE) {
    drawIntoCanvas { VinylRenderer.drawTonearm(it.nativeCanvas, cx, cy, r, theta, style) }
}

/** Arm angle for a given play state / song progress. */
fun armAngle(isPlaying: Boolean, progress: Float) = if (isPlaying) 18f + 12f * progress.coerceIn(0f, 1f) else -3f

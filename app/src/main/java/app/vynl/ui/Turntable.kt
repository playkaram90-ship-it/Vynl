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
@Composable
fun rememberDisc(sizePx: Int, design: VinylDesign, art: Bitmap?, labelTitle: String?, labelArtist: String? = null): ImageBitmap? {
    val state = produceState<ImageBitmap?>(null, sizePx, design, art, labelTitle, labelArtist) {
        if (sizePx <= 0) return@produceState
        value = withContext(Dispatchers.Default) {
            VinylRenderer.renderDisc(sizePx, design, art, labelTitle, labelArtist).asImageBitmap()
        }
    }
    return state.value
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
    BoxWithConstraints(modifier.aspectRatio(1f)) {
        val w = constraints.maxWidth
        val discPx = (w * if (showTonearm) 0.86f else 0.96f).roundToInt()
        val disc = rememberDisc(discPx, design, art, labelTitle, labelArtist)
        val sheen = remember(discPx) { if (discPx > 0) VinylRenderer.renderSheen(discPx).asImageBitmap() else null }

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
            if (showTonearm) drawTonearm(cx - swipeOffset.value, cy, r, arm)
        }
    }
}

fun DrawScope.drawTonearm(cx: Float, cy: Float, r: Float, theta: Float) {
    val pivot = Offset(cx + r * 1.08f, cy - r * 0.9f)
    val len = r * 1.55f
    val silver = Brush.linearGradient(listOf(Color(0xFFF0F0F0), Color(0xFF9A9A9A), Color(0xFFE0E0E0)))
    drawCircle(Color(0xFF2A2A2E), r * 0.15f, pivot)
    drawCircle(Color(0xFF55555C), r * 0.1f, pivot)
    rotate(theta, pivot) {
        translate(r * 0.03f, r * 0.04f) {
            drawLine(Color.Black.copy(alpha = 0.25f), pivot, Offset(pivot.x, pivot.y + len * 0.85f), r * 0.045f, StrokeCap.Round)
        }
        drawRoundRect(Color(0xFF5A5A60), Offset(pivot.x - r * 0.08f, pivot.y - r * 0.26f), Size(r * 0.16f, r * 0.16f), CornerRadius(r * 0.03f))
        val elbow = Offset(pivot.x, pivot.y + len * 0.85f)
        val tip = Offset(pivot.x - len * 0.07f, pivot.y + len)
        drawLine(silver, Offset(pivot.x, pivot.y - r * 0.1f), elbow, r * 0.04f, StrokeCap.Round)
        drawLine(silver, elbow, tip, r * 0.04f, StrokeCap.Round)
        rotate(20f, tip) {
            drawRoundRect(Color(0xFF26262A), Offset(tip.x - r * 0.065f, tip.y - r * 0.045f), Size(r * 0.13f, r * 0.195f), CornerRadius(r * 0.02f))
            drawRect(Color(0xFFFFB547), Offset(tip.x - r * 0.025f, tip.y + r * 0.1f), Size(r * 0.05f, r * 0.04f))
        }
    }
    drawCircle(Color(0xFFD8D8D8), r * 0.06f, pivot)
}

/** Arm angle for a given play state / song progress. */
fun armAngle(isPlaying: Boolean, progress: Float) = if (isPlaying) 18f + 12f * progress.coerceIn(0f, 1f) else -3f

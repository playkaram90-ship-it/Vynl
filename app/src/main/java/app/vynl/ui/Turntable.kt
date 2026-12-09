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
fun rememberDisc(sizePx: Int, design: VinylDesign, art: Bitmap?, labelTitle: String?): ImageBitmap? {
    val state = produceState<ImageBitmap?>(null, sizePx, design, art, labelTitle) {
        if (sizePx <= 0) return@produceState
        value = withContext(Dispatchers.Default) {
            VinylRenderer.renderDisc(sizePx, design, art, labelTitle).asImageBitmap()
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
) {
    BoxWithConstraints(modifier.aspectRatio(1f)) {
        val w = constraints.maxWidth
        val discPx = (w * if (showTonearm) 0.86f else 0.96f).roundToInt()
        val disc = rememberDisc(discPx, design, art, labelTitle)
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

        val armTarget = if (isPlaying) 13f + 9f * progress.coerceIn(0f, 1f) else -3f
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
            if (showTonearm) drawTonearm(arm)
        }
    }
}

private fun DrawScope.drawTonearm(theta: Float) {
    val w = size.width
    val pivot = Offset(w * 0.92f, w * 0.1f)
    val len = w * 0.62f
    val silver = Brush.linearGradient(listOf(Color(0xFFE6E6E6), Color(0xFF9A9A9A), Color(0xFFDADADA)))
    // base plate
    drawCircle(Color(0xFF1E1E22), w * 0.07f, pivot)
    drawCircle(Color(0xFF3A3A40), w * 0.05f, pivot)
    rotate(theta, pivot) {
        // shadow
        translate(w * 0.012f, w * 0.018f) {
            drawLine(Color.Black.copy(alpha = 0.35f), pivot, Offset(pivot.x, pivot.y + len * 0.85f), w * 0.02f, StrokeCap.Round)
        }
        // counterweight
        drawRoundRect(Color(0xFF4A4A50), Offset(pivot.x - w * 0.035f, pivot.y - w * 0.11f), Size(w * 0.07f, w * 0.07f), CornerRadius(w * 0.012f))
        // arm tube
        val elbow = Offset(pivot.x, pivot.y + len * 0.85f)
        val tip = Offset(pivot.x - len * 0.07f, pivot.y + len)
        drawLine(silver, Offset(pivot.x, pivot.y - w * 0.05f), elbow, w * 0.017f, StrokeCap.Round)
        drawLine(silver, elbow, tip, w * 0.017f, StrokeCap.Round)
        // headshell
        rotate(20f, tip) {
            drawRoundRect(Color(0xFF26262A), Offset(tip.x - w * 0.028f, tip.y - w * 0.02f), Size(w * 0.056f, w * 0.085f), CornerRadius(w * 0.01f))
            drawRoundRect(Color(0xFFFFB547), Offset(tip.x - w * 0.012f, tip.y + w * 0.045f), Size(w * 0.024f, w * 0.018f), CornerRadius(w * 0.004f))
        }
    }
    drawCircle(silver, w * 0.028f, pivot)
}

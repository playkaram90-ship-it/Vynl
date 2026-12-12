package app.vynl.ui.glass

import android.graphics.BlurMaskFilter
import android.os.Build
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource

/**
 * The backdrop glass surfaces look through. Null = no live blur here (old Android, TV, switched off):
 * the glass then gets a denser tinted fill instead.
 */
val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

/** The blur source of one screen: what is drawn with [glassSource] can be seen blurred through glass. */
@Stable
class GlassBackdrop(val state: HazeState, val enabled: Boolean)

@Composable
fun rememberGlassBackdrop(userWants: Boolean): GlassBackdrop {
    val context = LocalContext.current
    val state = remember { HazeState() }
    val enabled = remember(userWants) { GlassCaps.blur(context, userWants) }
    return remember(state, enabled) { GlassBackdrop(state, enabled) }
}

/** Marks the background of a screen: glass surfaces on top show it blurred. */
fun Modifier.glassSource(b: GlassBackdrop): Modifier = if (b.enabled) hazeSource(b.state) else this

/** Glass surfaces inside [content] blur what was marked with [glassSource]. */
@Composable
fun ProvideGlass(b: GlassBackdrop, content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalHazeState provides (if (b.enabled) b.state else null), content = content)

/** Colours of one glass surface. */
@Immutable
data class GlassLook(
    /** Glass on a dark backdrop (white content) or a light one. */
    val dark: Boolean = true,
    /** Cover colour mixed into the glass (14 %), Unspecified = neutral. */
    val tint: Color = Color.Unspecified,
    /** 0..1 - how strong the light edge and the gloss are. */
    val shine: Float = 1f,
    /** Thicker glass for big surfaces full of text (sheets): the backdrop shows through less. */
    val thick: Boolean = false,
) {
    val content: Color get() = if (dark) Color.White else Color(0xFF1C1C1E)
    val subtle: Color get() = content.copy(alpha = 0.62f)

    /** Fill over the blurred backdrop: light enough to let the blur through. */
    internal val blurTop: Color get() = if (dark) Color(0xFF3A3A40).copy(alpha = if (thick) 0.58f else 0.34f) else Color.White.copy(alpha = if (thick) 0.72f else 0.52f)
    internal val blurBottom: Color get() = if (dark) Color(0xFF16161A).copy(alpha = if (thick) 0.7f else 0.46f) else Color(0xFFF2F2F7).copy(alpha = if (thick) 0.8f else 0.62f)

    /** Fill without live blur: dense enough that the content stays readable on any background. */
    internal val solidTop: Color get() = if (dark) Color(0xFF3E3E42).copy(alpha = 0.86f) else Color.White.copy(alpha = 0.94f)
    internal val solidBottom: Color get() = if (dark) Color(0xFF1C1C1E).copy(alpha = 0.84f) else Color(0xFFF2F2F7).copy(alpha = 0.9f)
}

/**
 * iOS 26 light edge: a hairline that is bright top left, disappears in the middle and comes back faintly
 * bottom right - as if the light falls on the rounded rim of a glass slab.
 */
fun Modifier.specularRim(shape: Shape, width: Dp = GlassTokens.RimWidth, strength: Float = 1f, dark: Boolean = true): Modifier {
    val s = strength.coerceIn(0f, 1.5f)
    val top = Color.White.copy(alpha = (0.55f * s).coerceAtMost(1f))
    val bottom = Color.White.copy(alpha = ((if (dark) 0.18f else 0.45f) * s).coerceAtMost(1f))
    return border(width, Brush.linearGradient(0f to top, 0.5f to Color.Transparent, 1f to bottom), shape)
}

/** Fine grain on the glass: breaks up the colour steps (banding) a smooth blur would show. */
private object GlassNoise {
    val tile: ImageBitmap by lazy {
        val n = 96
        val rnd = java.util.Random(11)
        val px = IntArray(n * n) {
            val v = rnd.nextInt(256)
            val a = 10 + rnd.nextInt(14)
            android.graphics.Color.argb(a, v, v, v)
        }
        android.graphics.Bitmap.createBitmap(px, n, n, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
    }
    val brush: ShaderBrush by lazy { ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated)) }
}

/**
 * Soft shadow around the glass - only outside its shape, so it never darkens what is seen through
 * the (see-through) glass itself.
 */
fun Modifier.glassShadow(shape: Shape, radius: Dp = 22.dp, alpha: Float = 0.22f, dy: Dp = 6.dp): Modifier = drawBehind {
    if (Build.VERSION.SDK_INT < 28 || alpha <= 0f) return@drawBehind
    val outline = shape.createOutline(size, layoutDirection, this)
    val path = Path().apply { addShape(outline) }
    clipPath(path, ClipOp.Difference) {
        drawIntoCanvas { c ->
            val p = Paint().asFrameworkPaint().apply {
                isAntiAlias = true
                color = Color.Black.copy(alpha = alpha).toArgb()
                maskFilter = BlurMaskFilter(radius.toPx(), BlurMaskFilter.Blur.NORMAL)
            }
            val shifted = Path().apply { addShape(outline); translate(androidx.compose.ui.geometry.Offset(0f, dy.toPx())) }
            c.nativeCanvas.drawPath(shifted.asAndroidPath(), p)
        }
    }
}

private fun Path.addShape(o: Outline) {
    when (o) {
        is Outline.Rectangle -> addRect(o.rect)
        is Outline.Rounded -> addRoundRect(o.roundRect)
        is Outline.Generic -> addPath(o.path)
    }
}

/**
 * Glass as a modifier, for pills and small bars: blur of the backdrop (when there is one), tint, grain,
 * gloss and the light edge. Content is drawn on top and clipped to the shape.
 */
fun Modifier.liquidGlass(
    look: GlassLook = GlassLook(),
    shape: Shape = RoundedCornerShape(GlassTokens.PillRadius),
    blurRadius: Dp = GlassTokens.Blur,
    shadow: Boolean = true,
): Modifier = composed {
    val haze = LocalHazeState.current
    val gloss = remember { if (GlassCaps.shaders) runCatching { GlossShader() }.getOrNull() else null }
    this
        .then(if (shadow) Modifier.glassShadow(shape) else Modifier)
        .clip(shape)
        .then(
            if (haze != null) Modifier.hazeEffect(
                haze,
                HazeStyle(
                    backgroundColor = if (look.dark) Color(0xFF101012) else Color(0xFFF4F4F7),
                    tints = listOf(HazeTint(Brush.verticalGradient(listOf(look.blurTop, look.blurBottom)))),
                    blurRadius = blurRadius,
                    noiseFactor = 0.08f,
                    fallbackTint = HazeTint(look.solidBottom),
                ),
            ) else Modifier,
        )
        .drawWithCache {
            val fill = Brush.verticalGradient(listOf(look.solidTop, look.solidBottom))
            val tint = if (look.tint.isSpecified()) look.tint.copy(alpha = GlassTokens.TintAlpha) else Color.Transparent
            val outline = shape.createOutline(size, layoutDirection, this)
            val radius = when (outline) {
                is Outline.Rounded -> outline.roundRect.topLeftCornerRadius.x
                else -> 0f
            }
            gloss?.update(size.width, size.height, radius, look.shine)
            onDrawBehind {
                if (haze == null) {
                    drawRect(fill)
                    drawRect(GlassNoise.brush, alpha = 0.6f)
                }
                if (tint.alpha > 0f) drawRect(tint)
            }
        }
        .drawWithContent {
            drawContent()
            drawGloss(gloss, look.shine)
        }
        .specularRim(shape, strength = look.shine, dark = look.dark)
}

private fun Color.isSpecified(): Boolean = this != Color.Unspecified

/**
 * The gloss: the AGSL shader where it can run, a simple soft highlight otherwise. Shaders only work in
 * hardware drawing - a software canvas (screenshots into a bitmap, some old devices) would crash on them.
 */
private fun DrawScope.drawGloss(gloss: GlossShader?, shine: Float) {
    if (gloss != null && drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
        drawRect(gloss.brush)
    } else if (shine > 0f) {
        drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.10f * shine), Color.Transparent), endY = size.height * 0.55f))
    }
}

/**
 * A glass surface for bigger things (the dock, sheets): the blurred backdrop sits on its own layer and is
 * bent a little at the edges (Android 13+), the light edge and gloss lie above, and the content is NOT
 * clipped - so e.g. the time bubble of the scrubber can float out over the edge.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    look: GlassLook = GlassLook(),
    cornerRadius: Dp = GlassTokens.DockRadius,
    blurRadius: Dp = GlassTokens.Blur,
    refract: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val haze = LocalHazeState.current
    val density = LocalDensity.current
    val refractor = remember { if (refract && GlassCaps.shaders) runCatching { RefractShader() }.getOrNull() else null }
    Box(modifier.glassShadow(shape)) {
        if (haze != null) Box(
            Modifier.matchParentSize().clip(shape)
                .then(if (refractor != null) Modifier.graphicsLayer {
                    val r = with(density) { cornerRadius.toPx() }
                    renderEffect = refractor.effect(size.width, size.height, r, with(density) { 7.dp.toPx() })
                    clip = true
                    this.shape = shape
                } else Modifier)
                .hazeEffect(
                    haze,
                    HazeStyle(
                        backgroundColor = if (look.dark) Color(0xFF101012) else Color(0xFFF4F4F7),
                        tints = listOf(HazeTint(Brush.verticalGradient(listOf(look.blurTop, look.blurBottom)))),
                        blurRadius = blurRadius,
                        noiseFactor = 0.08f,
                        fallbackTint = HazeTint(look.solidBottom),
                    ),
                ),
        )
        Box(Modifier.matchParentSize().liquidGlassOverlay(look, shape, solid = haze == null))
        content()
    }
}

/** Fill (when there is no blur), cover tint, grain, gloss and light edge - everything above the blur. */
private fun Modifier.liquidGlassOverlay(look: GlassLook, shape: Shape, solid: Boolean): Modifier = composed {
    val gloss = remember { if (GlassCaps.shaders) runCatching { GlossShader() }.getOrNull() else null }
    this.clip(shape)
        .drawWithCache {
            val fill = Brush.verticalGradient(listOf(look.solidTop, look.solidBottom))
            val tint = if (look.tint.isSpecified()) look.tint.copy(alpha = GlassTokens.TintAlpha) else Color.Transparent
            val outline = shape.createOutline(size, layoutDirection, this)
            val radius = (outline as? Outline.Rounded)?.roundRect?.topLeftCornerRadius?.x ?: 0f
            gloss?.update(size.width, size.height, radius, look.shine)
            onDrawBehind {
                if (solid) {
                    drawRect(fill)
                    drawRect(GlassNoise.brush, alpha = 0.6f)
                }
                if (tint.alpha > 0f) drawRect(tint)
                drawGloss(gloss, look.shine)
            }
        }
        .specularRim(shape, strength = look.shine, dark = look.dark)
}

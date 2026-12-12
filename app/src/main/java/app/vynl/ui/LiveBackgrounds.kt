package app.vynl.ui

import android.graphics.Matrix
import android.graphics.RuntimeShader
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.view.TextureView
import android.widget.ImageView
import androidx.annotation.OptIn
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import app.vynl.data.VideoSync
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.io.File
import kotlin.math.cos
import kotlin.math.sin

/**
 * Own video as background: muted, endless, trimmed to the chosen part, filling the screen (cropped).
 * Drawn on a TextureView so the glass bars on top can blur it.
 * [sync]: always running / pausing with the music (it slows down first) / starting over with every song.
 * Stops in the background and lets go of the player when it leaves the screen.
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoBackground(
    file: File,
    startMs: Long,
    endMs: Long,
    musicPlaying: Boolean,
    sync: VideoSync,
    songKey: String?,
    blur: Float,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val player = remember(file.path, file.lastModified(), startMs, endMs) {
        ExoPlayer.Builder(context).build().apply {
            volume = 0f
            repeatMode = Player.REPEAT_MODE_ONE
            val clip = MediaItem.ClippingConfiguration.Builder().setStartPositionMs(startMs)
                .apply { if (endMs > startMs) setEndPositionMs(endMs) }.build()
            setMediaItem(MediaItem.Builder().setUri(android.net.Uri.fromFile(file)).setClippingConfiguration(clip).build())
            prepare()
        }
    }
    val wantPlay = sync == VideoSync.LOOP || musicPlaying
    val want = rememberUpdatedState(wantPlay)
    // play / pause with the music: slows down to a fifth before it stands still
    LaunchedEffect(player, wantPlay) {
        if (wantPlay) { player.setPlaybackSpeed(1f); player.play() }
        else if (player.isPlaying) {
            player.setPlaybackSpeed(0.2f); delay(700); if (!want.value) player.pause()
        } else player.pause()
    }
    // a new song: the video starts again from the beginning of the chosen part
    LaunchedEffect(player, songKey, sync) { if (sync == VideoSync.SONG && songKey != null) player.seekTo(0) }
    // app in the background: stop; away from the screen: free the player
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, player) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_PAUSE -> player.pause()
                Lifecycle.Event.ON_STOP -> player.stop()
                Lifecycle.Event.ON_START -> player.prepare()
                Lifecycle.Event.ON_RESUME -> if (want.value) player.play()
                else -> {}
            }
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs); player.release() }
    }
    val blurMod = if (blur > 0.01f && Build.VERSION.SDK_INT >= 31) Modifier.blur((blur * 28f).dp) else Modifier
    AndroidView(
        factory = { ctx ->
            TextureView(ctx).also { tv ->
                player.setVideoTextureView(tv)
                // fill the screen like "crop": scale the picture so no bars are left
                fun crop(v: VideoSize) {
                    val vw = tv.width.toFloat(); val vh = tv.height.toFloat()
                    if (v.width == 0 || v.height == 0 || vw == 0f || vh == 0f) return
                    val videoRatio = v.width * v.pixelWidthHeightRatio / v.height
                    val viewRatio = vw / vh
                    val m = Matrix()
                    if (videoRatio > viewRatio) m.setScale(videoRatio / viewRatio, 1f, vw / 2, vh / 2)
                    else m.setScale(1f, viewRatio / videoRatio, vw / 2, vh / 2)
                    tv.setTransform(m)
                }
                player.addListener(object : Player.Listener {
                    override fun onVideoSizeChanged(videoSize: VideoSize) = crop(videoSize)
                })
                tv.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> crop(player.videoSize) }
            }
        },
        modifier = modifier.fillMaxSize().then(blurMod),
    )
}

/** Own GIF as background (moves from Android 9 on, older ones show the first picture). */
@Composable
fun GifBackground(file: File, musicPlaying: Boolean, sync: VideoSync, blur: Float, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val drawable by produceState<Drawable?>(null, file.path, file.lastModified()) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                if (Build.VERSION.SDK_INT >= 28) android.graphics.ImageDecoder.decodeDrawable(android.graphics.ImageDecoder.createSource(file))
                else BitmapDrawable(context.resources, android.graphics.BitmapFactory.decodeFile(file.path))
            }.getOrNull()
        }
    }
    val run = sync == VideoSync.LOOP || musicPlaying
    val owner = LocalLifecycleOwner.current
    val runState = rememberUpdatedState(run)
    DisposableEffect(owner, drawable) {
        val obs = LifecycleEventObserver { _, e ->
            val a = drawable
            if (Build.VERSION.SDK_INT >= 28 && a is AnimatedImageDrawable) when (e) {
                Lifecycle.Event.ON_PAUSE -> a.stop()
                Lifecycle.Event.ON_RESUME -> if (runState.value) a.start()
                else -> {}
            }
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs); val a = drawable; if (Build.VERSION.SDK_INT >= 28 && a is AnimatedImageDrawable) a.stop() }
    }
    val blurMod = if (blur > 0.01f && Build.VERSION.SDK_INT >= 31) Modifier.blur((blur * 28f).dp) else Modifier
    AndroidView(
        factory = { ImageView(it).apply { scaleType = ImageView.ScaleType.CENTER_CROP } },
        update = { iv ->
            val d = drawable
            if (iv.drawable !== d) iv.setImageDrawable(d)
            if (Build.VERSION.SDK_INT >= 28 && d is AnimatedImageDrawable) { if (run) d.start() else d.stop() }
        },
        modifier = modifier.fillMaxSize().then(blurMod),
    )
}

/** Darker overall and darker edges, so record and lyrics stay readable on a busy video. */
@Composable
fun BackdropShade(dim: Float, vignette: Float, modifier: Modifier = Modifier) {
    if (dim <= 0.01f && vignette <= 0.01f) return
    Canvas(modifier.fillMaxSize()) {
        if (dim > 0.01f) drawRect(Color.Black.copy(alpha = dim.coerceIn(0f, 0.8f)))
        if (vignette > 0.01f) drawRect(
            Brush.radialGradient(
                0f to Color.Transparent, 0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = (0.85f * vignette).coerceIn(0f, 0.85f)),
                center = center, radius = size.maxDimension * 0.75f,
            ),
        )
    }
}

/**
 * "Farbfluss": soft colours from the cover flow slowly into each other, like a living gradient.
 * Android 13+: a small GPU shader; older devices: four big soft light blobs that wander.
 * Moves slower while the music is paused. Only repaints (about 30 times a second), never rebuilds.
 */
@Composable
fun MeshBackground(colors: List<Color>, musicPlaying: Boolean, modifier: Modifier = Modifier) {
    val cols = remember(colors) { (colors + listOf(Color(0xFF2A1B3D), Color(0xFF44318D), Color(0xFFE98074), Color(0xFF0B3D63))).take(4) }
    val time = remember { mutableFloatStateOf(0f) }
    val speed = rememberUpdatedState(if (musicPlaying) 1f else 0.18f)
    LaunchedEffect(Unit) {
        var last = 0L
        var lastDraw = 0L
        while (isActive) {
            withFrameNanos { t ->
                if (last != 0L) {
                    val dt = (t - last) / 1e9f
                    if (t - lastDraw > 33_000_000L) { time.floatValue += dt * speed.value; lastDraw = t; last = t }
                } else last = t
            }
        }
    }
    val shader = remember { if (Build.VERSION.SDK_INT >= 33) runCatching { MeshShader() }.getOrNull() else null }
    Canvas(modifier.fillMaxSize()) {
        val t = time.floatValue
        if (shader != null && Build.VERSION.SDK_INT >= 33 && drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
            drawRect(shader.brush(size.width, size.height, t, cols))
        } else {
            drawRect(cols[0])
            val m = size.maxDimension
            val pts = listOf(
                Offset(0.22f + 0.16f * sin(t * 0.31f), 0.25f + 0.13f * cos(t * 0.27f)),
                Offset(0.8f + 0.13f * cos(t * 0.23f), 0.22f + 0.16f * sin(t * 0.35f)),
                Offset(0.25f + 0.15f * cos(t * 0.29f), 0.8f + 0.12f * sin(t * 0.21f)),
                Offset(0.75f + 0.16f * sin(t * 0.19f), 0.76f + 0.13f * cos(t * 0.33f)),
            )
            pts.forEachIndexed { i, p ->
                val c = Offset(p.x * size.width, p.y * size.height)
                drawCircle(Brush.radialGradient(listOf(cols[(i + 1) % 4].copy(alpha = 0.85f), Color.Transparent), c, m * 0.62f), m * 0.62f, c)
            }
        }
    }
}

@RequiresApi(33)
private class MeshShader {
    private val shader = RuntimeShader(SRC)
    private val brush = ShaderBrush(shader)
    fun brush(w: Float, h: Float, t: Float, c: List<Color>): ShaderBrush {
        shader.setFloatUniform("size", w, h)
        shader.setFloatUniform("t", t)
        c.forEachIndexed { i, col -> shader.setColorUniform("c$i", col.toArgb()) }
        return brush
    }

    companion object {
        // inverse-distance blend of four wandering colour points, with a gentle swirl and fine grain (no banding)
        private const val SRC = """
            uniform float2 size;
            uniform float t;
            layout(color) uniform half4 c0;
            layout(color) uniform half4 c1;
            layout(color) uniform half4 c2;
            layout(color) uniform half4 c3;
            half4 main(float2 p) {
                float2 uv = p / size;
                float2 a = float2(size.x / size.y, 1.0);
                uv += 0.05 * float2(sin(uv.y * 5.0 + t * 0.4), cos(uv.x * 4.0 - t * 0.33));
                float2 p0 = float2(0.22 + 0.16 * sin(t * 0.31), 0.25 + 0.13 * cos(t * 0.27));
                float2 p1 = float2(0.80 + 0.13 * cos(t * 0.23), 0.22 + 0.16 * sin(t * 0.35));
                float2 p2 = float2(0.25 + 0.15 * cos(t * 0.29), 0.80 + 0.12 * sin(t * 0.21));
                float2 p3 = float2(0.75 + 0.16 * sin(t * 0.19), 0.76 + 0.13 * cos(t * 0.33));
                float w0 = 1.0 / (0.015 + pow(length((uv - p0) * a), 2.2));
                float w1 = 1.0 / (0.015 + pow(length((uv - p1) * a), 2.2));
                float w2 = 1.0 / (0.015 + pow(length((uv - p2) * a), 2.2));
                float w3 = 1.0 / (0.015 + pow(length((uv - p3) * a), 2.2));
                half3 c = (c0.rgb * w0 + c1.rgb * w1 + c2.rgb * w2 + c3.rgb * w3) / (w0 + w1 + w2 + w3);
                float n = fract(sin(dot(p, float2(12.9898, 78.233))) * 43758.5453);
                return half4(c + (n - 0.5) / 128.0, 1.0);
            }
        """
    }
}

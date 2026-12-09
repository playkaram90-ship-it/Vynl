package app.vynl.ui

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.vynl.data.CoverCache
import app.vynl.data.StatsStore
import app.vynl.music.MediaHub
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign

data class CrateRecord(val title: String, val artist: String) {
    val key get() = StatsStore.songKey(title, artist)
}

/** Full-screen record crate: flip through your songs as 3D sleeves, tap one to pull the record out and play it. */
@Composable
fun CrateDialog(onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val context = LocalContext.current
        val stats by StatsStore.stats.collectAsStateWithLifecycle()
        val player by MediaHub.state.collectAsStateWithLifecycle()
        val version by CoverCache.version.collectAsStateWithLifecycle()
        val now = player.track
        val records = remember(stats.songs.size, now?.key) {
            val list = mutableListOf<CrateRecord>()
            if (now != null) list += CrateRecord(now.title, now.artist)
            stats.recentSongs(60).forEach { s ->
                val r = CrateRecord(s.title, s.artist)
                if (list.none { it.key == r.key }) list += r
            }
            list
        }
        var searchOpen by remember { mutableStateOf(false) }
        if (searchOpen) PlaySongDialog { searchOpen = false }
        CrateContent(
            records = records,
            loader = { r -> if (now != null && r.key == StatsStore.songKey(now.title, now.artist)) now.art ?: CoverCache.load(r.title, r.artist) else CoverCache.load(r.title, r.artist) },
            reloadKey = version,
            onClose = onDismiss,
            onSearch = { searchOpen = true },
            onPlay = { r -> MediaHub.playFromSearch(context, "${r.artist} ${r.title}".trim()) },
        )
    }
}

/** One sleeve's projected position on screen, for drawing and hit-testing. */
private class SleeveQuad(val index: Int, val pts: FloatArray, val dim: Float, val focus: Boolean) {
    fun contains(x: Float, y: Float): Boolean {
        val minX = minOf(pts[0], pts[6]); val maxX = maxOf(pts[2], pts[4])
        val minY = minOf(pts[1], pts[3]); val maxY = maxOf(pts[5], pts[7])
        return x in minX..maxX && y in minY..maxY
    }
}

/**
 * Projects a square sleeve of [size] centered at ([cx],[cy]) that is turned [deg] degrees around its vertical axis.
 * Returns corners TL, TR, BR, BL. Real perspective: the edge that comes towards you gets taller.
 */
private fun project(cx: Float, cy: Float, size: Float, deg: Float, camera: Float): FloatArray {
    val h = size / 2f
    val rad = Math.toRadians(deg.toDouble())
    val cos = kotlin.math.cos(rad).toFloat()
    val sin = kotlin.math.sin(rad).toFloat()
    val out = FloatArray(8)
    val xs = floatArrayOf(-h, h, h, -h)
    val ys = floatArrayOf(-h, -h, h, h)
    for (k in 0 until 4) {
        val z = -xs[k] * sin
        val f = camera / (camera + z)
        out[k * 2] = cx + xs[k] * cos * f
        out[k * 2 + 1] = cy + ys[k] * f
    }
    return out
}

@Composable
fun CrateContent(
    records: List<CrateRecord>,
    loader: (CrateRecord) -> Bitmap?,
    onClose: () -> Unit,
    onSearch: () -> Unit,
    onPlay: (CrateRecord) -> String,
    reloadKey: Int = 0,
    startIndex: Int = 0,
    pulledPreview: Float = 0f,
) {
    val sleeves = remember { mutableStateMapOf<String, Bitmap>() }
    val discs = remember { mutableStateMapOf<String, Bitmap>() }
    LaunchedEffect(records, reloadKey) {
        records.forEach { r ->
            if (sleeves[r.key] == null || reloadKey > 0) {
                val (sl, ds) = withContext(Dispatchers.Default) {
                    val art = withContext(Dispatchers.IO) { loader(r) }
                    renderSleeve(art, r) to renderRecord(art, r)
                }
                sleeves[r.key] = sl; discs[r.key] = ds
            }
        }
    }
    val scope = rememberCoroutineScope()
    val pos = remember { Animatable(startIndex.toFloat()) }
    val pull = remember { Animatable(pulledPreview) }
    var info by remember { mutableStateOf<String?>(null) }
    val n = records.size
    val focused = pos.value.roundToInt().coerceIn(0, (n - 1).coerceAtLeast(0))

    fun goTo(i: Int) = scope.launch {
        pull.animateTo(0f, tween(200))
        pos.animateTo(i.toFloat(), spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessLow))
    }
    fun play(i: Int) = scope.launch {
        val r = records.getOrNull(i) ?: return@launch
        pull.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 110f))
        info = onPlay(r)
        delay(1500)
        onClose()
    }

    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF2A1F19), Color(0xFF140F0C), Color(0xFF070505))))
            .drawWithContent {
                val c = Offset(size.width / 2, size.height * 0.16f)
                val rr = size.minDimension * 0.9f
                drawCircle(Brush.radialGradient(listOf(Color(0x44FFC891), Color.Transparent), center = c, radius = rr), rr, c)
                drawContent()
            },
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wPx = constraints.maxWidth.toFloat()
            val hPx = constraints.maxHeight.toFloat()
            val portrait = wPx < hPx
            val s = if (portrait) wPx * 0.58f else min(wPx * 0.36f, hPx * 0.5f)
            val centerY = if (portrait) hPx * 0.42f else hPx * 0.44f
            val crateTop = centerY + s * 0.26f
            val crateH = s * 0.32f
            val step = s * 0.42f
            val camera = s * 2.6f
            val density = LocalDensity.current

            if (n == 0) {
                Column(Modifier.align(Alignment.Center).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Deine Plattenkiste ist noch leer", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("Hör ein paar Songs – jedes Cover landet hier als Platte.", color = Color.White.copy(alpha = 0.7f), textAlign = TextAlign.Center)
                    TextButton(onClick = onSearch) { Text("Song suchen") }
                }
            } else {
                // compute every visible sleeve's 3D quad, far ones first
                val p0 = pos.value
                val quads = (0 until n).filter { abs(it - p0) < 8f }.sortedByDescending { abs(it - p0) }.map { i ->
                    val d = i - p0
                    val a = d.coerceIn(-1f, 1f)
                    val ad = abs(d)
                    val x = if (ad <= 1f) d * s * 0.62f else sign(d) * (s * 0.62f + (ad - 1f) * s * 0.15f)
                    val lift = (1f - abs(a)) * s * 0.09f
                    val sc = 1f - 0.14f * abs(a)
                    val focus = i == focused && ad < 0.5f
                    val shift = if (focus) -s * 0.2f * pull.value else 0f
                    val dim = (abs(a) * 0.38f + (ad - 1f).coerceIn(0f, 5f) * 0.07f).coerceAtMost(0.75f)
                    SleeveQuad(i, project(wPx / 2 + x + shift, centerY - lift, s * sc, a * 62f, camera), dim, focus)
                }

                Canvas(
                    Modifier.fillMaxSize()
                        .pointerInput(n) {
                            val tracker = VelocityTracker()
                            detectHorizontalDragGestures(
                                onDragStart = { tracker.resetTracking(); if (pull.value > 0f) scope.launch { pull.animateTo(0f, tween(180)) } },
                                onDragEnd = {
                                    val v = tracker.calculateVelocity().x
                                    val target = (pos.value - v / step * 0.3f).roundToInt().coerceIn(0, n - 1)
                                    scope.launch { pos.animateTo(target.toFloat(), spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessLow), initialVelocity = -v / step) }
                                },
                            ) { change, dx ->
                                tracker.addPosition(change.uptimeMillis, change.position)
                                scope.launch { pos.snapTo((pos.value - dx / step).coerceIn(-0.45f, n - 1 + 0.45f)) }
                            }
                        }
                        .pointerInput(n, quads.size) {
                            detectTapGestures { o ->
                                val hit = quads.asReversed().firstOrNull { it.contains(o.x, o.y) } ?: return@detectTapGestures
                                if (hit.focus && abs(pos.value - hit.index) < 0.2f) play(hit.index) else goTo(hit.index)
                            }
                        },
                ) {
                    val nc = drawContext.canvas.nativeCanvas
                    val m = android.graphics.Matrix()
                    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
                    val shadow = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.BLACK; alpha = 120
                        maskFilter = android.graphics.BlurMaskFilter(s * 0.03f, android.graphics.BlurMaskFilter.Blur.NORMAL)
                    }
                    val dimPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                    quads.forEach { q ->
                        val rec = records[q.index]
                        val path = android.graphics.Path().apply {
                            moveTo(q.pts[0], q.pts[1]); lineTo(q.pts[2], q.pts[3]); lineTo(q.pts[4], q.pts[5]); lineTo(q.pts[6], q.pts[7]); close()
                        }
                        // the record sliding out behind the focused sleeve
                        if (q.focus && pull.value > 0.001f) {
                            discs[rec.key]?.let { disc ->
                                val cx = (q.pts[0] + q.pts[2]) / 2 + s * 0.62f * pull.value
                                val cy = (q.pts[1] + q.pts[7]) / 2 - s * 0.02f
                                nc.save()
                                nc.rotate(pull.value * 150f, cx, cy)
                                val dr = s * 0.48f
                                nc.drawBitmap(disc, null, android.graphics.RectF(cx - dr, cy - dr, cx + dr, cy + dr), paint)
                                nc.restore()
                            }
                        }
                        nc.save(); nc.translate(s * 0.02f, s * 0.035f); nc.drawPath(path, shadow); nc.restore()
                        val bmp = sleeves[rec.key]
                        if (bmp != null) {
                            val w = bmp.width.toFloat(); val h = bmp.height.toFloat()
                            m.setPolyToPoly(floatArrayOf(0f, 0f, w, 0f, w, h, 0f, h), 0, q.pts, 0, 4)
                            nc.drawBitmap(bmp, m, paint)
                        } else {
                            dimPaint.color = android.graphics.Color.rgb(60, 48, 40); dimPaint.alpha = 255
                            nc.drawPath(path, dimPaint)
                        }
                        if (q.dim > 0.01f) {
                            dimPaint.color = android.graphics.Color.BLACK; dimPaint.alpha = (q.dim * 255).toInt()
                            nc.drawPath(path, dimPaint)
                        }
                    }
                    drawCrate(crateTop, crateH, s)
                }

                // title of the focused record, under the crate
                val cur = records[focused]
                Column(
                    Modifier.fillMaxWidth().offset { IntOffset(0, (crateTop + crateH + with(density) { 18.dp.toPx() }).roundToInt()) }.padding(horizontal = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AnimatedContent(cur, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) }, label = "crateTitle") { r ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(r.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                            Text(r.artist, color = Color(0xFFE8C9A8), fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                        }
                    }
                    Text(
                        info ?: "${focused + 1} / $n  ·  Wischen zum Blättern · Hülle antippen zum Abspielen",
                        color = if (info != null) Color(0xFFFFB86B) else Color.White.copy(alpha = 0.5f),
                        fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp), textAlign = TextAlign.Center,
                    )
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Plattenkiste", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text("Deine zuletzt gehörten Songs", color = Color.White.copy(alpha = 0.55f), fontSize = 13.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = onSearch, modifier = Modifier.glass(GlassColors(true), androidx.compose.foundation.shape.CircleShape)) {
                    Icon(Icons.Rounded.Search, "Song suchen", tint = Color.White)
                }
                IconButton(onClick = onClose, modifier = Modifier.glass(GlassColors(true), androidx.compose.foundation.shape.CircleShape)) {
                    Icon(Icons.Rounded.Close, "Schließen", tint = Color.White)
                }
            }
        }
    }
}

private const val SLEEVE_PX = 420

/** Pre-renders a cardboard sleeve: cover (or a generated one), gloss, wear ring, edge. */
private fun renderSleeve(art: Bitmap?, rec: CrateRecord): Bitmap {
    val n = SLEEVE_PX
    val b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(b)
    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
    val nf = n.toFloat()
    val clip = android.graphics.Path().apply { addRoundRect(0f, 0f, nf, nf, nf * 0.012f, nf * 0.012f, android.graphics.Path.Direction.CW) }
    c.clipPath(clip)
    if (art != null && !art.isRecycled) {
        val src = min(art.width, art.height)
        val sx = (art.width - src) / 2; val sy = (art.height - src) / 2
        c.drawBitmap(art, android.graphics.Rect(sx, sy, sx + src, sy + src), android.graphics.RectF(0f, 0f, nf, nf), p)
    } else {
        val hue = ((rec.key.hashCode() and 0x7FFFFFFF) % 360).toFloat()
        val c1 = android.graphics.Color.HSVToColor(floatArrayOf(hue, 0.55f, 0.8f))
        val c2 = android.graphics.Color.HSVToColor(floatArrayOf((hue + 40f) % 360f, 0.7f, 0.3f))
        p.shader = android.graphics.LinearGradient(0f, 0f, nf, nf, c1, c2, android.graphics.Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, nf, nf, p); p.shader = null
        p.color = android.graphics.Color.BLACK; p.alpha = 70
        c.drawCircle(nf * 0.6f, nf * 0.42f, nf * 0.33f, p)
        p.color = c1; p.alpha = 255
        c.drawCircle(nf * 0.6f, nf * 0.42f, nf * 0.11f, p)
        val tp = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE; textSize = nf * 0.08f
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        }
        c.drawText(android.text.TextUtils.ellipsize(rec.title, tp, nf * 0.86f, android.text.TextUtils.TruncateAt.END).toString(), nf * 0.07f, nf * 0.86f, tp)
        tp.textSize = nf * 0.05f; tp.alpha = 200; tp.typeface = android.graphics.Typeface.DEFAULT
        c.drawText(android.text.TextUtils.ellipsize(rec.artist, tp, nf * 0.86f, android.text.TextUtils.TruncateAt.END).toString(), nf * 0.07f, nf * 0.93f, tp)
    }
    // gloss + bottom shade
    p.shader = android.graphics.LinearGradient(0f, 0f, nf, nf, intArrayOf(0x30FFFFFF, 0x00FFFFFF, 0x10FFFFFF), floatArrayOf(0f, 0.55f, 1f), android.graphics.Shader.TileMode.CLAMP)
    c.drawRect(0f, 0f, nf, nf, p)
    p.shader = android.graphics.LinearGradient(0f, nf * 0.5f, 0f, nf, 0x00000000, 0x30000000, android.graphics.Shader.TileMode.CLAMP)
    c.drawRect(0f, 0f, nf, nf, p); p.shader = null
    // ring wear from the record inside
    p.style = android.graphics.Paint.Style.STROKE; p.strokeWidth = nf * 0.012f; p.color = 0x0EFFFFFF
    c.drawCircle(nf / 2, nf / 2, nf * 0.46f, p)
    p.strokeWidth = 2f; p.color = 0x40FFFFFF
    c.drawRoundRect(1f, 1f, nf - 1f, nf - 1f, nf * 0.012f, nf * 0.012f, p)
    return b
}

/** Pre-renders the black record that slides out of the sleeve, with the cover as label. */
private fun renderRecord(art: Bitmap?, rec: CrateRecord): Bitmap {
    val n = SLEEVE_PX
    val b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(b)
    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
    val cx = n / 2f
    val r = n * 0.49f
    p.shader = android.graphics.RadialGradient(cx, cx, r, 0xFF1E1E20.toInt(), 0xFF09090A.toInt(), android.graphics.Shader.TileMode.CLAMP)
    c.drawCircle(cx, cx, r, p); p.shader = null
    p.style = android.graphics.Paint.Style.STROKE; p.strokeWidth = 1f
    var g = r * 0.96f; var k = 0
    while (g > r * 0.37f) {
        p.color = if (k % 7 == 0) 0x14FFFFFF else 0x07FFFFFF
        c.drawCircle(cx, cx, g, p); g -= r * 0.02f; k++
    }
    p.style = android.graphics.Paint.Style.FILL
    p.shader = android.graphics.SweepGradient(cx, cx,
        intArrayOf(0x00FFFFFF, 0x2AFFFFFF, 0x00FFFFFF, 0x00FFFFFF, 0x1CFFFFFF, 0x00FFFFFF, 0x00FFFFFF),
        floatArrayOf(0f, 0.08f, 0.16f, 0.5f, 0.58f, 0.66f, 1f))
    c.drawCircle(cx, cx, r, p); p.shader = null
    val lr = r * 0.34f
    c.save()
    c.clipPath(android.graphics.Path().apply { addCircle(cx, cx, lr, android.graphics.Path.Direction.CW) })
    if (art != null && !art.isRecycled) {
        val src = min(art.width, art.height)
        val sx = (art.width - src) / 2; val sy = (art.height - src) / 2
        c.drawBitmap(art, android.graphics.Rect(sx, sy, sx + src, sy + src), android.graphics.RectF(cx - lr, cx - lr, cx + lr, cx + lr), p)
    } else {
        p.color = android.graphics.Color.HSVToColor(floatArrayOf(((rec.key.hashCode() and 0x7FFFFFFF) % 360).toFloat(), 0.5f, 0.85f))
        c.drawCircle(cx, cx, lr, p)
    }
    c.restore()
    p.color = 0xFFDADADA.toInt(); c.drawCircle(cx, cx, r * 0.025f, p)
    return b
}

private fun DrawScope.drawCrate(top: Float, h: Float, s: Float) {
    val w = size.width
    val left = w * 0.04f
    val right = w * 0.96f
    val cw = right - left
    // shadow onto the sleeves
    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)), startY = top - s * 0.12f, endY = top), topLeft = Offset(left, top - s * 0.12f), size = Size(cw, s * 0.12f))
    val wood = Brush.verticalGradient(listOf(Color(0xFF8A5A34), Color(0xFF6A4123), Color(0xFF4A2C17)), startY = top, endY = top + h)
    drawRoundRect(wood, topLeft = Offset(left, top), size = Size(cw, h), cornerRadius = CornerRadius(s * 0.03f))
    // planks + grain
    val plank = h / 2f
    for (k in 1 until 2) drawLine(Color.Black.copy(alpha = 0.35f), Offset(left, top + plank * k), Offset(right, top + plank * k), strokeWidth = 2.5f)
    val rnd = java.util.Random(7)
    repeat(26) {
        val y = top + rnd.nextFloat() * h
        val x0 = left + rnd.nextFloat() * cw * 0.7f
        drawLine(Color.Black.copy(alpha = 0.08f + rnd.nextFloat() * 0.08f), Offset(x0, y), Offset(x0 + cw * (0.15f + rnd.nextFloat() * 0.3f), y + (rnd.nextFloat() - 0.5f) * 4f), strokeWidth = 1.4f)
    }
    // top edge highlight
    drawLine(Color(0x66FFD7A8), Offset(left + 6f, top + 2f), Offset(right - 6f, top + 2f), strokeWidth = 3f)
    // hand hole
    val hw = s * 0.42f
    val hh = s * 0.075f
    drawRoundRect(Color(0xFF1A0F08), topLeft = Offset(w / 2 - hw / 2, top + h * 0.2f), size = Size(hw, hh), cornerRadius = CornerRadius(hh / 2))
    drawRoundRect(Color(0x33FFD7A8), topLeft = Offset(w / 2 - hw / 2, top + h * 0.2f + hh * 0.75f), size = Size(hw, hh * 0.25f), cornerRadius = CornerRadius(hh / 2))
    // stencil text
    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x55F3D3AE; textSize = s * 0.07f; textAlign = android.graphics.Paint.Align.CENTER; letterSpacing = 0.4f
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD)
    }
    drawContext.canvas.nativeCanvas.drawText("VYNL · RECORDS", w / 2, top + h * 0.78f, p)
    // floor below
    drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent), startY = top + h, endY = top + h + s * 0.2f), topLeft = Offset(0f, top + h), size = Size(w, s * 0.2f))
}

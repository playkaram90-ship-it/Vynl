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
import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.testTag
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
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
        var shelfOpen by remember { mutableStateOf(false) }
        if (shelfOpen) ShelfDialog { shelfOpen = false }
        CrateContent(
            records = records,
            loader = { r -> if (now != null && r.key == StatsStore.songKey(now.title, now.artist)) now.art ?: CoverCache.load(r.title, r.artist) else CoverCache.load(r.title, r.artist) },
            reloadKey = version,
            onClose = onDismiss,
            onSearch = { searchOpen = true },
            onShelf = { shelfOpen = true },
            onPlay = { r -> MediaHub.playFromSearch(context, "${r.artist} ${r.title}".trim(), r.title, r.artist) },
            onQueue = { r -> if (app.vynl.music.SongQueue.add(r.title, r.artist)) "Auf der Warteliste ✓ – kommt nach diesem Song" else "Steht schon auf der Warteliste" },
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
 * Projects a square sleeve of [size] standing on [bottomY], centered at [cx], that is turned [deg] degrees around its vertical axis.
 * Returns corners TL, TR, BR, BL. Real perspective: the edge that comes towards you gets taller.
 */
private fun project(cx: Float, bottomY: Float, size: Float, deg: Float, camera: Float): FloatArray {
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
        out[k * 2 + 1] = bottomY + (ys[k] - h) * f // standing on the floor line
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
    onQueue: ((CrateRecord) -> String)? = null,
    onShelf: (() -> Unit)? = null,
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
            .background(Color(0xFF060606))
            .drawWithContent {
                val c = Offset(size.width / 2, size.height * 0.3f)
                val rr = size.maxDimension * 0.7f
                drawCircle(Brush.radialGradient(listOf(Color(0x22FFFFFF), Color.Transparent), center = c, radius = rr), rr, c)
                drawContent()
            },
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wPx = constraints.maxWidth.toFloat()
            val hPx = constraints.maxHeight.toFloat()
            val portrait = wPx < hPx
            // tall sleeves standing almost edge-on, like records in a bin
            val s = if (portrait) min(wPx * 0.6f, hPx * 0.36f) else hPx * 0.46f
            val floorY = if (portrait) hPx * 0.62f else hPx * 0.72f
            val step = s * 0.3f
            val camera = s * 2.4f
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
                val reach = if (portrait) 9f else 16f
                val quads = (0 until n).filter { abs(it - p0) < reach }.sortedByDescending { abs(it - p0) }.map { i ->
                    val d = i - p0
                    val a = d.coerceIn(-1f, 1f)
                    val ad = abs(d)
                    val near = if (portrait) 0.52f else 0.6f
                    val far = if (portrait) 0.075f else 0.11f
                    val x = if (ad <= 1f) d * s * near else sign(d) * (s * near + (ad - 1f) * s * far)
                    val sc = 1f - 0.06f * abs(a)
                    val focus = i == focused && ad < 0.5f
                    val shift = if (focus) -s * 0.22f * pull.value else 0f
                    val dim = (abs(a) * 0.25f + (ad - 1f).coerceIn(0f, 10f) * 0.05f).coerceAtMost(0.7f)
                    // keep every sleeve standing on the same floor line
                    val size = s * sc
                    SleeveQuad(i, project(wPx / 2 + x + shift, floorY, size, a * 74f, camera), dim, focus)
                }

                val quadsNow = androidx.compose.runtime.rememberUpdatedState(quads)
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
                        .pointerInput(n) {
                            detectTapGestures { o ->
                                // the sleeves move while you flip: always test against where they are now
                                val hit = quadsNow.value.asReversed().firstOrNull { it.contains(o.x, o.y) } ?: return@detectTapGestures
                                if (hit.focus && abs(pos.value - hit.index) < 0.2f) play(hit.index) else goTo(hit.index)
                            }
                        },
                ) {
                    val nc = drawContext.canvas.nativeCanvas
                    val m = android.graphics.Matrix()
                    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
                    val dimPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                    val edge = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { style = android.graphics.Paint.Style.STROKE; strokeWidth = 1.5f }
                    fun quadPath(pts: FloatArray) = android.graphics.Path().apply {
                        moveTo(pts[0], pts[1]); lineTo(pts[2], pts[3]); lineTo(pts[4], pts[5]); lineTo(pts[6], pts[7]); close()
                    }
                    fun drawSleeve(q: SleeveQuad, pts: FloatArray, flipped: Boolean, alpha: Int) {
                        val bmp = sleeves[records[q.index].key]
                        val path = quadPath(pts)
                        if (bmp != null) {
                            val w = bmp.width.toFloat(); val h = bmp.height.toFloat()
                            val src = if (flipped) floatArrayOf(0f, h, w, h, w, 0f, 0f, 0f) else floatArrayOf(0f, 0f, w, 0f, w, h, 0f, h)
                            m.setPolyToPoly(src, 0, pts, 0, 4)
                            paint.alpha = alpha
                            nc.drawBitmap(bmp, m, paint)
                            paint.alpha = 255
                        } else {
                            dimPaint.color = android.graphics.Color.rgb(40, 40, 44); dimPaint.alpha = alpha
                            nc.drawPath(path, dimPaint)
                        }
                        if (q.dim > 0.01f) {
                            dimPaint.color = android.graphics.Color.BLACK; dimPaint.alpha = (q.dim * alpha).toInt()
                            nc.drawPath(path, dimPaint)
                        }
                    }
                    fun mirror(p: FloatArray) = floatArrayOf(
                        p[6], p[7], p[4], p[5],
                        p[4], p[5] + (p[5] - p[3]), p[6], p[7] + (p[7] - p[1]),
                    )
                    fun drawDisc(q: SleeveQuad, reflect: Boolean) {
                        if (!q.focus || pull.value <= 0.001f) return
                        val disc = discs[records[q.index].key] ?: return
                        val dr = s * 0.47f
                        val cx = (q.pts[0] + q.pts[2]) / 2 + s * 0.6f * pull.value
                        val cy = floorY - dr - s * 0.015f
                        nc.save()
                        if (reflect) { nc.scale(1f, -1f, cx, floorY); paint.alpha = 70 }
                        nc.rotate(pull.value * 150f, cx, cy)
                        nc.drawBitmap(disc, null, android.graphics.RectF(cx - dr, cy - dr, cx + dr, cy + dr), paint)
                        nc.restore()
                        paint.alpha = 255
                    }

                    // 1) mirrored sleeves on the glossy floor
                    quads.forEach { q -> drawDisc(q, true); drawSleeve(q, mirror(q.pts), true, 80) }
                    // fade the reflection into the floor
                    val fadeH = s * 0.45f
                    drawRect(
                        Brush.verticalGradient(listOf(Color(0x66060606), Color(0xFF060606)), startY = floorY, endY = floorY + fadeH),
                        topLeft = Offset(0f, floorY), size = Size(size.width, size.height - floorY),
                    )
                    // 2) the sleeves themselves
                    quads.forEach { q ->
                        drawDisc(q, false)
                        drawSleeve(q, q.pts, false, 255)
                        // bright cardboard rim on the edge facing you
                        edge.color = android.graphics.Color.WHITE; edge.alpha = if (q.focus) 70 else 40
                        nc.drawPath(quadPath(q.pts), edge)
                    }
                    // soft floor line
                    drawLine(Color.White.copy(alpha = 0.06f), Offset(0f, floorY + 1f), Offset(size.width, floorY + 1f), strokeWidth = 1f)
                }

                // title of the focused record
                val cur = records[focused]
                Column(
                    Modifier.fillMaxWidth().offset { IntOffset(0, (floorY + s * 0.12f + with(density) { 8.dp.toPx() }).roundToInt()) }.padding(horizontal = 32.dp),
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
                    // big, clear buttons for the record in front
                    Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CrateButton(Icons.Rounded.PlayArrow, "Abspielen", strong = true, tag = "cratePlay") { play(focused) }
                        if (onQueue != null) CrateButton(Icons.AutoMirrored.Rounded.PlaylistAdd, "Warteliste", strong = false, tag = "crateQueue") {
                            records.getOrNull(focused)?.let { info = onQueue(it) }
                        }
                    }
                    val queue by app.vynl.music.SongQueue.items.collectAsStateWithLifecycle()
                    if (queue.isNotEmpty()) {
                        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Als Nächstes: " + queue.joinToString("  ·  ") { it.title }, color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            Text("  leeren", color = Color(0xFFFFB86B), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { app.vynl.music.SongQueue.clear() }.padding(6.dp))
                        }
                    }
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onShelf != null) Text("Regal", color = Color(0xFF1A110C), fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(50)).background(Color(0xFFFFD9A0))
                        .clickable(onClick = onShelf).testTag("openShelf").padding(horizontal = 14.dp, vertical = 10.dp))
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
internal fun renderSleeve(art: Bitmap?, rec: CrateRecord): Bitmap {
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
internal fun renderRecord(art: Bitmap?, rec: CrateRecord): Bitmap {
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
        p.color = android.graphics.Color.BLACK // opaque, so the label isn't drawn with the groove alpha
        c.drawBitmap(art, android.graphics.Rect(sx, sy, sx + src, sy + src), android.graphics.RectF(cx - lr, cx - lr, cx + lr, cx + lr), p)
    } else {
        p.color = android.graphics.Color.HSVToColor(floatArrayOf(((rec.key.hashCode() and 0x7FFFFFFF) % 360).toFloat(), 0.5f, 0.85f))
        c.drawCircle(cx, cx, lr, p)
    }
    c.restore()
    p.color = 0xFFDADADA.toInt(); c.drawCircle(cx, cx, r * 0.025f, p)
    return b
}

@Composable
private fun CrateButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, strong: Boolean, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
            .background(if (strong) Color.White else Color.White.copy(alpha = 0.12f))
            .clickable(onClick = onClick).testTag(tag)
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (strong) Color.Black else Color.White, modifier = Modifier.size(20.dp))
        Text(" $label", color = if (strong) Color.Black else Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

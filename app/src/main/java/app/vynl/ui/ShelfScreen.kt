package app.vynl.ui

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.vynl.data.Award
import app.vynl.data.CoverCache
import app.vynl.data.SongStat
import app.vynl.data.StatsStore
import app.vynl.music.MediaHub
import app.vynl.music.SongQueue
import app.vynl.render.ColorUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** How the shelf is ordered. */
enum class ShelfSort(val label: String) { TOP("Meistgehört"), ARTIST("Künstler"), COLOR("Farbe") }

/** One record on the shelf: the song, how often you heard it, and its cover once loaded. */
data class ShelfItem(val song: SongStat, val art: Bitmap? = null, val hue: Float = -1f, val light: Float = 0.5f) {
    val rec get() = CrateRecord(song.title, song.artist)
}

/**
 * Plattenregal: your favourite songs as records on wooden shelves, lit from above. Sort them by how much
 * you listened, by artist (each artist gets a little brass tag) or by colour (a rainbow across the shelves).
 * Tap one: it comes off the shelf, the record slides out of its sleeve and spins - play it or put it on the
 * Warteliste.
 */
@Composable
fun ShelfDialog(onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val stats by StatsStore.stats.collectAsStateWithLifecycle()
        val songs = remember(stats.songs.size) { stats.topSongs(60) }
        val covers = remember { mutableStateMapOf<String, ShelfItem>() }
        LaunchedEffect(songs) {
            songs.forEach { s ->
                val key = StatsStore.songKey(s.title, s.artist)
                if (covers[key] == null) {
                    covers[key] = withContext(Dispatchers.IO) {
                        val art = CoverCache.load(s.title, s.artist)
                        val dom = art?.let { ColorUtil.dominant(it) }
                        val hsv = FloatArray(3).also { if (dom != null) android.graphics.Color.colorToHSV(dom, it) }
                        ShelfItem(s, art, if (dom == null || hsv[1] < 0.12f) -1f else hsv[0], hsv[2])
                    }
                }
            }
        }
        val items = songs.map { s -> covers[StatsStore.songKey(s.title, s.artist)] ?: ShelfItem(s) }
        ShelfContent(items, onClose = onDismiss)
    }
}

@Composable
fun ShelfContent(items: List<ShelfItem>, onClose: () -> Unit, startSort: ShelfSort = ShelfSort.TOP, preview: Int = -1) {
    val context = LocalContext.current
    var sort by remember { mutableStateOf(startSort) }
    var open by remember { mutableStateOf<ShelfItem?>(items.getOrNull(preview)) }
    val sorted = remember(items, sort) {
        when (sort) {
            ShelfSort.TOP -> items
            ShelfSort.ARTIST -> items.sortedWith(compareBy({ it.song.artist.lowercase() }, { it.song.title.lowercase() }))
            // greys at the end, the rest as a rainbow, dark before light within a colour
            ShelfSort.COLOR -> items.sortedWith(compareBy({ if (it.hue < 0f) 1 else 0 }, { (it.hue + 20f) % 360f }, { it.light }))
        }
    }

    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF2B1D16), Color(0xFF1A110C), Color(0xFF120B08)))),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val perRow = when {
                maxWidth > 900.dp -> 7
                maxWidth > 600.dp -> 5
                else -> 3
            }
            // "Meistgehört": the top three get their own place of honour above the shelves
            val podium = if (sort == ShelfSort.TOP && sorted.size >= 3) sorted.take(3) else emptyList()
            val rows = sorted.drop(podium.size).chunked(perRow)
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 120.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(26.dp),
            ) {
                if (podium.isNotEmpty()) item { Podium(podium, maxWidth) { open = it } }
                items(rows) { row ->
                    Shelf(row, perRow, sort) { open = it }
                }
                if (items.isEmpty()) item {
                    Text("Noch leer – hör ein paar Songs, dann stehen sie hier.", color = Color.White.copy(alpha = 0.6f),
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(32.dp))
                }
            }
        }
        // soft spotlight from the ceiling
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.radialGradient(listOf(Color(0x33FFD9A0), Color.Transparent), center = Offset(size.width / 2, -size.height * 0.1f), radius = size.maxDimension * 0.8f))
        }

        // header: title, sort, close
        Column(
            Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xF0140D09), Color(0x00140D09))))
                .statusBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Plattenregal", color = Color(0xFFFFE9CC), fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
                    Text("${items.size} Lieblingsplatten · antippen zum Rausziehen", color = Color.White.copy(alpha = 0.5f), fontSize = 13.sp)
                }
                IconButton(onClick = onClose, modifier = Modifier.glass(GlassColors(true), CircleShape)) {
                    Icon(Icons.Rounded.Close, "Schließen", tint = Color.White)
                }
            }
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShelfSort.entries.forEach { s ->
                    val sel = s == sort
                    Text(
                        s.label, color = if (sel) Color(0xFF1A110C) else Color(0xFFFFE9CC), fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (sel) Color(0xFFFFD9A0) else Color.White.copy(alpha = 0.08f))
                            .clickable { sort = s }.testTag("shelfSort_${s.name}").padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }

        AnimatedVisibility(open != null, enter = fadeIn(tween(250)), exit = fadeOut(tween(250))) {
            val it = open ?: return@AnimatedVisibility
            PulledRecord(it, onClose = { open = null },
                onPlay = { MediaHub.playFromSearch(context, "${it.song.artist} ${it.song.title}".trim(), it.song.title, it.song.artist) },
                onQueue = { if (SongQueue.add(it.song.title, it.song.artist)) "Auf der Warteliste ✓" else "Steht schon drauf" })
        }
    }
}

/** One wooden shelf with its records standing on it, leaning a little like real ones. */
@Composable
private fun Shelf(row: List<ShelfItem>, perRow: Int, sort: ShelfSort, onOpen: (ShelfItem) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
            row.forEachIndexed { i, item ->
                val lean = when ((item.song.title.hashCode() and 7)) { 0 -> -3f; 1 -> 2.5f; else -> 0f }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    // artist sort: a brass tag above the first record of every artist
                    val tag = sort == ShelfSort.ARTIST && (i == 0 || row[i - 1].song.artist != item.song.artist)
                    Text(if (tag) item.song.artist.ifBlank { "Unbekannt" } else " ", color = Color(0xFF2A1A0C), fontSize = 10.sp,
                        fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 6.dp).then(if (tag) Modifier.clip(RoundedCornerShape(4.dp))
                            .background(Brush.verticalGradient(listOf(Color(0xFFE9C77B), Color(0xFFB58A3E)))).padding(horizontal = 6.dp, vertical = 2.dp) else Modifier))
                    Sleeve(item, Modifier.fillMaxWidth().aspectRatio(1f).graphicsLayer {
                        rotationZ = lean
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                    }.clickable { onOpen(item) }.testTag("shelf_${item.song.title}"))
                }
            }
            repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
        }
        // the plank: warm wood with grain, a bright front edge and a shadow below
        Canvas(Modifier.fillMaxWidth().height(22.dp)) {
            val h = size.height
            drawRect(Brush.verticalGradient(listOf(Color(0xFF8A5A33), Color(0xFF6B4226), Color(0xFF4A2C17)), endY = h * 0.7f), size = size.copy(height = h * 0.7f))
            for (k in 0 until 9) {
                val y = h * (0.08f + k * 0.07f)
                drawLine(Color(0x22000000), Offset(0f, y), Offset(size.width, y + (k % 3 - 1) * 2f), strokeWidth = 1f)
            }
            drawLine(Color(0x55FFE0B0), Offset(0f, 1f), Offset(size.width, 1f), strokeWidth = 2f)
            drawRect(Brush.verticalGradient(listOf(Color(0x99000000), Color.Transparent), startY = h * 0.7f, endY = h), topLeft = Offset(0f, h * 0.7f), size = size.copy(height = h * 0.3f))
        }
    }
}

@Composable
private fun Sleeve(item: ShelfItem, modifier: Modifier) {
    val bmp = remember(item.art, item.song.title) { renderSleeve(item.art, item.rec).asImageBitmap() }
    val award = Award.of(item.song.plays)
    Box(modifier) {
        Image(bmp, null, Modifier.fillMaxSize().shadow(if (award != null) 14.dp else 8.dp, RoundedCornerShape(3.dp),
            spotColor = award?.let { Color(it.colors[1]) } ?: Color.Black).clip(RoundedCornerShape(3.dp)))
        if (award != null) {
            AwardFrame(award, Modifier.fillMaxSize())
            AwardSeal(award, Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-8).dp))
        }
    }
}

/**
 * The shiny frame of an awarded sleeve: a metal rim in the award's colours; Platin and Diamant get a light
 * that glides across the sleeve now and then, Diamant also little twinkling sparks on the rim.
 */
@Composable
private fun AwardFrame(award: Award, modifier: Modifier) {
    val t = rememberInfiniteTransition(label = "award")
    val sweep by t.animateFloat(-0.6f, 1.6f, infiniteRepeatable(tween(if (award == Award.GOLD) 4200 else 2800, easing = LinearEasing)), label = "sweep")
    val tw by t.animateFloat(0f, (2 * Math.PI).toFloat(), infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "tw")
    val cols = award.colors.map { Color(it) }
    Canvas(modifier) {
        val w = size.width; val h = size.height
        val rim = w * 0.035f
        val metal = Brush.linearGradient(cols, start = Offset(0f, 0f), end = Offset(w, h))
        drawRoundRect(metal, topLeft = Offset(rim / 2, rim / 2), size = androidx.compose.ui.geometry.Size(w - rim, h - rim),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(rim), style = androidx.compose.ui.graphics.drawscope.Stroke(rim))
        // a thin inner line, like an engraved edge
        drawRoundRect(Color.Black.copy(alpha = 0.25f), topLeft = Offset(rim * 1.1f, rim * 1.1f), size = androidx.compose.ui.geometry.Size(w - rim * 2.2f, h - rim * 2.2f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(rim / 2), style = androidx.compose.ui.graphics.drawscope.Stroke(1.2f))
        // gliding light (gold only softly)
        val x = sweep * (w + h)
        val strength = if (award == Award.GOLD) 0.18f else 0.32f
        clipRect {
            drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = strength), Color.Transparent),
                start = Offset(x - w * 0.35f, 0f), end = Offset(x, h * 0.6f)))
        }
        if (award == Award.DIAMANT) {
            val spots = listOf(0.12f to 0f, 0.7f to 0f, 1f to 0.35f, 1f to 0.82f, 0.4f to 1f, 0f to 0.6f, 0f to 0.15f)
            spots.forEachIndexed { i, (fx, fy) ->
                val a = (0.5f + 0.5f * kotlin.math.sin(tw * 1.7f + i * 1.9f)).let { it * it }
                star(Offset(fx * w, fy * h), w * 0.06f * (0.6f + 0.4f * a), Color.White.copy(alpha = a))
            }
        }
    }
}

/** Four-pointed sparkle. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.star(c: Offset, r: Float, color: Color) {
    val p = androidx.compose.ui.graphics.Path().apply {
        moveTo(c.x, c.y - r); quadraticTo(c.x, c.y, c.x + r, c.y); quadraticTo(c.x, c.y, c.x, c.y + r)
        quadraticTo(c.x, c.y, c.x - r, c.y); quadraticTo(c.x, c.y, c.x, c.y - r); close()
    }
    drawPath(p, color)
}

/** Round medal in the corner, like the sticker on a real award record. */
@Composable
private fun AwardSeal(award: Award, modifier: Modifier) {
    val cols = award.colors.map { Color(it) }
    Box(
        modifier.size(38.dp).shadow(6.dp, CircleShape).clip(CircleShape)
            .background(Brush.radialGradient(listOf(cols[0], cols[1], cols[2])))
            .padding(3.dp).clip(CircleShape).background(Brush.linearGradient(listOf(cols[3], cols[1]))),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            when (award) { Award.GOLD -> "GOLD"; Award.PLATIN -> "PLATIN"; Award.DIAMANT -> "◆" },
            color = if (award == Award.GOLD) Color(0xFF4A3008) else Color(0xFF2A2F3A),
            fontSize = if (award == Award.DIAMANT) 16.sp else 7.5.sp, fontWeight = FontWeight.Black, letterSpacing = 0.3.sp,
        )
    }
}

/**
 * Place of honour for your three most played songs: #1 in the middle, a bit higher and bigger, #2 and #3
 * beside it; each under its own spotlight, on a dark velvet stand with a medal plaque.
 */
@Composable
private fun Podium(top: List<ShelfItem>, width: androidx.compose.ui.unit.Dp, onOpen: (ShelfItem) -> Unit) {
    val medals = listOf(Color(0xFFF2C14E), Color(0xFFD7DCE3), Color(0xFFD08A4E))
    val big = minOf(width * 0.34f, 240.dp)
    val small = big * 0.8f
    val t = rememberInfiniteTransition(label = "podium")
    val glow by t.animateFloat(0.75f, 1f, infiniteRepeatable(tween(2600), RepeatMode.Reverse), label = "glow")
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Deine Top 3", color = Color(0xFFFFE9CC), fontSize = 18.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
        Box(Modifier.fillMaxWidth().height(big + 70.dp)) {
            // three spotlights from above
            Canvas(Modifier.fillMaxSize()) {
                listOf(0.18f to 1, 0.5f to 0, 0.82f to 2).forEach { (fx, rank) ->
                    val cx = size.width * fx
                    val c = medals[rank]
                    val cone = androidx.compose.ui.graphics.Path().apply {
                        moveTo(cx - size.width * 0.03f, 0f); lineTo(cx + size.width * 0.03f, 0f)
                        lineTo(cx + size.width * 0.17f, size.height); lineTo(cx - size.width * 0.17f, size.height); close()
                    }
                    drawPath(cone, Brush.verticalGradient(listOf(c.copy(alpha = 0.22f * glow), Color.Transparent)))
                }
            }
            Row(Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
                listOf(1, 0, 2).forEach { rank ->
                    val item = top[rank]
                    val sz = if (rank == 0) big else small
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Sleeve(item, Modifier.size(sz).clickable { onOpen(item) }.testTag("podium_$rank"))
                        // velvet stand with a medal plaque
                        Box(
                            Modifier.padding(top = 8.dp).width(sz * 0.9f).height(if (rank == 0) 40.dp else 28.dp)
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(Brush.verticalGradient(listOf(Color(0xFF5A1730), Color(0xFF2E0B19)))),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("#${rank + 1}", color = Color(0xFF2A1A0C), fontSize = 13.sp, fontWeight = FontWeight.Black,
                                modifier = Modifier.clip(RoundedCornerShape(50))
                                    .background(Brush.verticalGradient(listOf(medals[rank], medals[rank].copy(red = medals[rank].red * 0.8f, green = medals[rank].green * 0.8f))))
                                    .padding(horizontal = 10.dp, vertical = 2.dp))
                        }
                    }
                }
            }
        }
    }
}

/** The record taken off the shelf: big sleeve, record slides out and turns; play or put on the Warteliste. */
@Composable
private fun PulledRecord(item: ShelfItem, onClose: () -> Unit, onPlay: () -> String, onQueue: () -> String) {
    val sleeve = remember(item) { renderSleeve(item.art, item.rec).asImageBitmap() }
    val disc = remember(item) { renderRecord(item.art, item.rec).asImageBitmap() }
    val slide = remember(item) { Animatable(0f) }
    LaunchedEffect(item) { slide.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessVeryLow)) }
    val spin by rememberInfiniteTransition(label = "spin").animateFloat(0f, 360f, infiniteRepeatable(tween(5000, easing = LinearEasing), RepeatMode.Restart), label = "a")
    var info by remember(item) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    Box(
        Modifier.fillMaxSize().background(Color(0xE6100A07))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClose() },
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().navigationBarsPadding()) {
            val portrait = maxHeight > maxWidth
            val s = if (portrait) maxWidth * 0.54f else maxHeight * 0.5f
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.width(s * 1.6f).height(s), contentAlignment = Alignment.CenterStart) {
                    // the record slides out to the right of its sleeve
                    val award = Award.of(item.song.plays)
                    Box(Modifier.size(s * 0.96f).offset(x = s * 0.02f + s * 0.58f * slide.value).align(Alignment.CenterStart).graphicsLayer { rotationZ = spin }) {
                        Image(disc, null, Modifier.fillMaxSize())
                        // award records are made of metal: the grooves shine in gold / platinum / diamond
                        if (award != null) Canvas(Modifier.fillMaxSize()) {
                            val cols = award.colors.map { Color(it).copy(alpha = 0.5f) }
                            val r = size.minDimension / 2
                            drawCircle(Brush.sweepGradient(cols + cols.first()), radius = r * 0.66f,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(r * 0.62f))
                        }
                    }
                    Image(sleeve, null, Modifier.size(s).shadow(18.dp, RoundedCornerShape(4.dp)).clip(RoundedCornerShape(4.dp)))
                }
                Text(item.song.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center, modifier = Modifier.padding(top = 20.dp, start = 24.dp, end = 24.dp))
                Text(item.song.artist, color = Color(0xFFE8C9A8), fontSize = 15.sp, maxLines = 1)
                val mins = item.song.ms / 60_000
                Award.of(item.song.plays)?.let { aw ->
                    Text("★ ${aw.label}", color = Color(aw.colors[1]), fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                }
                Text("${item.song.plays}× gehört" + (if (mins > 0) " · ${if (mins >= 60) "${mins / 60} Std ${mins % 60} Min" else "$mins Min"}" else ""),
                    color = Color.White.copy(alpha = 0.5f), fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                Row(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ShelfButton(Icons.Rounded.PlayArrow, "Abspielen", true, "shelfPlay") { info = onPlay(); scope.launch { kotlinx.coroutines.delay(1600); onClose() } }
                    ShelfButton(Icons.AutoMirrored.Rounded.PlaylistAdd, "Warteliste", false, "shelfQueue") { info = onQueue() }
                }
                Text(info ?: " ", color = Color(0xFFFFB86B), fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp))
            }
        }
    }
}

@Composable
private fun ShelfButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, strong: Boolean, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(if (strong) Color(0xFFFFD9A0) else Color.White.copy(alpha = 0.12f))
            .clickable(onClick = onClick).testTag(tag).padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (strong) Color(0xFF1A110C) else Color.White, modifier = Modifier.size(20.dp))
        Text(" $label", color = if (strong) Color(0xFF1A110C) else Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

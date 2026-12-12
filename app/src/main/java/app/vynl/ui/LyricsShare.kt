package app.vynl.ui

import android.graphics.Bitmap
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.vynl.data.LyricsFont
import app.vynl.data.VinylDesign
import app.vynl.ui.glass.GlassIconButton
import app.vynl.ui.glass.GlassLook
import app.vynl.ui.glass.pressable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * "Lyrics teilen" like on Spotify / YouTube Music: first tap the lines you want (1 to 7), then pick a look,
 * background, font and colour - the preview is the real picture - and send it to friends.
 */
@Composable
fun LyricsShareDialog(
    lines: List<String>,
    startLine: Int?,
    title: String,
    artist: String,
    art: Bitmap?,
    design: VinylDesign?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    var picked by remember { mutableStateOf(startLine?.takeIf { lines.getOrNull(it)?.isNotBlank() == true }?.let { setOf(it) } ?: emptySet()) }
    var step by remember { mutableStateOf(0) }
    val colors = remember(art) { LyricsCard.colorsOf(art) }
    var spec by remember {
        mutableStateOf(LyricsCard.lastStyle(context, LyricsCard.Spec(emptyList(), title, artist)))
    }
    val chosen = picked.sorted().map { lines[it] }
    val g = GlassColors(true)
    val look = GlassLook(dark = true)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(
            Modifier.fillMaxSize().testTag("lyricsShare")
                .background(Brush.verticalGradient(listOf(Color(colors.main).copy(alpha = 1f).let { lerpDark(it) }, Color(0xFF0C0C10)))),
        ) {
            AnimatedContent(step, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "step") { st ->
                if (st == 0) {
                    PickLines(lines, picked, g, look, onClose = onDismiss, onToggle = { i ->
                        picked = when {
                            i in picked -> picked - i
                            picked.size >= LyricsCard.MAX_LINES -> {
                                haptics.reject()
                                Toast.makeText(context, "Höchstens ${LyricsCard.MAX_LINES} Zeilen", Toast.LENGTH_SHORT).show()
                                picked
                            }
                            else -> picked + i
                        }
                    }, onNext = { step = 1 }, startLine = startLine)
                } else {
                    DesignCard(
                        spec.copy(lines = chosen), colors, art, design, g, look,
                        onChange = { spec = it },
                        onBack = { step = 0 },
                        onShare = { s -> LyricsCard.rememberStyle(context, s); LyricsCard.share(context, s, art, design) },
                        onSave = { s ->
                            LyricsCard.rememberStyle(context, s)
                            val ok = withContext(Dispatchers.Default) { LyricsCard.saveToGallery(context, s, art, design) }
                            Toast.makeText(context, if (ok) "In der Galerie gespeichert (Bilder/Vinyla)" else "Speichern ging nicht", Toast.LENGTH_SHORT).show()
                        },
                    )
                }
            }
        }
    }
}

private fun lerpDark(c: Color): Color = Color(c.red * 0.55f, c.green * 0.55f, c.blue * 0.55f)

@Composable
private fun TopBar(title: String, sub: String?, look: GlassLook, leading: @Composable () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        leading()
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            if (sub != null) Text(sub, color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
        }
        trailing()
    }
}

@Composable
private fun PickLines(
    lines: List<String>, picked: Set<Int>, g: GlassColors, look: GlassLook,
    onClose: () -> Unit, onToggle: (Int) -> Unit, onNext: () -> Unit, startLine: Int?,
) {
    val list = rememberLazyListState()
    LaunchedEffect(Unit) { if (startLine != null) list.scrollToItem((startLine - 2).coerceAtLeast(0)) }
    Column(Modifier.fillMaxSize()) {
        TopBar(
            "Zeilen auswählen", "Tippe 1 bis ${LyricsCard.MAX_LINES} Zeilen an", look,
            leading = { GlassIconButton(Icons.Rounded.Close, "Schließen", onClose, look = look, filled = true, size = 44.dp) },
            trailing = {
                Text("${picked.size} / ${LyricsCard.MAX_LINES}", color = Color.White.copy(alpha = 0.8f), fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.glass(g, RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 8.dp))
            },
        )
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
            itemsIndexed(lines) { i, line ->
                if (line.isBlank()) { Spacer(Modifier.height(14.dp)); return@itemsIndexed }
                val sel = i in picked
                val a by animateFloatAsState(if (sel) 1f else 0.48f, spring(stiffness = 600f), label = "a")
                Text(
                    line,
                    style = TextStyle(textDirection = TextDirection.Content, textAlign = if (isRtl(line)) TextAlign.Right else TextAlign.Left),
                    color = Color.White.copy(alpha = a),
                    fontSize = 22.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp).testTag("pick_$i")
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (sel) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                        .pressable({ onToggle(i) }, RoundedCornerShape(14.dp), label = "Zeile")
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
        Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp)) {
            BigButton("Weiter", enabled = picked.isNotEmpty(), modifier = Modifier.fillMaxWidth().testTag("pickNext"), onClick = onNext)
        }
    }
}

@Composable
private fun BigButton(text: String, enabled: Boolean = true, modifier: Modifier = Modifier, icon: androidx.compose.ui.graphics.vector.ImageVector? = null, light: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier.graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .then(if (enabled) Modifier.pressable(onClick, shape, label = text) else Modifier)
            .clip(shape).background(if (light) Color.White else Color.White.copy(alpha = 0.14f)).padding(vertical = 15.dp, horizontal = 20.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        val fg = if (light) Color(0xFF111114) else Color.White
        if (icon != null) { Icon(icon, null, Modifier.size(20.dp), tint = fg); Spacer(Modifier.width(8.dp)) }
        Text(text, color = fg, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
private fun DesignCard(
    spec: LyricsCard.Spec, colors: LyricsCard.Colors, art: Bitmap?, design: VinylDesign?, g: GlassColors, look: GlassLook,
    onChange: (LyricsCard.Spec) -> Unit, onBack: () -> Unit, onShare: suspend (LyricsCard.Spec) -> Unit, onSave: suspend (LyricsCard.Spec) -> Unit,
) {
    val context = LocalContext.current
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(spec, art) {
        delay(40) // quick slider moves draw only the last state
        preview = withContext(Dispatchers.Default) { LyricsCard.render(context, spec, art, design, 540, colors) }
    }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize()) {
        TopBar("Gestalten", "${spec.lines.size} ${if (spec.lines.size == 1) "Zeile" else "Zeilen"}", look,
            leading = { GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Zurück", onBack, look = look, filled = true, size = 44.dp) })
        Box(Modifier.fillMaxWidth().weight(1f).padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
            val bmp = preview
            Box(
                Modifier.fillMaxHeight().aspectRatio(9f / 16f).shadow(18.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp))
                    .background(Color.Black.copy(alpha = 0.3f)).testTag("cardPreview"),
            ) {
                if (bmp != null) Image(bmp.asImageBitmap(), "Vorschau", Modifier.fillMaxSize())
            }
        }
        Column(
            Modifier.fillMaxWidth().height(250.dp).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Segmented(LyricsCard.Look.values().map { it.label }, spec.look.ordinal, g) { onChange(spec.copy(look = LyricsCard.Look.values()[it])) }
            Label("Hintergrund")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Swatch(Brush.linearGradient(listOf(Color(colors.main), Color(colors.main))), spec.bg == LyricsCard.Backdrop.COVER, "Cover") { onChange(spec.copy(bg = LyricsCard.Backdrop.COVER)) }
                Swatch(Brush.linearGradient(listOf(Color(colors.main), Color(colors.second))), spec.bg == LyricsCard.Backdrop.GRADIENT, "Verlauf") { onChange(spec.copy(bg = LyricsCard.Backdrop.GRADIENT)) }
                if (art != null) Swatch(null, spec.bg == LyricsCard.Backdrop.BLUR, "Unscharf", art = art) { onChange(spec.copy(bg = LyricsCard.Backdrop.BLUR)) }
                Swatch(Brush.linearGradient(listOf(Color(0xFF121216), Color(0xFF121216))), spec.bg == LyricsCard.Backdrop.DARK, "Dunkel") { onChange(spec.copy(bg = LyricsCard.Backdrop.DARK)) }
                Swatch(Brush.linearGradient(listOf(Color(0xFFF5F1EA), Color(0xFFF5F1EA))), spec.bg == LyricsCard.Backdrop.LIGHT, "Hell") { onChange(spec.copy(bg = LyricsCard.Backdrop.LIGHT)) }
                LyricsCard.SWATCHES.forEach { c ->
                    Swatch(Brush.linearGradient(listOf(Color(c), Color(c))), spec.bg == LyricsCard.Backdrop.CUSTOM && spec.bgColor == c, "Farbe") { onChange(spec.copy(bg = LyricsCard.Backdrop.CUSTOM, bgColor = c)) }
                }
            }
            Label("Schrift")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LyricsFont.values().forEach { f ->
                    val spec0 = LyricsFontSpec.of(f)
                    val sel = spec.font == f
                    Column(
                        Modifier.clip(RoundedCornerShape(16.dp)).background(if (sel) Color.White else Color.White.copy(alpha = 0.1f))
                            .pressable({ onChange(spec.copy(font = f)) }, RoundedCornerShape(16.dp), label = f.label)
                            .testTag("font_${f.name}").height(64.dp).widthIn(min = 76.dp).padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        val fg = if (sel) Color(0xFF111114) else Color.White
                        Text("Aa", color = fg, fontFamily = spec0.latin, fontWeight = spec0.latinWeight, fontSize = 22.sp, lineHeight = 26.sp, maxLines = 1)
                        Text(f.label, color = fg.copy(alpha = 0.75f), fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1)
                    }
                }
            }
            Label("Textfarbe")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                InkSwatch("A", null, spec.ink == LyricsCard.Ink.AUTO) { onChange(spec.copy(ink = LyricsCard.Ink.AUTO)) }
                InkSwatch(null, Color.White, spec.ink == LyricsCard.Ink.WHITE) { onChange(spec.copy(ink = LyricsCard.Ink.WHITE)) }
                InkSwatch(null, Color(0xFF161616), spec.ink == LyricsCard.Ink.BLACK) { onChange(spec.copy(ink = LyricsCard.Ink.BLACK)) }
                InkSwatch(null, Color(colors.bright), spec.ink == LyricsCard.Ink.COVER) { onChange(spec.copy(ink = LyricsCard.Ink.COVER)) }
                LyricsCard.INKS.forEach { c ->
                    InkSwatch(null, Color(c), spec.ink == LyricsCard.Ink.CUSTOM && spec.inkColor == c) { onChange(spec.copy(ink = LyricsCard.Ink.CUSTOM, inkColor = c)) }
                }
            }
            SliderRow("Textgröße", "${(spec.size * 100).toInt()} %", g) { m ->
                GlassSlider(spec.size, { onChange(spec.copy(size = it)) }, 0.7f..1.35f, g, m)
            }
            Segmented(listOf("Text links", "Text mittig"), if (spec.center) 1 else 0, g) { onChange(spec.copy(center = it == 1)) }
            Segmented(listOf("Mit Song-Infos", "Nur Text"), if (spec.showSong) 0 else 1, g) { onChange(spec.copy(showSong = it == 0)) }
            Spacer(Modifier.height(6.dp))
        }
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (Build.VERSION.SDK_INT >= 29) {
                BigButton("Speichern", modifier = Modifier.weight(1f).testTag("cardSave"), icon = Icons.Rounded.Download, light = false) {
                    scope.launch { onSave(spec) }
                }
            }
            BigButton("Teilen", modifier = Modifier.weight(1.4f).testTag("cardShare"), icon = Icons.Rounded.Share) { scope.launch { onShare(spec) } }
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text.uppercase(), color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp,
        modifier = Modifier.padding(top = 4.dp))
}

@Composable
private fun Swatch(brush: Brush?, selected: Boolean, label: String, art: Bitmap? = null, onClick: () -> Unit) {
    val ring = if (selected) Color.White else Color.White.copy(alpha = 0.16f)
    Box(
        Modifier.size(46.dp).border(if (selected) 2.5.dp else 1.dp, ring, CircleShape).padding(if (selected) 5.dp else 2.dp)
            .clip(CircleShape).pressable(onClick, CircleShape, label = label)
            .then(if (brush != null) Modifier.background(brush) else Modifier),
    ) {
        if (art != null) Image(art.asImageBitmap(), label, Modifier.fillMaxSize().graphicsLayer { alpha = 0.85f }, contentScale = androidx.compose.ui.layout.ContentScale.Crop)
    }
}

@Composable
private fun InkSwatch(letter: String?, color: Color?, selected: Boolean, onClick: () -> Unit) {
    val ring = if (selected) Color.White else Color.White.copy(alpha = 0.16f)
    Box(
        Modifier.size(40.dp).border(if (selected) 2.5.dp else 1.dp, ring, CircleShape).padding(if (selected) 5.dp else 2.dp)
            .clip(CircleShape).background(color ?: Color.White.copy(alpha = 0.1f)).pressable(onClick, CircleShape, label = "Textfarbe"),
        contentAlignment = Alignment.Center,
    ) {
        if (letter != null) Text(letter, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

/** All lines of the current lyrics (synced or plain), for picking. */
fun lyricsLines(state: app.vynl.lyrics.LyricsState): List<String> = when (state) {
    is app.vynl.lyrics.LyricsState.Synced -> state.lines.map { it.text }
    is app.vynl.lyrics.LyricsState.Plain -> state.lines
    else -> emptyList()
}.let { l -> if (l.any { it.isNotBlank() }) l else emptyList() }

/** The share button: with lyrics it asks first - the record as a picture, or lyrics lines. */
@Composable
fun ShareMenuButton(hasLyrics: Boolean, onRecord: () -> Unit, onLyrics: () -> Unit, modifier: Modifier = Modifier, tint: Color = androidx.compose.material3.LocalContentColor.current) {
    var open by remember { mutableStateOf(false) }
    Box {
        androidx.compose.material3.IconButton(modifier = modifier.testTag("shareButton"), onClick = { if (hasLyrics) open = true else onRecord() }) {
            Icon(Icons.Rounded.Share, "Teilen", tint = tint)
        }
        androidx.compose.material3.DropdownMenu(open, { open = false }) {
            androidx.compose.material3.DropdownMenuItem(
                text = { Text("Lyrics teilen") },
                leadingIcon = { Icon(Icons.Rounded.FormatQuote, null) },
                onClick = { open = false; onLyrics() },
                modifier = Modifier.testTag("shareLyrics"),
            )
            androidx.compose.material3.DropdownMenuItem(
                text = { Text("Platte als Bild") },
                leadingIcon = { Icon(Icons.Rounded.Album, null) },
                onClick = { open = false; onRecord() },
            )
        }
    }
}

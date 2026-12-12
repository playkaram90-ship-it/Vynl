package app.vynl.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.AutoAwesome
import app.vynl.data.matchAll
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Refresh
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.vynl.data.CoverFrame
import app.vynl.data.Prefs
import app.vynl.data.Settings
import app.vynl.render.ColorUtil
import kotlin.math.roundToInt

/** Ready-made arrangements of record and cover. */
private enum class QuickLayout(val label: String, val apply: (Settings) -> Settings) {
    CLASSIC("Klassisch", { it.withDefaultLayout().copy(lyricsScale = it.lyricsScale, lyricsWidth = it.lyricsWidth) }),
    ON_TOP("Platte vorne", { it.copy(discOnTop = true, discOut = 0.55f, discScale = 1.05f, coverScale = 1f, coverTilt = 0f) }),
    TILTED("Schräg", { it.copy(discOnTop = false, discOut = 0.6f, discScale = 1f, coverScale = 1f, coverTilt = -6f) }),
    BIG("Große Platte", { it.copy(discOnTop = true, discOut = 0.62f, discScale = 1.32f, coverScale = 0.8f, coverTilt = 4f) }),
    // for the sofa: big record, big lyrics, big clock top right - readable from three metres away
    LIVING("Wohnzimmer", { it.copy(discOnTop = false, discOut = 0.7f, discScale = 1.12f, coverScale = 0.92f, coverTilt = 0f, lyricsWidth = 0.5f,
        lyricsScale = 1.3f, sceneX = 0f, sceneY = 0f, sceneZoom = 1f, showClock = true, clockPos = app.vynl.data.ClockPos.TOP_RIGHT, clockScale = 1.25f,
        clockDX = 0f, clockDY = 0f) }),
}

/**
 * Arrange the deco scene: record in front of or behind the cover, sizes, tilt, how far the record comes out,
 * a frame for the cover. While this panel is open the whole scene can be dragged with a finger.
 */
@Composable
fun LayoutPanel(settings: Settings, art: Bitmap?, g: GlassColors, lyricsBeside: Boolean, startTab: Int = 0, lyricsBelow: Boolean = false, onArrange: () -> Unit = {}, onInteract: () -> Unit) {
    fun set(f: (Settings) -> Settings) { onInteract(); Prefs.update(f) }
    var tab by androidx.compose.runtime.saveable.rememberSaveable(startTab) { androidx.compose.runtime.mutableIntStateOf(startTab) }
    Column(
        Modifier.panelWidth(350.dp).glass(g, RoundedCornerShape(26.dp)).blockParentGestures()
            .panelScroll().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Segmented(listOf("Anordnung", "Rahmen"), tab, g) { onInteract(); tab = it }
        if (tab == 0) {
        IconChip(Icons.Rounded.OpenWith, "Mit den Fingern anordnen & zoomen", true, g, Modifier.fillMaxWidth(), onArrange)
        IconChip(Icons.Rounded.Refresh, "Layout zurücksetzen", false, g, Modifier.fillMaxWidth()) { set { it.withDefaultLayout() } }
        QuickLayout.entries.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { q -> LayoutChip(q.label, false, g, Modifier.weight(1f)) { set(q.apply) } }
            }
        }
        Text("Titel & Interpret unter dem Cover", color = g.subtle, style = MaterialTheme.typography.labelMedium)
        Segmented(app.vynl.data.SongInfo.entries.map { it.label }, settings.songInfo.ordinal, g, Modifier.testTag("songInfoMode")) { i -> set { it.copy(songInfo = app.vynl.data.SongInfo.entries[i]) } }
        if (settings.songInfo == app.vynl.data.SongInfo.CUSTOM) SongTitleEditor(settings, art, g, onInteract)
        Segmented(listOf("Platte hinten", "Platte vorne"), if (settings.discOnTop) 1 else 0, g) { i -> set { it.copy(discOnTop = i == 1) } }

        SliderRow("Platte  ·  ${(settings.discScale * 100).roundToInt()} %", settings.discScale, 0.6f..1.45f, g) { v -> set { it.copy(discScale = v) } }
        SliderRow("Cover  ·  ${(settings.coverScale * 100).roundToInt()} %", settings.coverScale, 0.5f..1.3f, g) { v -> set { it.copy(coverScale = v) } }
        SliderRow("Cover schräg  ·  ${settings.coverTilt.roundToInt()}°", settings.coverTilt, -15f..15f, g) { v ->
            set { it.copy(coverTilt = if (kotlin.math.abs(v) < 0.8f) 0f else v) }
        }
        SliderRow("Platte raus  ·  ${(settings.discOut * 100).roundToInt()} %", settings.discOut, 0.25f..1f, g) { v -> set { it.copy(discOut = v) } }
        if (lyricsBeside) {
            Segmented(listOf("Lyrics rechts", "Lyrics links"), if (settings.lyricsLeft) 1 else 0, g) { i -> set { it.copy(lyricsLeft = i == 1) } }
            SliderRow("Platz für Lyrics  ·  ${(settings.lyricsWidth * 100).roundToInt()} %", settings.lyricsWidth, 0.3f..0.62f, g) { v -> set { it.copy(lyricsWidth = v) } }
        }
        if (lyricsBelow) {
            SliderRow("Platz für Lyrics  ·  ${(settings.lyricsHeight * 100).roundToInt()} %", settings.lyricsHeight, 0.3f..0.75f, g) { v -> set { it.copy(lyricsHeight = v) } }
        }

        }
        if (tab == 1) {
        Text("Rahmen fürs Cover", color = g.subtle, style = MaterialTheme.typography.labelMedium)
        CoverFrame.entries.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { f -> LayoutChip(f.label, settings.coverFrame == f, g, Modifier.weight(1f)) { set { it.copy(coverFrame = f) } } }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (settings.coverFrame != CoverFrame.NONE) AutoMatchSwitch(g)
        if (settings.coverFrame == CoverFrame.COLOR) {
            val suggestions = (ColorUtil.palette(art, 5) + listOf(0xFF1C1C1E, 0xFFF4F1EA, 0xFF8E1F33, 0xFF1D3F8F, 0xFF2E7D5B).map { it.toInt() }).distinct()
            ColorPickerPro(settings.frameColor, { c -> set { it.copy(frameColor = c, autoMatch = false) } }, suggestions, g)
            IconChip(Icons.Rounded.Colorize, "Rahmenfarbe vom Cover", false, g, Modifier.fillMaxWidth()) {
                val c = ColorUtil.palette(art, 3).firstOrNull()?.let { ColorUtil.darkTint(it, 0.35f) } ?: 0xFF2B2B2B.toInt()
                set { it.copy(frameColor = c, autoMatch = false) }
            }
        }
        LayoutChip("Ohne Rahmen", false, g, Modifier.fillMaxWidth()) { set { it.copy(coverFrame = CoverFrame.NONE) } }
        }
    }
}

@Composable
private fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, g: GlassColors, onChange: (Float) -> Unit) {
    val parts = label.split("  ·  ", limit = 2)
    SliderRow(parts[0], parts.getOrElse(1) { "" }, g) { m -> GlassSlider(value, onChange, range, g, m) }
}

@Composable
fun LayoutChip(label: String, sel: Boolean, g: GlassColors, modifier: Modifier, onClick: () -> Unit) = IconChip(null, label, sel, g, modifier, onClick)

/** A rounded button with an optional (Material) icon in front of the label. */
@Composable
fun IconChip(icon: androidx.compose.ui.graphics.vector.ImageVector?, label: String, sel: Boolean, g: GlassColors, modifier: Modifier, onClick: () -> Unit) {
    val tint = if (sel) (if (g.dark) Color.Black else Color.White) else g.content
    if (icon != null) {
        androidx.compose.foundation.layout.Row(
            modifier.clip(RoundedCornerShape(50)).background(if (sel) g.content else g.content.copy(alpha = 0.09f))
                .tap(onClick).padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            androidx.compose.material3.Icon(icon, null, androidx.compose.ui.Modifier.size(18.dp), tint = tint)
            // shrinks the words a little when the chip is narrow (phone, big system font) instead of cutting them off
            val st = MaterialTheme.typography.labelMedium
            var k by androidx.compose.runtime.remember(label) { androidx.compose.runtime.mutableFloatStateOf(1f) }
            Text(label, color = tint, style = st.copy(fontSize = st.fontSize * k), maxLines = 1, softWrap = false,
                onTextLayout = { if (it.hasVisualOverflow && k > 0.6f) k *= 0.9f },
                modifier = androidx.compose.ui.Modifier.padding(start = 6.dp))
        }
        return
    }
    Text(
        label,
        color = if (sel) (if (g.dark) Color.Black else Color.White) else g.content,
        style = MaterialTheme.typography.labelMedium,
        maxLines = 1,
        textAlign = TextAlign.Center,
        modifier = modifier.clip(RoundedCornerShape(50))
            .background(if (sel) g.content else g.content.copy(alpha = 0.09f))
            .tap(onClick).padding(horizontal = 6.dp, vertical = 12.dp),
    )
}

/**
 * "Alles passt sich an": one switch for lyrics, music light, clock and frame colours. They follow your
 * own photo when it is the background, otherwise the cover of the song - and change with every song.
 */
@Composable
fun AutoMatchSwitch(g: GlassColors, onInteract: () -> Unit = {}) {
    val s by Prefs.settings.collectAsStateWithLifecycle()
    val photo = s.bgMode == app.vynl.data.BgMode.PHOTO && app.vynl.data.PhotoBg.has()
    androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth().testTag("autoMatch")) {
        IconChip(Icons.Rounded.AutoAwesome, if (s.autoMatch) "Alles passt sich an  ·  An" else "Alles passt sich an  ·  Aus", s.autoMatch, g, Modifier.fillMaxWidth()) {
            onInteract()
            Prefs.update { if (it.autoMatch) it.copy(autoMatch = false) else it.matchAll() }
        }
        Text(
            when {
                !s.autoMatch -> "Aus: deine eigenen Farben bleiben, egal welches Lied läuft."
                photo && s.colorFromCover -> "Lyrics, Uhr, Licht und Rahmen nehmen die Farben aus dem Cover – dein Bild bleibt trotzdem im Hintergrund."
                photo -> "Lyrics, Uhr, Licht und Rahmen nehmen die Farben aus deinem Hintergrundbild."
                else -> "Lyrics, Uhr, Licht und Rahmen nehmen die Farben aus dem Cover – bei jedem Lied neu."
            },
            color = g.subtle, style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(start = 6.dp, top = 4.dp, bottom = 2.dp),
        )
        // gallery photo behind: choose where the colours come from - some covers just have the better colours
        if (photo && s.autoMatch) {
            Text("Farben von", color = g.subtle, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(start = 6.dp, top = 4.dp, bottom = 4.dp))
            Segmented(listOf("Hintergrundbild", "Cover"), if (s.colorFromCover) 1 else 0, g, Modifier.testTag("colorSource")) { i ->
                onInteract(); Prefs.update { it.copy(colorFromCover = i == 1) }
            }
        }
    }
}


/** "Eigene" song title: one colour or a gradient of two, font and size - with a live sample on top. */
@Composable
private fun SongTitleEditor(settings: app.vynl.data.Settings, art: android.graphics.Bitmap?, g: GlassColors, onInteract: () -> Unit) {
    fun set(f: (app.vynl.data.Settings) -> app.vynl.data.Settings) { onInteract(); app.vynl.data.Prefs.update(f) }
    var which by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
    androidx.compose.foundation.layout.Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(g.content.copy(alpha = 0.06f)).padding(12.dp).testTag("songTitleEditor"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // live sample
        androidx.compose.foundation.layout.Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = if (g.dark) 0.25f else 0.08f)).padding(10.dp),
        ) {
            val t = app.vynl.music.MediaHub.state.value.track
            SongTitleText(t?.title ?: "Liedname", t?.artist ?: "Künstler", settings, art, g.content, 18f)
        }
        Segmented(listOf("Eine Farbe", "Verlauf"), if (settings.songGradient) 1 else 0, g) { i -> set { it.copy(songGradient = i == 1) } }
        if (settings.songGradient) Segmented(listOf("Farbe 1", "Farbe 2"), which, g) { which = it } else which = 0
        val cur = if (which == 0) settings.songColorA else settings.songColorB
        val suggestions = (app.vynl.render.ColorUtil.palette(art, 4) + SongSwatches).distinct()
        ColorPickerPro(cur, { c -> set { if (which == 0) it.copy(songColorA = c) else it.copy(songColorB = c) } }, suggestions, g)
        Text("Schrift", color = g.subtle, style = MaterialTheme.typography.labelMedium)
        app.vynl.data.TitleFont.entries.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { f ->
                    val sel = settings.songFont == f
                    val spec = f.sample()
                    val tc = if (sel) (if (g.dark) Color.Black else Color.White) else g.content
                    androidx.compose.foundation.layout.Column(
                        Modifier.weight(1f).height(54.dp).clip(RoundedCornerShape(14.dp))
                            .background(if (sel) g.content else g.content.copy(alpha = 0.08f))
                            .tap { set { it.copy(songFont = f) } }.testTag("songFont_${f.name}"),
                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) {
                        Text("Aa", color = tc, maxLines = 1, style = androidx.compose.ui.text.TextStyle(fontFamily = spec?.latin, fontWeight = spec?.latinWeight ?: androidx.compose.ui.text.font.FontWeight.SemiBold, fontSize = 18.sp))
                        Text(f.label, color = tc, maxLines = 1, style = MaterialTheme.typography.labelSmall)
                    }
                }
                repeat(4 - row.size) { androidx.compose.foundation.layout.Spacer(Modifier.weight(1f)) }
            }
        }
        SliderRow("Größe  ·  ${(settings.songScale * 100).roundToInt()} %", settings.songScale, 0.7f..1.8f, g) { v -> set { it.copy(songScale = v) } }
    }
}

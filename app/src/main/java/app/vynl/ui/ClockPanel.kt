package app.vynl.ui

import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import android.Manifest
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.sp
import app.vynl.data.ClockEffect
import app.vynl.data.ClockFont
import app.vynl.data.ClockPos
import app.vynl.data.LyricsColorMode
import app.vynl.data.Prefs
import app.vynl.data.Settings
import app.vynl.data.Visualizer
import app.vynl.music.BeatHub
import app.vynl.music.SleepTimer
import app.vynl.render.ColorUtil
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

const val MIN_CLOCK = 0.2f
const val MAX_CLOCK = 2.2f

/** Clock on/off and where, its style (font, effect, colour) and the sleep timer. */
@Composable
fun ClockPanel(settings: Settings, art: Bitmap?, g: GlassColors, startTab: Int = 0, onInteract: () -> Unit) {
    fun set(f: (Settings) -> Settings) { onInteract(); Prefs.update(f) }
    var tab by androidx.compose.runtime.saveable.rememberSaveable(startTab) { androidx.compose.runtime.mutableIntStateOf(startTab) }
    val context = LocalContext.current
    Column(
        Modifier.panelWidth(360.dp).glass(g, RoundedCornerShape(26.dp)).blockParentGestures().panelScroll().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Segmented(listOf("Uhr", "Stil", "Schlaf-Timer"), tab, g) { onInteract(); tab = it }
        when (tab) {
            0 -> {
                Segmented(listOf("Uhr aus", "Uhr an"), if (settings.showClock) 1 else 0, g) { i -> set { it.copy(showClock = i == 1) } }
                // Nachtuhr: the screen goes dark, the clock grows into the middle
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(g.content.copy(alpha = 0.06f)).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Nachtuhr", color = g.content, style = MaterialTheme.typography.labelLarge)
                    Text("Schnell: zweimal auf die Uhr tippen. Wird dunkel, die Uhr wächst groß in die Mitte. Nachts noch dunkler, wandert ganz langsam, damit nichts einbrennt.",
                        color = g.subtle, style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconChip(androidx.compose.material.icons.Icons.Rounded.Bedtime, "Jetzt an", true, g, Modifier.weight(1f).testTag("standNow")) {
                            onInteract(); NightClock.show()
                        }
                        IconChip(androidx.compose.material.icons.Icons.Rounded.BatteryChargingFull, "Beim Laden", settings.standAuto, g, Modifier.weight(1.2f).testTag("standAuto")) {
                            set { it.copy(standAuto = !it.standAuto) }
                        }
                    }
                    if (settings.standAuto) Text("Kommt von selbst, wenn das Gerät lädt und 1½ Minuten niemand etwas antippt.", color = g.subtle, style = MaterialTheme.typography.labelSmall)
                }
                Label("Wo?", g)
                ClockPos.entries.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { p -> LayoutChip(p.label, settings.clockPos == p, g, Modifier.weight(1f)) { set { it.copy(showClock = true, clockPos = p, clockDX = 0f, clockDY = 0f) } } }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                Text("Uhr mit dem Finger verschieben – mit zwei Fingern kleiner oder größer ziehen", color = g.content, style = MaterialTheme.typography.labelLarge)
                Label("Größe  ·  ${(settings.clockScale * 100).roundToInt()} %", g)
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LayoutChip("  −  ", false, g, Modifier.width(52.dp)) { set { it.copy(clockScale = (it.clockScale - 0.05f).coerceAtLeast(MIN_CLOCK)) } }
                    GlassSlider(settings.clockScale, { v -> set { it.copy(clockScale = v) } }, MIN_CLOCK..MAX_CLOCK, g, Modifier.weight(1f))
                    LayoutChip("  +  ", false, g, Modifier.width(52.dp)) { set { it.copy(clockScale = (it.clockScale + 0.05f).coerceAtMost(MAX_CLOCK)) } }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LayoutChip(if (settings.clock24h) "17:05" else "5:05", true, g, Modifier.weight(1f)) { set { it.copy(clock24h = !it.clock24h) } }
                    LayoutChip("Sekunden", settings.clockSeconds, g, Modifier.weight(1f)) { set { it.copy(clockSeconds = !it.clockSeconds) } }
                    LayoutChip("Datum", settings.clockDate, g, Modifier.weight(1f)) { set { it.copy(clockDate = !it.clockDate) } }
                }
            }
            1 -> {
                Label("Bei jedem neuen Lied", g)
                Segmented(listOf("Mein Stil bleibt", "Passt sich an"), if (settings.clockAuto) 1 else 0, g) { i -> set { it.copy(clockAuto = i == 1, showClock = true) } }
                if (settings.clockAuto) Text("Schrift, Effekt und dunkle Farbtöne vom Cover wechseln mit jedem Lied. Größe und Platz bleiben.",
                    color = g.subtle, style = MaterialTheme.typography.bodySmall)
                Label("Schrift", g)
                ClockFont.entries.chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { f ->
                            val sel = settings.clockFont == f
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                                    .background(if (sel) g.content else g.content.copy(alpha = 0.09f))
                                    .tap { set { it.copy(showClock = true, clockFont = f) } }.padding(vertical = 8.dp),
                                horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                            ) {
                                val col = if (sel) (if (g.dark) Color.Black else Color.White) else g.content
                                Text("17:05", color = col, fontFamily = ClockFonts.family(f), fontWeight = ClockFonts.weight(f), fontSize = 19.sp, maxLines = 1)
                                Text(f.label, color = col.copy(alpha = 0.75f), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }
                }
                Label("Effekt", g)
                ClockEffect.entries.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { e -> LayoutChip(e.label, settings.clockEffect == e, g, Modifier.weight(1f)) { set { it.copy(showClock = true, clockEffect = e) } } }
                    }
                }
                Label("Farbe", g)
                AutoMatchSwitch(g)
                Segmented(app.vynl.data.ClockColor.entries.map { it.label }, settings.clockColorMode.ordinal, g) { i -> set { it.copy(clockColorMode = app.vynl.data.ClockColor.entries[i], autoMatch = it.autoMatch && i == 0) } }
                if (settings.clockColorMode == app.vynl.data.ClockColor.CUSTOM) {
                    val suggestions = (NeonColors + ColorUtil.palette(art, 4)).distinct()
                    ColorPickerPro(settings.clockColor, { c -> set { it.copy(clockColor = c) } }, suggestions, g)
                }
                IconChip(Icons.Rounded.Refresh, "Uhr zurücksetzen", false, g, Modifier.fillMaxWidth()) {
                    val d = Settings()
                    set { it.copy(clockFont = d.clockFont, clockEffect = d.clockEffect, clockColorMode = d.clockColorMode, clockScale = d.clockScale, clockPos = d.clockPos, clockDX = 0f, clockDY = 0f) }
                }
            }
            else -> {
                val end by SleepTimer.endAt.collectAsState()
                var now by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
                LaunchedEffect(end) { while (end != null) { now = android.os.SystemClock.elapsedRealtime(); delay(5_000) } }
                val status = when {
                    end == null -> "Aus"
                    end == SleepTimer.AFTER_SONG -> "Stoppt nach diesem Lied"
                    else -> "Stoppt in ${SleepTimer.minutesLeft(now)} Min."
                }
                // the cosy version: Schlaf-Modus - slower record, darker and warmer light, stars, soft fade-out
                val dream by SleepTimer.dream.collectAsState()
                androidx.compose.foundation.layout.Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFF2A1B3D).copy(alpha = 0.55f)).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("☾  Schlaf-Modus", color = Color(0xFFFFE7B0), style = MaterialTheme.typography.titleMedium)
                    Text(if (dream != null) "Läuft – noch ${SleepTimer.minutesLeft(now) ?: 0} Min. Die Platte wird langsamer, das Licht wärmer und dunkler, am Ende kommen Sterne und die Musik wird ganz sanft leiser."
                        else "Die Platte dreht sich immer langsamer, das Licht wird warm und dunkel, Sterne gehen auf – und die Musik schläft in den letzten Minuten sanft ein.",
                        color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(15, 30, 45, 60).forEach { m -> LayoutChip("$m", false, g, Modifier.weight(1f).testTag("dream$m")) { onInteract(); SleepTimer.startDream(context, m) } }
                    }
                }
                Text(status, color = g.content, style = MaterialTheme.typography.titleMedium)
                Text("Die Musik wird am Ende 30 Sekunden lang leiser und pausiert dann. Die Lautstärke ist danach wieder wie vorher.",
                    color = g.subtle, style = MaterialTheme.typography.bodySmall)
                listOf(15, 30, 45, 60, 90, 120).chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { m -> LayoutChip("$m Min.", false, g, Modifier.weight(1f)) { onInteract(); SleepTimer.start(context, m) } }
                    }
                }
                LayoutChip("Nach diesem Lied", end == SleepTimer.AFTER_SONG, g, Modifier.fillMaxWidth()) { onInteract(); SleepTimer.afterThisSong() }
                if (end != null) LayoutChip("Timer aus", false, g, Modifier.fillMaxWidth()) { onInteract(); SleepTimer.cancel() }
            }
        }
    }
}

/** Light that moves with the music, vintage dust, and a new look for every song. */
@Composable
fun EffectsPanel(settings: Settings, g: GlassColors, onInteract: () -> Unit) {
    fun set(f: (Settings) -> Settings) { onInteract(); Prefs.update(f) }
    val context = LocalContext.current
    val working by BeatHub.working.collectAsState()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        Prefs.update { it.copy(realBeat = ok) }
    }
    Column(
        Modifier.panelWidth(360.dp).glass(g, RoundedCornerShape(26.dp)).blockParentGestures().panelScroll().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Musik-Licht um die Platte", color = g.content, style = MaterialTheme.typography.labelLarge)
        Visualizer.entries.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { v -> LayoutChip(v.label, settings.visualizer == v, g, Modifier.weight(1f).testTag("viz_${v.name}")) { set { it.copy(visualizer = v) } } }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (settings.visualizer != Visualizer.OFF) {
            SliderRow("Stärke", "${(settings.vizStrength * 100).roundToInt()} %", g) { m -> GlassSlider(settings.vizStrength, { v -> set { it.copy(vizStrength = v) } }, 0.1f..1f, g, m) }
            Segmented(listOf("Sanft", "Echter Beat"), if (settings.realBeat) 1 else 0, g) { i ->
                onInteract()
                if (i == 0) Prefs.update { it.copy(realBeat = false) }
                else if (BeatHub.hasPermission(context)) Prefs.update { it.copy(realBeat = true) }
                else launcher.launch(Manifest.permission.RECORD_AUDIO)
            }
            Text(
                if (settings.realBeat) (if (working) "Das Licht folgt dem echten Beat. Android fragt dafür nach „Audio aufnehmen“ – Vinyla liest aber nur die Lautstärke, es wird nichts aufgenommen oder gespeichert."
                else "Echter Beat ist an, aber das Handy gibt gerade keine Musikdaten frei – dann pulsiert es sanft.")
                else "Sanft: ruhiges Pulsieren, ganz ohne Erlaubnis. „Echter Beat“ hört auf die Musik (fragt einmal nach Erlaubnis).",
                color = g.subtle, style = MaterialTheme.typography.bodySmall,
            )
        }
        if (settings.visualizer != Visualizer.OFF) {
            Label("Farbe vom Licht", g)
            Segmented(LyricsColorMode.entries.map { it.label }, settings.vizColorMode.ordinal, g) { i -> set { it.copy(vizColorMode = LyricsColorMode.entries[i], autoMatch = it.autoMatch && i == 0) } }
            if (settings.vizColorMode == LyricsColorMode.CUSTOM) {
                ColorPickerPro(settings.vizColor, { c -> set { it.copy(vizColor = c) } }, NeonColors, g)
            } else if (settings.vizColorMode == LyricsColorMode.AUTO) {
                AutoMatchSwitch(g)
            }
        }
        SliderRow("Vintage: Staub & Kratzer", "${(settings.dust * 100).roundToInt()} %", g) { m -> GlassSlider(settings.dust, { v -> set { it.copy(dust = if (v < 0.04f) 0f else v) } }, 0f..1f, g, m) }
        // light streak that follows the phone's tilt - a TV does not move
        if (!Tv.isTv(context)) {
            Text("Lichtreflex beim Neigen", color = g.content, style = MaterialTheme.typography.labelLarge)
            Segmented(listOf("Aus", "An"), if (settings.tiltSheen) 1 else 0, g) { i -> set { it.copy(tiltSheen = i == 1) } }
            Text("Ein weicher Lichtstreifen wandert über die Platte, wenn du das Handy kippst – wie Licht vom Fenster.",
                color = g.subtle, style = MaterialTheme.typography.bodySmall)
        }
        Text("Neuer Look bei jedem Lied", color = g.content, style = MaterialTheme.typography.labelLarge)
        Segmented(listOf("Aus", "An"), if (settings.autoLook) 1 else 0, g) { i -> set { it.copy(autoLook = i == 1) } }
        Text("Jedes Lied bekommt automatisch Platte, Hintergrund und Rahmen passend zum Cover – das gleiche Lied immer den gleichen Look.",
            color = g.subtle, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Start)
    }
}

@Composable
private fun Label(t: String, g: GlassColors) = Text(t, color = g.subtle, style = MaterialTheme.typography.labelMedium)

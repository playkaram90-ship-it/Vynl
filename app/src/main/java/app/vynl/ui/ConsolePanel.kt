package app.vynl.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.vynl.data.DecoConsole
import app.vynl.data.Prefs
import app.vynl.data.Settings
import kotlin.math.roundToInt

/** What each console mode does, in plain words. */
private fun describe(m: DecoConsole, tv: Boolean): String = when (m) {
    DecoConsole.CLASSIC -> if (tv) "OK auf der Fernbedienung zeigt alle Knöpfe, nach ein paar Sekunden gehen sie wieder weg."
        else "Einmal tippen zeigt alle Knöpfe, nach ein paar Sekunden gehen sie von selbst wieder weg."
    DecoConsole.PILL -> if (tv) "Unten bleibt eine kleine Leiste mit dem Lied. Nach 4 Sekunden wird sie fast durchsichtig. OK zeigt alle Knöpfe."
        else "Unten bleibt eine kleine Pille mit Play und dem Lied. Nach 4 Sekunden wird sie fast durchsichtig – antippen weckt sie."
    DecoConsole.FREE -> "Eine kleine Konsole schwebt, wo du willst: mit dem Finger hinziehen. In der Nähe vom Rand oder der Mitte rastet sie ein."
    DecoConsole.HIDDEN -> "Nichts zu sehen, nur Gesten: Doppeltipp in der Mitte = Play/Pause, Doppeltipp links/rechts = 5 s spulen, lange drücken = alle Knöpfe."
}

/** Studio tab "Konsole": how the buttons of the Deko-Modus show up. */
@Composable
fun ConsolePanel(settings: Settings, g: GlassColors, onInteract: () -> Unit) {
    fun set(f: (Settings) -> Settings) { onInteract(); Prefs.update(f) }
    val context = LocalContext.current
    val tv = remember { Tv.isTv(context) }
    // TV: no finger - "Frei" and "Unsichtbar" make no sense there
    val modes = DecoConsole.entries.filter { !tv || it.tv }
    val current = if (settings.decoConsole in modes) settings.decoConsole else DecoConsole.CLASSIC
    Column(
        Modifier.panelWidth(380.dp).glass(g, RoundedCornerShape(26.dp)).blockParentGestures().panelScroll().padding(14.dp).testTag("consolePanel"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Knöpfe im Deko-Modus", color = g.content, style = MaterialTheme.typography.labelLarge)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            modes.forEach { m ->
                LayoutChip(m.label, current == m, g, Modifier.weight(1f).testTag("console_${m.name}")) { set { it.copy(decoConsole = m) } }
            }
        }
        Text(describe(current, tv), color = g.subtle, style = MaterialTheme.typography.bodySmall)
        if (current != DecoConsole.HIDDEN) {
            SliderRow("Größe", "${(settings.consoleScale * 100).roundToInt()} %", g) { m ->
                GlassSlider(settings.consoleScale, { v -> set { it.copy(consoleScale = v) } }, 0.6f..1.3f, g, m)
            }
        }
        if (current == DecoConsole.PILL || current == DecoConsole.FREE) {
            SliderRow(if (current == DecoConsole.PILL) "Sichtbar" else "Im Ruhezustand", "${(settings.consoleAlpha * 100).roundToInt()} %", g) { m ->
                GlassSlider(settings.consoleAlpha, { v -> set { it.copy(consoleAlpha = v) } }, 0.35f..1f, g, m)
            }
        }
        if (current == DecoConsole.FREE) {
            LayoutChip("Position zurücksetzen", false, g, Modifier.fillMaxWidth()) { set { it.copy(consoleX = 0.5f, consoleY = 0.86f) } }
        }
    }
}

package app.vynl.ui

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.vynl.data.DesignStore
import app.vynl.data.LabelMode
import app.vynl.data.Prefs
import app.vynl.data.VinylDesign
import app.vynl.data.VinylStyle
import app.vynl.render.ColorUtil
import app.vynl.render.VinylRenderer
import java.util.UUID
import kotlin.random.Random

private enum class EditTab(val label: String) { VINYL("Vinyl"), LABEL("Label"), MUSTER("Muster") }

/** Classic quick colours next to the ones from the cover. */
private val QUICK = listOf(
    0xFF111111, 0xFFF2F2F2, 0xFFE53935, 0xFFFF7A1A, 0xFFFFC83D, 0xFF34C759,
    0xFF00C7BE, 0xFF0A84FF, 0xFF5E5CE6, 0xFFBF5AF2, 0xFFFF2D92, 0xFFC9A227,
).map { it.toInt() }

/**
 * Edit the record live while it spins: every change is visible at once on the big turntable.
 * Changes go into the design "Mein Vinyl" (based on what is playing now), and can be kept as a new design.
 */
@Composable
fun EditPanel(current: VinylDesign, art: Bitmap?, g: GlassColors, onInteract: () -> Unit) {
    var tab by remember { mutableStateOf(EditTab.VINYL) }
    var accent by remember { mutableIntStateOf(1) }
    var saved by remember { mutableStateOf(false) }
    val suggestions = remember(art) { (ColorUtil.palette(art, 5) + QUICK).distinct() }
    val base = remember(current, art) {
        if (current.id == DesignStore.LIVE_ID) current
        else VinylRenderer.resolve(current, art).copy(id = DesignStore.LIVE_ID, name = "Mein Vinyl", builtIn = false)
    }
    fun edit(f: (VinylDesign) -> VinylDesign) {
        onInteract()
        saved = false
        DesignStore.saveLive(f(base))
        if (Prefs.settings.value.selectedDesignId != DesignStore.LIVE_ID) Prefs.update { it.copy(selectedDesignId = DesignStore.LIVE_ID) }
    }

    Column(
        Modifier.width(340.dp).glass(g, RoundedCornerShape(26.dp)).blockParentGestures()
            .heightIn(max = 470.dp).verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Segmented(EditTab.entries.map { it.label }, tab.ordinal, g) { onInteract(); tab = EditTab.entries[it] }
        when (tab) {
            EditTab.VINYL -> {
                ColorPickerPro(base.baseColor, { c -> edit { d -> d.copy(baseColor = c, style = if (d.style == VinylStyle.CLASSIC) VinylStyle.COLOR else d.style) } }, suggestions, g)
                if (base.style.usesOpacity || base.style == VinylStyle.CLASSIC) {
                    Text("Durchsichtig  ·  ${((1f - base.opacity) * 100).toInt()} %", color = g.subtle, style = MaterialTheme.typography.labelMedium)
                    GlassSlider(1f - base.opacity, { v -> edit { d -> d.copy(opacity = 1f - v, style = if (d.style == VinylStyle.CLASSIC) VinylStyle.COLOR else d.style) } }, 0f..0.8f, g)
                }
            }
            EditTab.LABEL -> {
                Segmented(LabelMode.entries.map { it.label }, base.labelMode.ordinal, g) { i -> edit { it.copy(labelMode = LabelMode.entries[i]) } }
                if (base.labelMode != LabelMode.COVER) {
                    ColorPickerPro(base.labelColor, { c ->
                        edit { it.copy(labelColor = c, labelTextColor = if (ColorUtil.isLight(c)) 0xFF1A1A1A.toInt() else 0xFFF2F2F2.toInt(), labelMode = if (it.labelMode == LabelMode.COVER) LabelMode.COLOR else it.labelMode) }
                    }, suggestions, g)
                } else {
                    Text("Das Label zeigt das Albumcover. Wähle „Songtitel“ oder „Farbiges Label“ für eigene Farben.",
                        color = g.subtle, style = MaterialTheme.typography.bodySmall)
                }
            }
            EditTab.MUSTER -> {
                val styles = VinylStyle.entries.filter { !it.auto }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    styles.take(4).forEach { s -> StyleChip(s.label, base.style == s, g, Modifier.weight(1f)) { edit { it.copy(style = s) } } }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    styles.drop(4).forEach { s -> StyleChip(s.label, base.style == s, g, Modifier.weight(1f)) { edit { it.copy(style = s) } } }
                }
                if (base.style.usesAccents || base.style == VinylStyle.GALAXY) {
                    Segmented(listOf("Akzent 1", "Akzent 2"), accent - 1, g) { onInteract(); accent = it + 1 }
                    ColorPickerPro(if (accent == 1) base.accent1 else base.accent2, { c ->
                        edit { if (accent == 1) it.copy(accent1 = c) else it.copy(accent2 = c) }
                    }, suggestions, g)
                    StyleChip("🎲  Muster neu mischen", false, g, Modifier.fillMaxWidth()) { edit { it.copy(seed = Random.nextInt(1, 99999)) } }
                } else {
                    Text("Marmor, Splatter, Zweifarbig und Galaxie haben Akzentfarben.", color = g.subtle, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        StyleChip(if (saved) "✓  Gespeichert unter Designs" else "Als eigenes Design speichern", saved, g, Modifier.fillMaxWidth()) {
            onInteract()
            val n = DesignStore.designs.value.count { !it.builtIn && it.id != DesignStore.LIVE_ID } + 1
            val copy = base.copy(id = UUID.randomUUID().toString(), name = "Mein Vinyl $n")
            DesignStore.save(copy)
            Prefs.update { it.copy(selectedDesignId = copy.id) }
            saved = true
        }
    }
}

/** iOS-style segmented control. */
@Composable
fun Segmented(items: List<String>, selected: Int, g: GlassColors, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(g.content.copy(alpha = 0.08f)).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        items.forEachIndexed { i, label ->
            val sel = i == selected
            Text(
                label,
                color = g.content,
                fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.weight(1f)
                    .then(if (sel) Modifier.glass(GlassColors(g.dark).let { it }, RoundedCornerShape(50)) else Modifier.clip(RoundedCornerShape(50)))
                    .clickable { onSelect(i) }
                    .padding(vertical = 7.dp),
            )
        }
    }
}

@Composable
private fun StyleChip(label: String, sel: Boolean, g: GlassColors, modifier: Modifier, onClick: () -> Unit) {
    Text(
        label,
        color = if (sel) (if (g.dark) androidx.compose.ui.graphics.Color.Black else androidx.compose.ui.graphics.Color.White) else g.content,
        style = MaterialTheme.typography.labelMedium,
        maxLines = 1,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        modifier = modifier.clip(RoundedCornerShape(50))
            .background(if (sel) g.content else g.content.copy(alpha = 0.09f))
            .clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 8.dp),
    )
}

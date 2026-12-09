package app.vynl.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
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

private enum class EditTab(val label: String) { VINYL("Vinyl"), LABEL("Label"), MUSTER("Muster"), ART("Bild & Malen") }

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

    val context = androidx.compose.ui.platform.LocalContext.current
    var painting by remember { mutableStateOf(false) }
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) app.vynl.data.VinylAssets.importImage(context, uri)?.let { name -> edit { it.copy(image = name) } }
    }
    if (painting) VinylPaintDialog(base, art, onDone = { name -> painting = false; edit { it.copy(drawing = name) } }, onCancel = { painting = false })

    Column(
        Modifier.panelWidth(340.dp).glass(g, RoundedCornerShape(26.dp)).blockParentGestures()
            .panelScroll().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StyleChip("Farben zurücksetzen – passend zum Cover", false, g, Modifier.fillMaxWidth(), icon = Icons.Rounded.Refresh) {
            onInteract(); saved = false
            // back to the matching "Auto" record: colours follow every cover again
            Prefs.update { it.copy(selectedDesignId = app.vynl.data.Presets.autoFor(base)) }
            app.vynl.music.MediaHub.refresh()
        }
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
                if (base.labelMode != LabelMode.COVER && base.labelMode != LabelMode.BIG_COVER) {
                    ColorPickerPro(base.labelColor, { c ->
                        edit { it.copy(labelColor = c, labelTextColor = if (ColorUtil.isLight(c)) 0xFF1A1A1A.toInt() else 0xFFF2F2F2.toInt(), labelMode = if (it.labelMode == LabelMode.COVER || it.labelMode == LabelMode.BIG_COVER) LabelMode.COLOR else it.labelMode) }
                    }, suggestions, g)
                } else {
                    Text("Das Label zeigt das Albumcover. Wähle „Songtitel“ oder „Farbig“ für eigene Farben.",
                        color = g.subtle, style = MaterialTheme.typography.bodySmall)
                }
            }
            EditTab.ART -> {
                StyleChip(if (base.image == null) "Eigenes Bild auf die Platte" else "Anderes Bild", false, g, Modifier.fillMaxWidth(), icon = Icons.Rounded.AddPhotoAlternate) {
                    onInteract()
                    picker.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                if (base.image != null) {
                    Segmented(listOf("Ganze Platte", "Nur Label"), if (base.imageOnLabel) 1 else 0, g) { i -> edit { it.copy(imageOnLabel = i == 1) } }
                    if (!base.imageOnLabel) {
                        Text("Bild-Deckkraft  ·  ${(base.imageAlpha * 100).toInt()} %", color = g.subtle, style = MaterialTheme.typography.labelMedium)
                        GlassSlider(base.imageAlpha, { v -> edit { it.copy(imageAlpha = v) } }, 0.1f..1f, g)
                    }
                    StyleChip("Bild entfernen", false, g, Modifier.fillMaxWidth()) { edit { it.copy(image = null) } }
                }
                StyleChip(if (base.drawing == null) "Auf der Platte malen" else "Weiter malen", false, g, Modifier.fillMaxWidth(), icon = Icons.Rounded.Brush) { onInteract(); painting = true }
                if (base.drawing != null) StyleChip("Zeichnung entfernen", false, g, Modifier.fillMaxWidth()) { edit { it.copy(drawing = null) } }
                Text("Glitzer  ·  ${(base.glitter * 100).toInt()} %", color = g.subtle, style = MaterialTheme.typography.labelMedium)
                GlassSlider(base.glitter, { v -> edit { it.copy(glitter = if (v < 0.03f) 0f else v) } }, 0f..1f, g)
                Text("Holo-Schimmer (Regenbogen, dreht sich mit)  ·  ${(base.holo * 100).toInt()} %", color = g.subtle, style = MaterialTheme.typography.labelMedium)
                GlassSlider(base.holo, { v -> edit { it.copy(holo = if (v < 0.03f) 0f else v) } }, 0f..1f, g)
            }
            EditTab.MUSTER -> {
                val styles = VinylStyle.entries.filter { !it.auto }
                styles.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { s -> StyleChip(s.label, base.style == s, g, Modifier.weight(1f)) { edit { it.copy(style = s) } } }
                        repeat(3 - row.size) { androidx.compose.foundation.layout.Spacer(Modifier.weight(1f)) }
                    }
                }
                if (base.style.usesAccents || base.style == VinylStyle.GALAXY) {
                    Segmented(listOf("Akzent 1", "Akzent 2"), accent - 1, g) { onInteract(); accent = it + 1 }
                    ColorPickerPro(if (accent == 1) base.accent1 else base.accent2, { c ->
                        edit { if (accent == 1) it.copy(accent1 = c) else it.copy(accent2 = c) }
                    }, suggestions, g)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StyleChip("Farben vom Cover", false, g, Modifier.weight(1f), icon = Icons.Rounded.Colorize) {
                            val autoStyle = when (base.style) {
                                VinylStyle.FLORAL -> VinylStyle.AUTO_FLORAL
                                VinylStyle.SMOKE -> VinylStyle.AUTO_SMOKE
                                VinylStyle.SPLATTER -> VinylStyle.AUTO_SPLATTER
                                VinylStyle.SPLIT -> VinylStyle.AUTO_SPLIT
                                VinylStyle.GALAXY -> VinylStyle.AUTO_GALAXY
                                else -> VinylStyle.AUTO
                            }
                            val r = VinylRenderer.resolve(base.copy(style = autoStyle), art)
                            edit { it.copy(baseColor = r.baseColor, accent1 = r.accent1, accent2 = r.accent2) }
                        }
                        StyleChip("Neu mischen", false, g, Modifier.weight(1f), icon = Icons.Rounded.Shuffle) { edit { it.copy(seed = Random.nextInt(1, 99999)) } }
                    }
                    if (base.style == VinylStyle.FLORAL) {
                        Text("Gerade Zahl = Blüten, ungerade = Lilien – einfach neu mischen.", color = g.subtle, style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    Text("Marmor, Splatter, Zweifarbig, Galaxie, Blumen und Rauchglas haben Akzentfarben.", color = g.subtle, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        StyleChip(if (saved) "Gespeichert unter Designs" else "Als eigenes Design speichern", saved, g, Modifier.fillMaxWidth(), icon = if (saved) Icons.Rounded.Check else Icons.Rounded.BookmarkAdd) {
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
                    .tap { onSelect(i) }
                    .padding(vertical = 11.dp),
            )
        }
    }
}

@Composable
private fun StyleChip(label: String, sel: Boolean, g: GlassColors, modifier: Modifier, icon: androidx.compose.ui.graphics.vector.ImageVector? = null, onClick: () -> Unit) {
    if (icon != null) { IconChip(icon, label, sel, g, modifier, onClick); return }
    Text(
        label,
        color = if (sel) (if (g.dark) androidx.compose.ui.graphics.Color.Black else androidx.compose.ui.graphics.Color.White) else g.content,
        style = MaterialTheme.typography.labelMedium,
        maxLines = 1,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        modifier = modifier.clip(RoundedCornerShape(50))
            .background(if (sel) g.content else g.content.copy(alpha = 0.09f))
            .tap(onClick).padding(horizontal = 6.dp, vertical = 12.dp),
    )
}

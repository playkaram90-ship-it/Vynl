package app.vynl.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.vynl.data.DesignStore
import app.vynl.data.LabelMode
import app.vynl.data.Prefs
import app.vynl.data.VinylDesign
import app.vynl.data.VinylStyle
import app.vynl.music.MediaHub
import java.util.UUID
import kotlin.random.Random

@Composable
fun DesignScreen() {
    val designs by DesignStore.designs.collectAsStateWithLifecycle()
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val st by MediaHub.state.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<VinylDesign?>(null) }

    editing?.let { d ->
        DesignEditor(d, art = st.track?.art, onClose = { editing = null })
        return
    }

    Box(Modifier.fillMaxSize().statusBarsPadding()) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(160.dp),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.padding(bottom = 4.dp)) {
                    Text("Vinyl-Designs", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Tippe zum Auflegen. Eigene Designs kannst du bearbeiten – Vorlagen duplizieren.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(designs, key = { it.id }) { d ->
                val selected = d.id == settings.selectedDesignId
                Card(
                    onClick = { Prefs.update { it.copy(selectedDesignId = d.id) }; MediaHub.refresh() },
                    border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                ) {
                    Box {
                        DiscPreview(d, st.track?.art, Modifier.fillMaxWidth().padding(14.dp))
                        if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(8.dp).align(Alignment.TopEnd))
                    }
                    Row(Modifier.padding(start = 12.dp, end = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(d.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(d.style.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = {
                            editing = if (d.builtIn) d.copy(id = UUID.randomUUID().toString(), name = d.name + " (Kopie)", builtIn = false) else d
                        }) {
                            Icon(if (d.builtIn) Icons.Rounded.ContentCopy else Icons.Rounded.Edit, "Bearbeiten")
                        }
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { editing = VinylDesign(name = "Mein Vinyl", style = VinylStyle.SPLATTER, seed = Random.nextInt(1000)) },
            icon = { Icon(Icons.Rounded.Add, null) },
            text = { Text("Neues Design") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
}

@Composable
fun DiscPreview(design: VinylDesign, art: android.graphics.Bitmap?, modifier: Modifier = Modifier, label: String? = "Vorschau") {
    BoxWithConstraints(modifier.aspectRatio(1f)) {
        val px = constraints.maxWidth
        val img = rememberDisc(px, design, art, label)
        if (img != null) Image(img, null, Modifier.fillMaxSize())
        else Box(Modifier.fillMaxSize().clip(CircleShape).background(Color(0xFF1A1A1A)))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DesignEditor(initial: VinylDesign, art: android.graphics.Bitmap?, onClose: () -> Unit) {
    var d by remember { mutableStateOf(initial) }
    val exists = DesignStore.designs.value.any { it.id == initial.id }
    BackHandler(onBack = onClose)

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Rounded.ArrowBack, "Zurück") }
            Text("Design bearbeiten", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (exists) IconButton(onClick = { DesignStore.delete(d.id); onClose() }) { Icon(Icons.Rounded.Delete, "Löschen") }
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Turntable(d, art, "Vorschau", isPlaying = true, progress = 0.3f, rpm = 20f, showTonearm = false,
                modifier = Modifier.fillMaxWidth(0.75f).widthIn(max = 380.dp))
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(d.name, { d = d.copy(name = it.take(40)) }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())

            Section("Stil")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VinylStyle.entries.forEach { s ->
                    FilterChip(selected = d.style == s, onClick = { d = d.copy(style = s) }, label = { Text(s.label) })
                }
            }
            if (d.style.auto) {
                Text("Die Farben werden automatisch aus dem Albumcover des aktuellen Songs genommen.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            } else if (d.style != VinylStyle.PICTURE) {
                Section(if (d.style == VinylStyle.SPLIT) "Farbe links" else "Grundfarbe")
                ColorPicker(d.baseColor) { d = d.copy(baseColor = it) }
            } else {
                Text("Das Albumcover wird auf die ganze Platte gedruckt.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            }
            if (!d.style.auto && (d.style.usesAccents || d.style == VinylStyle.PICTURE)) {
                Section(if (d.style == VinylStyle.SPLIT) "Farbe rechts" else "Akzentfarbe 1")
                ColorPicker(d.accent1) { d = d.copy(accent1 = it) }
                Section(if (d.style == VinylStyle.SPLIT) "Naht" else "Akzentfarbe 2")
                ColorPicker(d.accent2) { d = d.copy(accent2 = it) }
            }
            if (d.style.usesOpacity) {
                Section("Transparenz des Vinyls")
                Slider(d.opacity, { d = d.copy(opacity = it) }, valueRange = 0.35f..1f)
            }
            if (d.style in setOf(VinylStyle.SPLATTER, VinylStyle.MARBLE, VinylStyle.GALAXY)) {
                OutlinedButton(onClick = { d = d.copy(seed = Random.nextInt(100000)) }, modifier = Modifier.padding(top = 8.dp)) {
                    Icon(Icons.Rounded.Casino, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Neues Muster würfeln")
                }
            }

            Section("Label in der Mitte")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                LabelMode.entries.forEach { m ->
                    FilterChip(selected = d.labelMode == m, onClick = { d = d.copy(labelMode = m) }, label = { Text(m.label) })
                }
            }
            if (d.labelMode == LabelMode.COLOR) {
                Section("Labelfarbe")
                ColorPicker(d.labelColor) { d = d.copy(labelColor = it) }
                Section("Schriftfarbe")
                ColorPicker(d.labelTextColor) { d = d.copy(labelTextColor = it) }
            }

            Row(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onClose, modifier = Modifier.weight(1f)) { Text("Abbrechen") }
                Button(onClick = {
                    DesignStore.save(d)
                    Prefs.update { it.copy(selectedDesignId = d.id) }
                    MediaHub.refresh()
                    onClose()
                }, modifier = Modifier.weight(1f)) { Text("Speichern & auflegen") }
            }
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 6.dp))
}

private val swatches = listOf(
    0xFF111111, 0xFF3A3A3A, 0xFFF5F5F5, 0xFFC8102E, 0xFFFF4F8B, 0xFFFF7A2F, 0xFFFFB547, 0xFFFFE14D,
    0xFF7ED957, 0xFF1DB954, 0xFF00897B, 0xFF2CE6FF, 0xFF1E88E5, 0xFF0B3D63, 0xFF5E35B1, 0xFF8E5CFF,
    0xFFD4A537, 0xFF6D4C41,
).map { it.toInt() }

@Composable
fun ColorPicker(color: Int, onChange: (Int) -> Unit) {
    val hsv = remember(color) { FloatArray(3).also { android.graphics.Color.colorToHSV(color, it) } }
    Column(Modifier.fillMaxWidth()) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(swatches) { s ->
                val sel = s == color
                Box(
                    Modifier.size(34.dp).clip(CircleShape).background(Color(s))
                        .border(if (sel) 3.dp else 1.dp, if (sel) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.2f), CircleShape)
                        .clickable { onChange(s) },
                )
            }
        }
        // hue slider with rainbow track
        Box(Modifier.fillMaxWidth().padding(top = 10.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.fillMaxWidth().height(10.dp).padding(horizontal = 10.dp).clip(RoundedCornerShape(5.dp))
                    .background(Brush.horizontalGradient((0..6).map { Color.hsv(it * 60f % 360f, 1f, 1f) })),
            )
            Slider(
                value = hsv[0], valueRange = 0f..359f,
                onValueChange = { h -> onChange(android.graphics.Color.HSVToColor(floatArrayOf(h, hsv[1].coerceAtLeast(0.35f), hsv[2].coerceAtLeast(0.35f)))) },
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Hell", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(40.dp))
            Slider(
                value = hsv[2], valueRange = 0.05f..1f, modifier = Modifier.weight(1f),
                onValueChange = { v -> onChange(android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], hsv[1], v))) },
            )
            Box(Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(Color(color)))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Sätt.", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(40.dp))
            Slider(
                value = hsv[1], valueRange = 0f..1f, modifier = Modifier.weight(1f).padding(end = 28.dp),
                onValueChange = { s -> onChange(android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], s, hsv[2]))) },
            )
        }
    }
}

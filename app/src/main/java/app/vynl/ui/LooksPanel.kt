package app.vynl.ui

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.vynl.data.DesignStore
import app.vynl.data.Look
import app.vynl.data.Looks
import app.vynl.render.VinylRenderer
import java.io.File

/**
 * "Looks": keep the current style under a name, put it back on with one tap, send it to friends
 * (code to paste or a .vinyla file with the own pictures) and take in looks from others.
 */
@Composable
fun LooksPanel(art: Bitmap?, g: GlassColors, onInteract: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { Looks.reload(context) }
    val looks by Looks.looks.collectAsStateWithLifecycle()
    var name by remember { mutableStateOf("") }
    var current by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf<String?>(null) }
    fun received(look: Look?) {
        if (look == null) { Toast.makeText(context, "Kein Vinyla-Stil gefunden", Toast.LENGTH_SHORT).show(); return }
        Looks.addReceived(context, look); Looks.apply(context, look); current = look.id
        Toast.makeText(context, "Stil „${look.name}“ übernommen", Toast.LENGTH_SHORT).show()
    }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) received(runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } }.getOrNull()?.let { Looks.decode(it) })
    }
    Column(
        Modifier.panelWidth(380.dp).glass(g, RoundedCornerShape(26.dp)).blockParentGestures().panelScroll().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // four finished moods, one tap each
        val vibeSettings by app.vynl.data.Prefs.settings.collectAsStateWithLifecycle()
        Text("Stimmungen", style = MaterialTheme.typography.titleSmall, color = g.content)
        VibeTiles(vibeSettings) { onInteract() }
        Text("Deine Stile", style = MaterialTheme.typography.titleSmall, color = g.content, modifier = Modifier.padding(top = 6.dp))
        Text("Platte, Farben, Lyrics, Uhr, Licht und Anordnung zusammen merken – und an Freunde schicken.", color = g.subtle, style = MaterialTheme.typography.labelMedium)
        // name + save
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).clip(RoundedCornerShape(50)).background(g.content.copy(alpha = 0.09f)).padding(horizontal = 14.dp, vertical = 11.dp)) {
                if (name.isEmpty()) Text("Name, z. B. Sonntagabend", color = g.subtle, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                BasicTextField(
                    name, { name = it.take(32); onInteract() }, singleLine = true,
                    textStyle = MaterialTheme.typography.labelLarge.copy(color = g.content), cursorBrush = SolidColor(g.content),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { save(context, name, looks.size) { current = it; name = "" } }),
                    modifier = Modifier.fillMaxWidth().testTag("lookName"),
                )
            }
            IconChip(Icons.Rounded.BookmarkAdd, "Speichern", true, g, Modifier.testTag("lookSave")) {
                onInteract(); save(context, name, looks.size) { current = it; name = "" }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconChip(Icons.Rounded.ContentPaste, "Code einfügen", false, g, Modifier.weight(1f).testTag("lookPaste")) {
                onInteract()
                val clip = (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip
                val text = clip?.let { c -> (0 until c.itemCount).joinToString("\n") { c.getItemAt(it).coerceToText(context).toString() } }.orEmpty()
                received(Looks.decode(text))
            }
            IconChip(Icons.Rounded.FileOpen, "Datei öffnen", false, g, Modifier.weight(1f)) { onInteract(); openFile.launch("*/*") }
        }
        if (looks.isEmpty()) Text(
            "Noch keine Stile. Gestalte alles so, wie es dir gefällt, gib ihm einen Namen und tipp auf Speichern.",
            color = g.subtle, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 8.dp),
        )
        looks.forEach { look ->
            LookRow(look, art, look.id == current, confirmDelete == look.id, g,
                onApply = { onInteract(); Looks.apply(context, look); current = look.id; confirmDelete = null },
                onShare = { onInteract(); share(context, look) },
                onDelete = {
                    onInteract()
                    if (confirmDelete == look.id) { Looks.delete(context, look.id); confirmDelete = null } else confirmDelete = look.id
                })
        }
    }
}

private fun save(context: Context, name: String, count: Int, done: (String) -> Unit) {
    val look = Looks.save(context, name.ifBlank { "Stil ${count + 1}" })
    Toast.makeText(context, "„${look.name}“ gespeichert", Toast.LENGTH_SHORT).show()
    done(look.id)
}

@Composable
private fun LookRow(look: Look, art: Bitmap?, active: Boolean, askDelete: Boolean, g: GlassColors, onApply: () -> Unit, onShare: () -> Unit, onDelete: () -> Unit) {
    // a little record in the look's design, so you recognise it at a glance
    val disc = remember(look.id, art) {
        val d = look.designOrNull() ?: DesignStore.find(look.settings.optJSONObject("design")?.optString("v") ?: "")
        runCatching { VinylRenderer.renderDisc(140, d, art) }.getOrNull()
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(if (active) g.content.copy(alpha = 0.18f) else g.content.copy(alpha = 0.06f))
            .tap(onApply).padding(8.dp).testTag("look_${look.name}"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (disc != null) Image(disc.asImageBitmap(), null, Modifier.size(52.dp).clip(CircleShape))
        else Box(Modifier.size(52.dp).clip(CircleShape).background(Color(0xFF151515)))
        Column(Modifier.weight(1f)) {
            Text(look.name, color = g.content, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (active) "Ist an  ·  ${look.summary()}" else look.summary(), color = g.subtle, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.size(40.dp).clip(CircleShape).tap(onShare).testTag("lookShare"), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Share, "Teilen", tint = g.content, modifier = Modifier.size(20.dp))
        }
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(if (askDelete) Color(0xFFE5484D) else Color.Transparent).tap(onDelete),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Delete, if (askDelete) "Wirklich löschen" else "Löschen", tint = if (askDelete) Color.White else g.subtle, modifier = Modifier.size(20.dp))
        }
    }
}

/** Sends a look: a .vinyla file (with the own pictures) and, if it is short enough for a chat, the code as text. */
private fun share(context: Context, look: Look) {
    runCatching {
        val full = Looks.encode(look, withPictures = true)
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val safe = look.name.replace(Regex("[^\\p{L}\\p{N} _-]"), "").trim().ifEmpty { "Stil" }
        val file = File(dir, "$safe.vinyla").apply { writeText(full) }
        val uri = FileProvider.getUriForFile(context, context.packageName + ".share", file)
        val code = if (full.length <= 12_000) full else Looks.encode(look, withPictures = false)
        val text = "Mein Vinyla-Stil „${look.name}“ 🎶\n" +
            "So geht's: Code kopieren → Vinyla → Gestalten → Stile → Code einfügen" +
            (if (code != full) " (die Bilder auf der Platte sind nur in der Datei)" else "") + "\n\n$code"
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, text)
            putExtra(Intent.EXTRA_SUBJECT, "Vinyla-Stil: ${look.name}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Stil teilen").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure { Toast.makeText(context, "Teilen hat nicht geklappt", Toast.LENGTH_SHORT).show() }
}

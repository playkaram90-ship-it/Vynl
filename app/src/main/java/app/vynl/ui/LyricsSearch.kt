package app.vynl.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.vynl.lyrics.LyricsRepo
import kotlinx.coroutines.launch

/** "Wrong or missing lyrics?" - search LRCLIB by hand and pick the right version for this song. */
@Composable
fun LyricsSearchDialog(title: String?, artist: String?, onDismiss: () -> Unit, durationMs: Long = 0) {
    var query by remember { mutableStateOf(LyricsRepo.suggestQuery(title, artist)) }
    var results by remember { mutableStateOf<List<LyricsRepo.Candidate>?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun run() {
        if (query.isBlank()) return
        busy = true
        scope.launch { results = LyricsRepo.search(query, title, artist, durationMs); busy = false }
    }
    LaunchedEffect(Unit) { run() }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Schließen") } },
        title = { Text("Lyrics suchen") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Tipp: Künstler + Songtitel, auch auf Arabisch. „passt“ = gleiche Länge wie dein Lied.", style = MaterialTheme.typography.bodySmall)
                val lyr by LyricsRepo.state.collectAsState()
                if (lyr is app.vynl.lyrics.LyricsState.Synced) {
                    var off by remember { mutableStateOf(LyricsRepo.offset) }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Timing", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        TextButton(onClick = { LyricsRepo.shift(-500); off = LyricsRepo.offset }) { Text("− früher") }
                        Text(String.format(java.util.Locale.GERMAN, "%+.1f s", off / 1000f), style = MaterialTheme.typography.labelMedium)
                        TextButton(onClick = { LyricsRepo.shift(500); off = LyricsRepo.offset }) { Text("später +") }
                    }
                }
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    trailingIcon = { IconButton(onClick = { run() }) { Icon(Icons.Rounded.Search, "Suchen") } },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { run() }),
                )
                Box(Modifier.fillMaxWidth().heightIn(min = 80.dp, max = 340.dp), contentAlignment = Alignment.Center) {
                    val r = results
                    when {
                        busy -> CircularProgressIndicator()
                        r == null -> {}
                        r.isEmpty() -> Text("Nichts gefunden – probier einen anderen Suchbegriff.")
                        else -> LazyColumn(Modifier.fillMaxWidth()) {
                            items(r) { c ->
                                Row(
                                    Modifier.fillMaxWidth().clickable { LyricsRepo.choose(c); onDismiss() }.padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(c.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${c.artist} · ${c.durationSec / 60}:${String.format(java.util.Locale.ROOT, "%02d", c.durationSec % 60)}",
                                            style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Text(
                                        (if (c.fits) "passt · " else "") + (if (c.synced) "Karaoke" else "Text"),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (c.synced) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
    )
}

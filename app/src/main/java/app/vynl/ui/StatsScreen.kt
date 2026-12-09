package app.vynl.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.vynl.data.StatsStore
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun StatsScreen() {
    val stats by StatsStore.stats.collectAsStateWithLifecycle()
    var confirmReset by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    val t = stats.day(today)
    val week = (6 downTo 0).map { today.minusDays(it.toLong()) }
    val weekMs = week.sumOf { stats.day(it).ms }

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Statistik", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("Was bei dir auf dem Plattenteller lag", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile("Heute", "${t.plays}", "Songs · ${minutes(t.ms)}", Modifier.weight(1f))
            StatTile("7 Tage", minutes(weekMs), "Hörzeit", Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile("Gesamt", "${stats.totalPlays}", "Songs gehört", Modifier.weight(1f))
            StatTile("Gesamt", minutes(stats.totalMs), "Hörzeit", Modifier.weight(1f))
        }

        Panel("Diese Woche") {
            val max = week.maxOf { stats.day(it).ms }.coerceAtLeast(1)
            val primary = MaterialTheme.colorScheme.primary
            val track = MaterialTheme.colorScheme.surfaceContainerHighest
            Canvas(Modifier.fillMaxWidth().height(140.dp)) {
                val n = week.size
                val gap = size.width * 0.04f
                val bw = (size.width - gap * (n - 1)) / n
                week.forEachIndexed { i, d ->
                    val x = i * (bw + gap)
                    drawRoundRect(track, Offset(x, 0f), Size(bw, size.height), CornerRadius(bw / 4))
                    val h = size.height * stats.day(d).ms / max
                    if (h > 0) drawRoundRect(if (d == today) primary else primary.copy(alpha = 0.55f),
                        Offset(x, size.height - h), Size(bw, h), CornerRadius(bw / 4))
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                week.forEach { d ->
                    Text(d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.GERMAN).take(2),
                        Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        Panel("Top Songs") {
            val top = stats.topSongs(10)
            if (top.isEmpty()) Empty()
            top.forEachIndexed { i, s ->
                RankRow(i + 1, s.title.ifBlank { "Unbekannt" }, s.artist, "${s.plays}×")
            }
        }
        Panel("Top Künstler") {
            val top = stats.topArtists(10)
            if (top.isEmpty()) Empty()
            top.forEachIndexed { i, (name, plays) -> RankRow(i + 1, name, null, "${plays}×") }
        }
        TextButton(onClick = { confirmReset = true }, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp)) {
            Text("Statistik zurücksetzen")
        }
        Spacer(Modifier.height(24.dp))
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Statistik löschen?") },
            text = { Text("Alle gezählten Songs und Hörzeiten werden gelöscht.") },
            confirmButton = { TextButton(onClick = { StatsStore.reset(); confirmReset = false }) { Text("Löschen") } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Abbrechen") } },
        )
    }
}

@Composable
private fun StatTile(label: String, value: String, sub: String, modifier: Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Panel(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(top = 16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun RankRow(rank: Int, title: String, sub: String?, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("$rank", Modifier.width(28.dp), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        Column(Modifier.weight(1f)) {
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
            if (!sub.isNullOrBlank()) Text(sub, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Empty() {
    Text("Noch keine Daten – leg ein paar Platten auf!", color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium)
}

private fun minutes(ms: Long): String {
    val m = ms / 60000
    return if (m >= 60) "${m / 60} h ${m % 60} min" else "$m min"
}

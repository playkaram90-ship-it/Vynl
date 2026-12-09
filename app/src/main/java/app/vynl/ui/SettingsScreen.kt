package app.vynl.ui

import android.annotation.SuppressLint
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.vynl.data.Prefs
import app.vynl.data.SpinSpeed
import app.vynl.music.MediaHub
import app.vynl.widget.VinylWidgetLarge
import app.vynl.widget.VinylWidgetScene
import app.vynl.data.BgMode
import app.vynl.data.Orientation
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import app.vynl.widget.VinylWidgetMedium
import app.vynl.widget.VinylWidgetSmall

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen() {
    val s by Prefs.settings.collectAsStateWithLifecycle()
    val st by MediaHub.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Einstellungen", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))

        Group("Berechtigungen") {
            StatusRow(
                ok = st.hasPermission,
                title = "Musik erkennen",
                sub = if (st.hasPermission) "Zugriff auf Benachrichtigungen erlaubt" else "Nicht erlaubt – Vynl sieht keine Songs",
                action = "Öffnen",
            ) { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
            val pm = context.getSystemService(PowerManager::class.java)
            val unrestricted = pm?.isIgnoringBatteryOptimizations(context.packageName) == true
            StatusRow(
                ok = unrestricted,
                title = "Im Hintergrund aktiv bleiben",
                sub = if (unrestricted) "Akku-Optimierung ist aus" else "Empfohlen, damit Widgets zuverlässig aktualisieren",
                action = "Erlauben",
            ) { requestBattery(context) }
        }

        Group("Deko-Modus") {
            Toggle("Beim Start im Deko-Modus", "App öffnet direkt die Platte im Vollbild", s.showcaseOnStart) { v -> Prefs.update { it.copy(showcaseOnStart = v) } }
            Text("Hintergrund", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 16.dp))
            FlowRow(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BgMode.entries.forEach { m ->
                    FilterChip(selected = s.bgMode == m, onClick = { Prefs.update { it.copy(bgMode = m) } }, label = { Text(m.label) })
                }
            }
            Text("Ausrichtung", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 16.dp))
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Orientation.entries.forEach { o ->
                    FilterChip(selected = s.orientation == o, onClick = { Prefs.update { it.copy(orientation = o) } }, label = { Text(o.label) })
                }
            }
            Toggle("Songtitel einblenden", "Titel und Künstler unter der Platte", s.showTitle) { v -> Prefs.update { it.copy(showTitle = v) } }
            Toggle("Einbrenn-Schutz", "Bild wandert langsam ein paar Pixel (gut für OLED)", s.burnInShift) { v -> Prefs.update { it.copy(burnInShift = v) } }
            ListItem(
                headlineContent = { Text("Als Bildschirmschoner") },
                supportingContent = { Text("Zeigt die Platte beim Laden oder im Dock – unter Bildschirmschoner „Vynl Plattenspieler“ wählen") },
                trailingContent = {
                    OutlinedButton(onClick = {
                        runCatching { context.startActivity(Intent(Settings.ACTION_DREAM_SETTINGS)) }
                            .onFailure { Toast.makeText(context, "Auf diesem Gerät nicht verfügbar", Toast.LENGTH_SHORT).show() }
                    }) { Text("Öffnen") }
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
            Text(
                "Tipp: Im Deko-Modus einmal tippen = Bedienelemente, doppelt tippen = Play/Pause, wischen = Song wechseln.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        Group("Plattenspieler") {
            Text("Drehgeschwindigkeit", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 16.dp))
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SpinSpeed.entries.forEach { sp ->
                    FilterChip(selected = s.speed == sp, onClick = { Prefs.update { it.copy(speed = sp) } }, label = { Text(sp.label) })
                }
            }
            Toggle("Tonarm anzeigen", "Senkt sich beim Abspielen auf die Platte", s.showTonearm) { v -> Prefs.update { it.copy(showTonearm = v) } }
            Toggle("Wischen zum Wechseln", "Platte nach links/rechts wischen = nächster/vorheriger Song", s.swipeToSkip) { v -> Prefs.update { it.copy(swipeToSkip = v) } }
            Toggle("Hintergrund aus Coverfarbe", "Färbt den Bildschirm passend zum Album", s.coverBackground) { v -> Prefs.update { it.copy(coverBackground = v) } }
            Toggle("Bildschirm anlassen", "Ideal als Plattenspieler auf dem Tisch", s.keepScreenOn) { v -> Prefs.update { it.copy(keepScreenOn = v) } }
        }

        Group("Widgets") {
            Toggle("Drehende Widgets", "Platte im Widget dreht sich (etwas mehr Akku)", s.animateWidgets) { v -> Prefs.update { it.copy(animateWidgets = v) } }
            Text(
                "Widget direkt auf den Startbildschirm legen:",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
            Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { pinWidget(context, VinylWidgetSmall::class.java) }) { Text("Klein") }
                OutlinedButton(onClick = { pinWidget(context, VinylWidgetMedium::class.java) }) { Text("Mittel") }
                OutlinedButton(onClick = { pinWidget(context, VinylWidgetLarge::class.java) }) { Text("Groß") }
            }
            Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                OutlinedButton(onClick = { pinWidget(context, VinylWidgetScene::class.java) }) { Text("Plattenhülle (Cover + Platte)") }
            }
            Spacer(Modifier.height(8.dp))
        }

        Group("Über") {
            ListItem(
                headlineContent = { Text("Vynl 1.1") },
                supportingContent = { Text("Dein Musik-Player als Plattenspieler. Funktioniert mit jeder Musik-App, komplett offline, ohne Werbung und Tracking.") },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp))
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(vertical = 8.dp)) { content() }
    }
}

@Composable
private fun Toggle(title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(sub) },
        trailingContent = { Switch(checked, onChange) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun StatusRow(ok: Boolean, title: String, sub: String, action: String, onClick: () -> Unit) {
    ListItem(
        leadingContent = {
            Icon(if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline, null,
                tint = if (ok) Color(0xFF7ED957) else MaterialTheme.colorScheme.primary)
        },
        headlineContent = { Text(title) },
        supportingContent = { Text(sub) },
        trailingContent = { if (!ok) OutlinedButton(onClick = onClick) { Text(action) } },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

@SuppressLint("BatteryLife")
private fun requestBattery(context: Context) {
    runCatching {
        context.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + context.packageName)))
    }.onFailure {
        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    }
}

private fun pinWidget(context: Context, cls: Class<*>) {
    val mgr = AppWidgetManager.getInstance(context)
    if (mgr.isRequestPinAppWidgetSupported) {
        mgr.requestPinAppWidget(ComponentName(context, cls), null, null)
    } else {
        Toast.makeText(context, "Lange auf den Startbildschirm drücken → Widgets → Vynl", Toast.LENGTH_LONG).show()
    }
}

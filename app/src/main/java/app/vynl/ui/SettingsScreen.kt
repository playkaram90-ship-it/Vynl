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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import kotlinx.coroutines.launch
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.vynl.data.BgMode
import app.vynl.data.MAX_RPM
import app.vynl.data.MIN_RPM
import app.vynl.data.Orientation
import app.vynl.data.Prefs
import app.vynl.data.SpinSpeed
import app.vynl.music.MediaHub
import app.vynl.widget.VinylWidgetLarge
import app.vynl.widget.VinylWidgetMedium
import app.vynl.widget.VinylWidgetScene
import app.vynl.widget.VinylWidgetSmall
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen() {
    val s by Prefs.settings.collectAsStateWithLifecycle()
    val st by MediaHub.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var widgetDialog by remember { mutableStateOf(false) }
    val pm = context.getSystemService(PowerManager::class.java)
    val batteryOk = pm?.isIgnoringBatteryOptimizations(context.packageName) == true

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Einstellungen", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)

        // --- only shown while something is missing ---
        if (!st.hasPermission || !batteryOk) {
            Card(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Einrichtung abschließen", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (!st.hasPermission) {
                        Text("Vinyla muss sehen dürfen, welcher Song läuft.")
                        Button(onClick = { Tv.openNotificationAccess(context) }) {
                            Text("Musik-Erkennung erlauben")
                        }
                    }
                    if (!batteryOk) {
                        Text("Damit Widgets auch im Hintergrund aktuell bleiben:")
                        OutlinedButton(onClick = { requestBattery(context) }) { Text("Im Hintergrund laufen lassen") }
                    }
                }
            }
        }

        Section("Auf allen Geräten")
        CloudSyncCard()

        Section("Platte")
        Item(Icons.Rounded.Speed, "Drehgeschwindigkeit", "${s.rpm.roundToInt()} Umdrehungen pro Minute") {}
        Slider(
            value = s.rpm, valueRange = MIN_RPM..MAX_RPM,
            onValueChange = { v -> Prefs.update { it.copy(rpm = v) } },
            modifier = Modifier.padding(start = 56.dp, end = 8.dp),
        )
        Row(Modifier.padding(start = 56.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SpinSpeed.entries.forEach { sp ->
                FilterChip(selected = abs(s.rpm - sp.rpm) < 0.5f, onClick = { Prefs.update { it.copy(rpm = sp.rpm) } }, label = { Text(sp.label) })
            }
        }
        Item(Icons.Rounded.TouchApp, "Tonarm", "Auf die Platte ziehen = Song läuft, wegziehen = Pause") {
            Switch(s.showTonearm, { v -> Prefs.update { it.copy(showTonearm = v) } })
        }
        if (s.showTonearm) {
            Row(Modifier.padding(start = 48.dp, top = 4.dp)) { TonearmPicker(s.tonearmStyle, GlassColors(dark = true)) {} }
        }
        Item(Icons.Rounded.Palette, "Aussehen der Platte", "Unter „Designs“ – „Auto“ passt sich jedem Cover an") {}

        Section("Bildschirm")
        Item(Icons.Rounded.Wallpaper, "Hintergrund", null) {}
        FlowRow(Modifier.padding(start = 56.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // the video tile only once a video was chosen (that happens in the Deko-Modus → Hintergrund)
            BgMode.entries.filter { it != BgMode.VIDEO || app.vynl.data.VideoBg.has() || s.bgMode == it }.forEach { m ->
                FilterChip(selected = s.bgMode == m, onClick = { Prefs.update { it.copy(bgMode = m) } }, label = { Text(m.label) })
            }
        }
        Item(Icons.Rounded.Palette, "Alle Farben zurücksetzen", "Platte, Lyrics und Rahmen wieder passend zum Cover") {
            androidx.compose.material3.TextButton(onClick = {
                Prefs.update {
                    it.copy(selectedDesignId = app.vynl.data.Presets.autoFor(app.vynl.data.DesignStore.current()),
                        lyricsColorMode = app.vynl.data.LyricsColorMode.AUTO, frameColor = app.vynl.data.Settings().frameColor)
                }
                app.vynl.music.MediaHub.refresh()
            }) { Text("Zurücksetzen") }
        }
        Item(Icons.Rounded.Lyrics, "Lyrics", "Songtext läuft mit der Musik mit (braucht Internet)") {
            Switch(s.showLyrics, { v -> Prefs.update { it.copy(showLyrics = v) } })
        }
        Item(Icons.Rounded.Title, "Songtitel einblenden", "Titel und Künstler unter der Platte") {
            Switch(s.showTitle, { v -> Prefs.update { it.copy(showTitle = v) } })
        }
        Item(Icons.Rounded.ScreenRotation, "Bildschirm drehen", null) {}
        Row(Modifier.padding(start = 56.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Orientation.entries.forEach { o ->
                FilterChip(selected = s.orientation == o, onClick = { Prefs.update { it.copy(orientation = o) } }, label = { Text(o.label) })
            }
        }
        Item(Icons.Rounded.MusicNote, "Mit Plattenspieler starten", "Beim Öffnen direkt die Platte im Vollbild zeigen") {
            Switch(s.showcaseOnStart, { v -> Prefs.update { it.copy(showcaseOnStart = v) } })
        }
        if (!Tv.isTv(context) && android.os.Build.VERSION.SDK_INT >= 31) {
            Item(Icons.Rounded.BlurOn, "Echtes Milchglas", "Leisten und Panels zeigen den Hintergrund weich verschwommen. Aus = getöntes Glas, spart etwas Akku") {
                Switch(s.glassBlur, { v -> Prefs.update { it.copy(glassBlur = v) } })
            }
        }

        if (Tv.isTv(context)) {
            Section("Fernseher")
            // re-check the permission every time the screen comes back (the user may just have allowed it)
            var overlayOk by remember { mutableStateOf(TvOverlay.canShow(context)) }
            val life = androidx.lifecycle.compose.LocalLifecycleOwner.current
            androidx.compose.runtime.DisposableEffect(life) {
                val o = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) overlayOk = TvOverlay.canShow(context) }
                life.lifecycle.addObserver(o); onDispose { life.lifecycle.removeObserver(o) }
            }
            var noPage by remember { mutableStateOf(false) }
            YoutubeLinkCard()
            Item(Icons.Rounded.MusicNote, "Von selbst über YouTube legen",
                "YouTube stoppt, sobald man es verlässt. Darum bleib einfach in YouTube: Sobald ein Lied spielt, legt sich Vinyla von selbst darüber. " +
                    "Fernbedienung dann: OK = Pause, ←/→ = Lied (2× = spulen), ↓/↑ = Lyrics, OK lange drücken = Vinyla-Menü, Zurück = Vinyla weg.") {
                Switch(s.tvOverlay, { v -> Prefs.update { it.copy(tvOverlay = v) } })
            }
            Item(Icons.Rounded.MusicNote, "Probe: Vinyla über YouTube",
                "Drücken, dann innerhalb von 10 Sekunden zu YouTube wechseln und ein Lied starten. Vinyla legt sich darüber – " +
                    "so siehst du, ob der Fernseher das erlaubt und ob der Ton weiterläuft. Zurück = Vinyla weg.") {
                OutlinedButton(onClick = { TvOverlay.probe(context) }, enabled = overlayOk, modifier = Modifier.focusRing()) { Text("Probe") }
            }
            if (TvOverlay.youtubeInstalled(context)) Item(Icons.Rounded.MusicNote, "YouTube mit Vinyla starten",
                "Öffnet YouTube. Such dein Lied aus – sobald es spielt, legt sich Vinyla von selbst darüber. YouTube nicht verlassen.") {
                Button(onClick = { TvOverlay.startYoutube(context) }, enabled = overlayOk) { Text("Starten") }
            }
            // which music apps Vinyla can see - shows at once whether YouTube reports what it plays
            var report by remember { mutableStateOf(MediaHub.sessionsReport()) }
            androidx.compose.runtime.LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(2000); report = MediaHub.sessionsReport() } }
            Card(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Erkannte Musik-Apps", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("Überlagerung erlaubt: " + (if (overlayOk) "ja" else "nein"), style = MaterialTheme.typography.bodySmall)
                    report.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                    Text("▶ = die App, die Vinyla gerade anzeigt", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val steps by TvOverlay.log.collectAsStateWithLifecycle()
                    if (steps.isNotEmpty()) {
                        Text("Was Vinyla zuletzt gemacht hat:", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 8.dp))
                        steps.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
            if (s.tvOverlay && !overlayOk) {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Dafür braucht Vinyla die Erlaubnis „Über anderen Apps einblenden“.")
                        Button(onClick = { noPage = !TvOverlay.openPermission(context) }) { Text("Erlauben") }
                        if (noPage) Text(
                            "Dein Fernseher hat dafür keine Einstellungsseite. Einmal vom PC aus freischalten " +
                                "(Entwickleroptionen → USB- bzw. Netzwerk-Debugging an):\n" + TvOverlay.permissionCommand(context),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }

        if (!Tv.isTv(context)) {
            Section("Fernseher")
            PhoneTvCard()
        }

        Section("Widgets & mehr")
        Item(Icons.Rounded.Widgets, "Widget auf den Startbildschirm", "6 Widgets: Lyrics, Cover, Plattenhülle, Player …") {
            OutlinedButton(onClick = { widgetDialog = true }) { Text("Hinzufügen") }
        }
        Item(Icons.Rounded.Tune, "Widgets drehen sich", "Sieht lebendiger aus, braucht etwas mehr Akku") {
            Switch(s.animateWidgets, { v -> Prefs.update { it.copy(animateWidgets = v) } })
        }
        Item(Icons.Rounded.Lyrics, "Hintergrund vom Lyrics-Widget", null) {}
        Row(Modifier.padding(start = 56.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Wie die App", "Cover", "Mein Foto").forEachIndexed { i, l ->
                FilterChip(selected = s.lyricsWidgetBg == i, onClick = {
                    Prefs.update { it.copy(lyricsWidgetBg = i) }
                    app.vynl.widget.WidgetUpdater.requestUpdate(context)
                }, label = { Text(l) })
            }
        }
        var notifOk by remember { mutableStateOf(app.vynl.music.NowPlayingNote.allowed(context)) }
        val notifLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
        ) { ok ->
            notifOk = ok
            Prefs.update { it.copy(nowPlayingNotif = ok) }
            app.vynl.music.NowPlayingNote.update(context, force = true)
            if (!ok) Toast.makeText(context, "Benachrichtigungen sind für Vinyla aus", Toast.LENGTH_SHORT).show()
        }
        Item(Icons.Rounded.NotificationsActive, "In den Benachrichtigungen", "Song und aktuelle Lyrics-Zeile, tippen öffnet die Platte") {
            Switch(s.nowPlayingNotif && notifOk, { v ->
                if (v && !app.vynl.music.NowPlayingNote.allowed(context) && android.os.Build.VERSION.SDK_INT >= 33) {
                    notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    Prefs.update { it.copy(nowPlayingNotif = v) }
                    notifOk = app.vynl.music.NowPlayingNote.allowed(context)
                    app.vynl.music.NowPlayingNote.update(context, force = true)
                }
            })
        }
        Item(Icons.Rounded.GridView, "Kachel im Schnellmenü", "Oben runterwischen: Vinyla-Kachel öffnet die Platte") {
            OutlinedButton(onClick = { addTile(context) }) { Text("Hinzufügen") }
        }
        Item(Icons.Rounded.Bedtime, "Bildschirmschoner", "Platte zeigen, während das Gerät lädt") {
            OutlinedButton(onClick = {
                runCatching { context.startActivity(Intent(Settings.ACTION_DREAM_SETTINGS)) }
                    .onFailure { Toast.makeText(context, "Auf diesem Gerät nicht verfügbar", Toast.LENGTH_SHORT).show() }
            }) { Text("Öffnen") }
        }
        if (st.hasPermission && batteryOk) {
            Item(Icons.Rounded.BatteryChargingFull, "Alles eingerichtet", "Musik-Erkennung und Hintergrund sind erlaubt") {}
        }

        Section("So bedienst du Vinyla")
        Text(
            "• Einmal tippen: Bedienung ein-/ausblenden\n" +
                "• Doppelt tippen: Play / Pause\n" +
                "• Wischen: nächster / vorheriger Song\n" +
                "• Tonarm ziehen: auflegen = abspielen, wegziehen = Pause\n" +
                "• Wo du den Tonarm absetzt, springt der Song hin",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp),
        )
        Spacer(Modifier.height(20.dp))
        Text("Vinyla 2.18 · ohne Werbung · Lyrics von LRCLIB", style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline, modifier = Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(24.dp))
    }

    if (widgetDialog) {
        AlertDialog(
            onDismissRequest = { widgetDialog = false },
            title = { Text("Welches Widget?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        Triple("Lyrics", "Aktuelle Songzeile über Cover oder deinem Foto", app.vynl.widget.VinylWidgetLyrics::class.java),
                        Triple("Plattenhülle", "Cover mit herausfahrender Platte (groß, quer)", VinylWidgetScene::class.java),
                        Triple("Cover", "Nur das Albumcover", app.vynl.widget.VinylWidgetCover::class.java),
                        Triple("Player", "Platte, Titel und Knöpfe", VinylWidgetMedium::class.java),
                        Triple("Plattenspieler", "Große Platte mit Fortschritt", VinylWidgetLarge::class.java),
                        Triple("Platte", "Nur die drehende Platte (klein)", VinylWidgetSmall::class.java),
                    ).forEach { (t, d, cls) ->
                        TextButton(onClick = { widgetDialog = false; pinWidget(context, cls) }, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(t, fontWeight = FontWeight.SemiBold)
                                Text(d, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { widgetDialog = false }) { Text("Abbrechen") } },
        )
    }
}

@Composable
private fun Section(title: String) {
    Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 24.dp, bottom = 4.dp))
}

@Composable
private fun Item(icon: ImageVector, title: String, sub: String?, trailing: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(32.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing()
    }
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
        Toast.makeText(context, "Lange auf den Startbildschirm drücken → Widgets → Vinyla", Toast.LENGTH_LONG).show()
    }
}

/** Asks the system to add the Vinyla tile to the quick settings (Android 13+), otherwise explains how. */
private fun addTile(context: Context) {
    if (android.os.Build.VERSION.SDK_INT >= 33) {
        val sbm = context.getSystemService(android.app.StatusBarManager::class.java)
        val ok = runCatching {
            sbm.requestAddTileService(
                ComponentName(context, app.vynl.widget.VynlTile::class.java), "Vinyla",
                android.graphics.drawable.Icon.createWithResource(context, app.vynl.R.drawable.ic_vinyl),
                context.mainExecutor,
            ) { }
        }.isSuccess
        if (ok) return
    }
    Toast.makeText(context, "Oben zweimal runterwischen, Stift/+ antippen und „Vinyla“ in die Kacheln ziehen", Toast.LENGTH_LONG).show()
}

@Composable
private fun CloudSyncCard() {
    val cs by app.vynl.data.CloudSync.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var working by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().padding(top = 4.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (cs.signedIn) Icons.Rounded.CloudDone else Icons.Rounded.CloudSync, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (cs.signedIn) "Synchronisiert mit Google" else "Mit Google synchronisieren", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        if (cs.signedIn) cs.email ?: "" else "Fotos, Designs, Platten, Einstellungen und Statistik auf Handy und Tablet gleich",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (cs.busy || working) androidx.compose.material3.CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            }
            if (cs.signedIn) {
                val last = if (cs.lastSync > 0) java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT, java.util.Locale.GERMAN).format(java.util.Date(cs.lastSync)) else "–"
                Text("Zuletzt abgeglichen: $last · Änderungen gehen automatisch mit", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.Button(onClick = { app.vynl.data.CloudSync.syncNow() }, enabled = !cs.busy) { Text("Jetzt abgleichen") }
                    OutlinedButton(onClick = { scope.launch { app.vynl.data.CloudSync.signOut(context) } }) { Text("Abmelden") }
                }
            } else {
                androidx.compose.material3.Button(
                    onClick = {
                        val act = context as? android.app.Activity ?: return@Button
                        working = true
                        scope.launch { app.vynl.data.CloudSync.signIn(act); working = false }
                    },
                    enabled = cs.available && !working,
                    modifier = Modifier.testTag("googleSignIn"),
                ) { Text(if (cs.available) "Mit Google anmelden" else "Auf diesem Gerät nicht verfügbar") }
            }
            cs.message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        }
    }
}

/**
 * Link Vinyla with the YouTube app on this TV (the same way a phone does "Mit TV-Code verknüpfen").
 * Then Vinyla knows the song even though YouTube tells the system nothing, and can pause / skip / seek.
 * Number entry with on-screen buttons (and the remote's number keys) - text fields are awkward with a remote.
 */
@Composable
internal fun YoutubeLinkCard() {
    val st by app.vynl.music.YtLounge.status.collectAsStateWithLifecycle()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    fun run(block: suspend () -> String?) {
        if (busy) return
        busy = true; error = null
        scope.launch { error = block(); busy = false; if (error == null) code = "" }
    }
    Card(Modifier.fillMaxWidth().padding(vertical = 6.dp).testTag("youtubeLink"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Mit YouTube verbinden", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (st.linked) {
                Text(
                    (if (st.connected) "✓ Verbunden mit „${st.screen ?: "YouTube"}“" else "Verbunden mit „${st.screen ?: "YouTube"}“ – warte auf YouTube …") +
                        "\nSpiel jetzt Musik in YouTube – Vinyla zeigt das Lied, und YouTube lässt sich mit der Fernbedienung in Vinyla steuern.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                st.message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                // which app the music plays in - Vinyla brings exactly that one back to the front
                val context = LocalContext.current
                val apps = remember { TvOverlay.installedYoutubeApps(context) }
                if (apps.size > 1) {
                    var pick by remember { mutableStateOf(TvOverlay.youtubePackage(context)) }
                    Text("Meine Musik läuft in:", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        apps.forEach { p ->
                            FilterChip(selected = pick == p, onClick = { TvOverlay.chooseYoutubeApp(context, p); pick = p },
                                label = { Text((if (pick == p) "✓ " else "") + TvOverlay.appName(p)) }, modifier = Modifier.focusRing().testTag("ytApp_$p"))
                        }
                    }
                }
                OutlinedButton(onClick = { app.vynl.music.YtLounge.unlink() }) { Text("Trennen") }
                return@Column
            }
            Text(
                "Damit Vinyla sieht, was YouTube spielt:\n" +
                    "1. Erst „Automatisch verbinden“ probieren.\n" +
                    "2. Klappt das nicht: YouTube öffnen → Einstellungen (Zahnrad) → „Mit TV-Code verknüpfen“. " +
                    "Den blauen Code merken, zurück zu Vinyla und unten ins Feld einfügen (z. B. vom Handy mit der Google-TV-App) oder mit den Zahlen-Knöpfen eintippen.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(onClick = { run { app.vynl.music.YtLounge.linkAutomatically() } }, enabled = !busy, modifier = Modifier.focusRing()) {
                Text(if (busy) "Verbinde …" else "Automatisch verbinden")
            }
            // a field to paste into - e.g. from the phone with the Google TV app's keyboard (the code is long to type)
            androidx.compose.material3.OutlinedTextField(
                value = code,
                onValueChange = { v -> code = v.filter { it.isDigit() }.take(12) },
                label = { Text("TV-Code hier einfügen oder tippen") },
                placeholder = { Text("123 456 789 012") },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                    imeAction = androidx.compose.ui.text.input.ImeAction.Done,
                ),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = {
                    if (code.length >= 8) run { app.vynl.music.YtLounge.linkWithCode(code) }
                }),
                modifier = Modifier.fillMaxWidth().testTag("ytCodeField"),
            )
            // the code, grouped like YouTube shows it: 123 456 789 012
            Text(
                if (code.isEmpty()) "TV-Code: ___ ___ ___ ___" else "TV-Code: " + code.chunked(3).joinToString(" "),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("ytCode"),
            )
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.onKeyEvent { e ->
                    // number keys on the remote type directly
                    val d = e.nativeKeyEvent.keyCode - android.view.KeyEvent.KEYCODE_0
                    if (e.type == KeyEventType.KeyDown && d in 0..9) { if (code.length < 12) code += d; true } else false
                }) {
                ("1234567890").forEach { c ->
                    OutlinedButton(onClick = { if (code.length < 12) code += c }, modifier = Modifier.width(56.dp).focusRing().testTag("digit_$c"),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { Text(c.toString()) }
                }
                OutlinedButton(onClick = { code = code.dropLast(1) }, modifier = Modifier.focusRing()) { Text("⌫") }
                Button(onClick = { run { app.vynl.music.YtLounge.linkWithCode(code) } }, enabled = !busy && code.length >= 8,
                    modifier = Modifier.focusRing()) { Text("Verbinden") }
            }
            error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        }
    }
}

/**
 * Phone: find Vinyla on the TV in the same Wi-Fi, send the style there (once or live) and use the phone as a remote.
 */
@Composable
internal fun PhoneTvCard() {
    val screens by app.vynl.data.TvLink.screens.collectAsStateWithLifecycle()
    val live by app.vynl.data.TvLink.live.collectAsStateWithLifecycle()
    val tv by app.vynl.data.TvLink.tvState.collectAsStateWithLifecycle()
    var chosen by remember { mutableStateOf(app.vynl.data.TvLink.chosen) }
    var sent by remember { mutableStateOf<String?>(null) }
    androidx.compose.runtime.DisposableEffect(Unit) {
        app.vynl.data.TvLink.startSearch()
        onDispose { app.vynl.data.TvLink.stopSearch() }
    }
    androidx.compose.runtime.LaunchedEffect(screens.isNotEmpty()) {
        // ask the TV what it plays, now and then
        while (screens.isNotEmpty()) { app.vynl.data.TvLink.send(org.json.JSONObject().put("type", "hello")); kotlinx.coroutines.delay(3000) }
    }
    Card(Modifier.fillMaxWidth().padding(vertical = 6.dp).testTag("phoneTv")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(androidx.compose.material.icons.Icons.Rounded.Cast, null, tint = MaterialTheme.colorScheme.primary)
                Text("  Auf den Fernseher", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            if (screens.isEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    androidx.compose.material3.CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text("Suche Vinyla auf dem Fernseher …\nFernseher an, Vinyla dort einmal geöffnet und beide im selben WLAN?",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                return@Column
            }
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                screens.forEach { s ->
                    FilterChip(selected = (chosen ?: screens.first().name) == s.name,
                        onClick = { app.vynl.data.TvLink.choose(s.name); chosen = s.name }, label = { Text(s.name.removePrefix("Vinyla – ")) })
                }
            }
            tv?.let { t ->
                Text((if (t.playing) "▶ " else "❚❚ ") + (t.title?.let { "$it" + (t.artist?.let { a -> " · $a" } ?: "") } ?: "Auf dem Fernseher läuft nichts") +
                    (t.app?.let { "  ($it)" } ?: ""), style = MaterialTheme.typography.bodyMedium)
            }
            // remote
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { app.vynl.data.TvLink.command("seek", -10_000) }) { Text("−10 s") }
                OutlinedButton(onClick = { app.vynl.data.TvLink.command("previous") }) { Text("⏮") }
                Button(onClick = { app.vynl.data.TvLink.command("playPause") }) { Text(if (tv?.playing == true) "❚❚" else "▶") }
                OutlinedButton(onClick = { app.vynl.data.TvLink.command("next") }) { Text("⏭") }
                OutlinedButton(onClick = { app.vynl.data.TvLink.command("seek", 10_000) }) { Text("+10 s") }
            }
            // Vinyla over YouTube on the TV (YouTube must stay in front there, so it is called from here)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.material3.FilledTonalButton(onClick = { app.vynl.data.TvLink.command("show") }) { Text("Vinyla am TV zeigen") }
                OutlinedButton(onClick = { app.vynl.data.TvLink.command("hide") }) { Text("Ausblenden") }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Stil live mitschicken", style = MaterialTheme.typography.bodyLarge)
                    Text("Was du hier an Platte, Farben, Lyrics, Uhr oder Hintergrund änderst, ändert sich sofort auch auf dem Fernseher.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(live, { app.vynl.data.TvLink.setLive(it) })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { sent = "…"; app.vynl.data.TvLink.sendStyle(toast = true) { ok -> sent = if (ok) "✓ Auf dem Fernseher" else "Fernseher nicht erreicht" } }) {
                    Text("Meinen Stil jetzt senden")
                }
                sent?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

/** The YouTube link as a window - reachable straight from the record screen and the player, without the settings. */
@Composable
internal fun YoutubeLinkDialog(onDismiss: () -> Unit) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        androidx.compose.material3.Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth(0.8f).padding(vertical = 24.dp)) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                YoutubeLinkCard()
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End).focusRing()) { Text("Schließen") }
            }
        }
    }
}

/** Phone: the "cast" window - find the TV, remote, send the style - right from the player, without the settings. */
@Composable
internal fun PhoneTvDialog(onDismiss: () -> Unit) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        androidx.compose.material3.Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp), tonalElevation = 6.dp) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp)) {
                PhoneTvCard()
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Fertig") }
            }
        }
    }
}

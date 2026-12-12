package app.vynl.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.vynl.data.DesignStore
import app.vynl.data.Prefs
import app.vynl.music.MediaHub
import app.vynl.render.ColorUtil
import kotlinx.coroutines.delay

@Composable
fun NowPlayingScreen(fullscreen: Boolean, onToggleFullscreen: () -> Unit) {
    val st by MediaHub.state.collectAsStateWithLifecycle()
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val designs by DesignStore.designs.collectAsStateWithLifecycle()
    val design = designs.firstOrNull { it.id == settings.selectedDesignId } ?: designs.first()
    val context = LocalContext.current
    val track = st.track

    val view = LocalView.current

    val accentInt = remember(track?.art) { ColorUtil.dominant(track?.art) }
    val accent by animateColorAsState(
        if (track?.art != null) Color(ColorUtil.darkTint(accentInt, 0.42f)) else Color(0xFF221C16),
        tween(900), label = "bg",
    )

    // position ticker
    var now by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
    LaunchedEffect(st.isPlaying) {
        while (true) {
            now = android.os.SystemClock.elapsedRealtime()
            if (!st.isPlaying) break
            delay(500)
        }
    }
    val pos = st.currentPosition(now)
    val dur = track?.durationMs ?: 0L
    val progress = if (dur > 0) pos.toFloat() / dur else 0f

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(accent, MaterialTheme.colorScheme.background)))
            .statusBarsPadding(),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val landscape = maxWidth > maxHeight
            if (landscape) {
                Row(Modifier.fillMaxSize().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Turntable(
                        design, track?.art, track?.title, st.isPlaying, progress, settings.rpm, settings.showTonearm,
                        Modifier.weight(1f).fillMaxSize(),
                        onTap = { MediaHub.playPause() },
                        onSwipe = { d -> if (d > 0) MediaHub.next() else MediaHub.previous() },
                        labelArtist = track?.artist,
                    )
                    Column(Modifier.weight(1f).padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        TopActions(fullscreen, onToggleFullscreen, onShare = { ShareUtil.shareNowPlaying(context, design, track, settings.bgMode) })
                        TrackInfo(st.appLabel, track?.title, track?.artist, track?.album) { MediaHub.openPlayer(context) }
                        Progress(pos, dur, st.canSeek)
                        Controls(st.isPlaying)
                    }
                }
            } else {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    TopActions(fullscreen, onToggleFullscreen, onShare = { ShareUtil.shareNowPlaying(context, design, track, settings.bgMode) })
                    if (!st.hasPermission) PermissionCard()
                    Turntable(
                        design, track?.art, track?.title, st.isPlaying, progress, settings.rpm, settings.showTonearm,
                        Modifier.fillMaxWidth().widthIn(max = 520.dp),
                        onTap = { MediaHub.playPause() },
                        onSwipe = { d -> if (d > 0) MediaHub.next() else MediaHub.previous() },
                        labelArtist = track?.artist,
                    )
                    Spacer(Modifier.height(8.dp))
                    TrackInfo(st.appLabel, track?.title, track?.artist, track?.album) { MediaHub.openPlayer(context) }
                    Progress(pos, dur, st.canSeek)
                    Controls(st.isPlaying)
                    if (st.hasPermission && track == null) {
                        Text(
                            "Starte Musik in Spotify, YouTube Music, Deezer oder einer anderen App – Vinyla legt automatisch die Platte auf.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun TopActions(fullscreen: Boolean, onToggleFullscreen: () -> Unit, onShare: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Vinyla", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
        Spacer(Modifier.weight(1f))
        var playOpen by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
        if (playOpen) CrateDialog { playOpen = false }
        val context = androidx.compose.ui.platform.LocalContext.current
        val tv = androidx.compose.runtime.remember { Tv.isTv(context) }
        if (tv) {
            // TV: link with YouTube right here, without going to the settings
            var ytOpen by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            val yt by app.vynl.music.YtLounge.status.collectAsStateWithLifecycle()
            if (ytOpen) YoutubeLinkDialog { ytOpen = false }
            androidx.compose.material3.OutlinedButton(onClick = { ytOpen = true }, modifier = Modifier.focusRing().testTag("ytLinkButton")) {
                Icon(Icons.Rounded.SmartDisplay, null, Modifier.size(18.dp))
                Text(if (yt.linked) " YouTube ✓" else " Mit YouTube verbinden")
            }
            Spacer(Modifier.size(8.dp))
        } else {
            IconButton(onClick = { playOpen = true }) { Icon(Icons.Rounded.LibraryMusic, "Plattenkiste") }
            // phone: to the TV (find it, remote, style live)
            var castOpen by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            val live by app.vynl.data.TvLink.live.collectAsStateWithLifecycle()
            if (castOpen) PhoneTvDialog { castOpen = false }
            IconButton(onClick = { castOpen = true }) {
                Icon(Icons.Rounded.Cast, "Auf den Fernseher", tint = if (live) MaterialTheme.colorScheme.primary else androidx.compose.material3.LocalContentColor.current)
            }
            IconButton(onClick = onShare) { Icon(Icons.Rounded.Share, "Teilen") }
        }
        androidx.compose.material3.FilledTonalButton(onClick = onToggleFullscreen, modifier = Modifier.focusRing()) {
            Icon(Icons.Rounded.Fullscreen, null, Modifier.size(18.dp))
            Text(" Deko-Modus")
        }
    }
}

@Composable
private fun TrackInfo(app: String?, title: String?, artist: String?, album: String?, onOpen: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        if (app != null) {
            Row(
                Modifier.focusRing().clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.08f)).clickable(onClick = onOpen)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.MusicNote, null, Modifier.size(14.dp))
                Text(" $app ", style = MaterialTheme.typography.labelMedium)
                Icon(Icons.Rounded.OpenInNew, null, Modifier.size(12.dp))
            }
            Spacer(Modifier.height(10.dp))
        }
        Text(
            title ?: "Gerade läuft nichts",
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
            maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        )
        if (!artist.isNullOrBlank()) {
            Text(artist, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (!album.isNullOrBlank()) {
            Text(album, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun Progress(pos: Long, dur: Long, canSeek: Boolean) {
    if (dur <= 0) { Spacer(Modifier.height(16.dp)); return }
    var dragging by remember { mutableStateOf<Float?>(null) }
    val value = dragging ?: (pos.toFloat() / dur).coerceIn(0f, 1f)
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Slider(
            value = value,
            onValueChange = { if (canSeek) dragging = it },
            onValueChangeFinished = { dragging?.let { MediaHub.seekTo((it * dur).toLong()) }; dragging = null },
            enabled = true,
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(alpha = 0.2f)),
        )
        Row(Modifier.fillMaxWidth()) {
            Text(fmt((value * dur).toLong()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            Text(fmt(dur), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Controls(isPlaying: Boolean) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { MediaHub.previous() }, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Rounded.SkipPrevious, "Zurück", Modifier.size(36.dp))
        }
        FilledIconButton(
            onClick = { MediaHub.playPause() },
            modifier = Modifier.size(76.dp),
            shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.White, contentColor = Color.Black),
        ) {
            Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/Pause", Modifier.size(40.dp))
        }
        IconButton(onClick = { MediaHub.next() }, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Rounded.SkipNext, "Weiter", Modifier.size(36.dp))
        }
    }
}

@Composable
fun PermissionCard() {
    val context = LocalContext.current
    Card(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("Musik erkennen", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Damit Vinyla sieht, welcher Song in deinen Apps läuft, braucht es Zugriff auf Benachrichtigungen. " +
                    "Vinyla liest nur die Musik-Infos – nichts wird gesendet.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(vertical = 8.dp),
            )
            val tv = androidx.compose.runtime.remember { Tv.isTv(context) }
            var noScreen by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            Button(onClick = { noScreen = !Tv.openNotificationAccess(context) }, modifier = Modifier.focusRing(RoundedCornerShape(50))) { Text("Zugriff erlauben") }
            if (tv || noScreen) Text(
                "Fernseher: Falls es den Schalter „Benachrichtigungszugriff“ nicht gibt, einmal vom PC aus freischalten " +
                    "(Entwickleroptionen → USB- bzw. Netzwerk-Debugging an), dann am PC eingeben:\n" + Tv.adbCommand(context),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                "Ausgegraut? Bei Apps außerhalb des Play Stores: App-Info öffnen → ⋮ oben rechts → „Eingeschränkte Einstellungen zulassen“, dann nochmal versuchen.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp),
            )
            OutlinedButton(modifier = Modifier.padding(top = 4.dp).focusRing(RoundedCornerShape(50)), onClick = {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }) { Text("App-Info öffnen") }
        }
    }
}

fun fmt(ms: Long): String {
    val s = ms / 1000
    return String.format(java.util.Locale.ROOT, "%d:%02d", s / 60, s % 60)
}

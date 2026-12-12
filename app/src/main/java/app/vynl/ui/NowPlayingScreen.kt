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
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.animation.togetherWith
import app.vynl.ui.glass.ElasticScrubber
import app.vynl.ui.glass.GlassIconButton
import app.vynl.ui.glass.GlassLook
import app.vynl.ui.glass.GlassSurface
import app.vynl.ui.glass.GlassTokens
import app.vynl.ui.glass.PressFeel
import app.vynl.ui.glass.ProvideGlass
import app.vynl.ui.glass.SleepTimerSheet
import app.vynl.ui.glass.Springs
import app.vynl.ui.glass.glassSource
import app.vynl.ui.glass.liquidGlass
import app.vynl.ui.glass.pressable
import app.vynl.ui.glass.rememberCoverColors
import app.vynl.ui.glass.rememberGlassBackdrop
import kotlinx.coroutines.launch

/**
 * The normal player screen in the "Liquid Glass" style: the record and the song scroll under a floating
 * glass bar at the top and a floating glass dock at the bottom, both blurring what lies behind them and
 * slightly tinted with the colour of the cover.
 */
@Composable
fun NowPlayingScreen(fullscreen: Boolean, onToggleFullscreen: () -> Unit) {
    val st by MediaHub.state.collectAsStateWithLifecycle()
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val designs by DesignStore.designs.collectAsStateWithLifecycle()
    val design = designs.firstOrNull { it.id == settings.selectedDesignId } ?: designs.first()
    val context = LocalContext.current
    val track = st.track
    val cover = rememberCoverColors(track?.art)

    val accent by animateColorAsState(
        if (track?.art != null) Color(ColorUtil.darkTint(cover.dominant.toArgb(), 0.42f)) else Color(0xFF221C16),
        Springs.calm(), label = "bg",
    )
    val glow by animateColorAsState(cover.bright, Springs.calm(), label = "glow")
    val backdrop = rememberGlassBackdrop(settings.glassBlur)
    val look = GlassLook(dark = true, tint = cover.dominant)
    var sleepOpen by remember { mutableStateOf(false) }
    val position = remember { { MediaHub.state.value.currentPosition() } }
    val onShare = { ShareUtil.shareNowPlaying(context, design, track, settings.bgMode) }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // --- everything the glass looks through ---
        BoxWithConstraints(
            Modifier.fillMaxSize().glassSource(backdrop)
                .background(Brush.verticalGradient(listOf(accent, MaterialTheme.colorScheme.background)))
                .drawBehind {
                    // soft light of the cover's brightest colour behind the record
                    drawCircle(
                        Brush.radialGradient(listOf(glow.copy(alpha = 0.22f), Color.Transparent), Offset(size.width / 2, size.height * 0.32f), size.minDimension * 0.7f),
                        size.minDimension * 0.7f, Offset(size.width / 2, size.height * 0.32f),
                    )
                },
        ) {
            val landscape = maxWidth > maxHeight
            if (landscape) {
                Row(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    TickingTurntable(design, track, st.isPlaying, st.track?.durationMs ?: 0L, settings.rpm, settings.showTonearm, Modifier.weight(1f).fillMaxSize())
                    Column(Modifier.weight(1f).padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Spacer(Modifier.height(56.dp))
                        TrackInfo(st.appLabel, track?.title, track?.artist, track?.album) { MediaHub.openPlayer(context) }
                    }
                }
            } else {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(64.dp))
                    if (!st.hasPermission) PermissionCard()
                    TickingTurntable(design, track, st.isPlaying, st.track?.durationMs ?: 0L, settings.rpm, settings.showTonearm, Modifier.fillMaxWidth().widthIn(max = 520.dp))
                    Spacer(Modifier.height(8.dp))
                    TrackInfo(st.appLabel, track?.title, track?.artist, track?.album) { MediaHub.openPlayer(context) }
                    if (st.hasPermission && track == null) {
                        Text(
                            "Starte Musik in Spotify, YouTube Music, Deezer oder einer anderen App – Vinyla legt automatisch die Platte auf.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                    // room for the floating dock
                    Spacer(Modifier.height(200.dp))
                }
            }
        }

        // --- floating glass on top ---
        ProvideGlass(backdrop) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val landscape = maxWidth > maxHeight
                TopActions(fullscreen, onToggleFullscreen, onShare, look, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp))
                ConsoleDock(
                    isPlaying = st.isPlaying,
                    durationMs = track?.durationMs ?: 0L,
                    canSeek = st.canSeek,
                    position = position,
                    look = look,
                    glow = glow,
                    sleepOn = app.vynl.music.SleepTimer.endAt.collectAsStateWithLifecycle().value != null,
                    onSleep = { sleepOpen = true },
                    onDeko = onToggleFullscreen,
                    modifier = Modifier
                        .align(if (landscape) Alignment.BottomEnd else Alignment.BottomCenter)
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                        .then(if (landscape) Modifier.fillMaxWidth(0.5f) else Modifier)
                        .widthIn(max = 560.dp)
                        .fillMaxWidth(),
                )
                SleepTimerSheet(sleepOpen, { sleepOpen = false }, look, accent = glow)
            }
        }
    }
}

/** The record, with the tonearm following the song - it only needs the position every 2 seconds. */
@Composable
private fun TickingTurntable(
    design: app.vynl.data.VinylDesign, track: app.vynl.music.Track?, isPlaying: Boolean, durationMs: Long, rpm: Float,
    showTonearm: Boolean, modifier: Modifier,
) {
    var now by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
    LaunchedEffect(isPlaying) {
        while (true) {
            now = android.os.SystemClock.elapsedRealtime()
            if (!isPlaying) break
            delay(2_000)
        }
    }
    val pos = MediaHub.state.value.currentPosition(now)
    val progress = if (durationMs > 0) pos.toFloat() / durationMs else 0f
    Turntable(
        design, track?.art, track?.title, isPlaying, progress, rpm, showTonearm, modifier,
        onTap = { MediaHub.playPause() },
        onSwipe = { d -> if (d > 0) MediaHub.next() else MediaHub.previous() },
        labelArtist = track?.artist,
    )
}

/**
 * The floating console: elastic scrubber on top, below it the sleep timer, back, play/pause (with a soft
 * glow in the cover's brightest colour), ahead and the deco mode. Corners are concentric: the outer
 * buttons sit 10 dp inside the 32 dp dock, so they get 22 dp corners.
 */
@Composable
private fun ConsoleDock(
    isPlaying: Boolean,
    durationMs: Long,
    canSeek: Boolean,
    position: () -> Long,
    look: GlassLook,
    glow: Color,
    sleepOn: Boolean,
    onSleep: () -> Unit,
    onDeko: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides look.content) {
        GlassSurface(modifier.testTag("consoleDock"), look = look, cornerRadius = GlassTokens.DockRadius) {
            Column(Modifier.padding(GlassTokens.DockPadding)) {
                ElasticScrubber(
                    durationMs = durationMs, canSeek = canSeek, isPlaying = isPlaying, position = position,
                    onSeek = { MediaHub.seekTo(it) }, glow = glow, content = look.content,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                )
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    GlassIconButton(
                        Icons.Rounded.Bedtime, "Schlaf-Timer", onSleep, size = 52.dp, corner = GlassTokens.InnerRadius,
                        look = look, filled = true, active = sleepOn,
                    )
                    Spacer(Modifier.weight(1f))
                    GlassIconButton(Icons.Rounded.SkipPrevious, "Zurück", { MediaHub.previous() }, size = 56.dp, iconSize = 34.dp, look = look)
                    Spacer(Modifier.width(10.dp))
                    PlayPauseButton(isPlaying, glow)
                    Spacer(Modifier.width(10.dp))
                    GlassIconButton(Icons.Rounded.SkipNext, "Weiter", { MediaHub.next() }, size = 56.dp, iconSize = 34.dp, look = look)
                    Spacer(Modifier.weight(1f))
                    GlassIconButton(
                        Icons.Rounded.Fullscreen, "Deko-Modus", onDeko, size = 52.dp, corner = GlassTokens.InnerRadius,
                        look = look, filled = true,
                    )
                }
            }
        }
    }
}

/** Big white play button; while music plays a soft light in the cover colour breathes behind it. */
@Composable
private fun PlayPauseButton(isPlaying: Boolean, glow: Color) {
    val pulse = remember { androidx.compose.animation.core.Animatable(0f) }
    val strength = remember { androidx.compose.animation.core.Animatable(if (isPlaying) 1f else 0.35f) }
    LaunchedEffect(isPlaying) {
        launch { strength.animateTo(if (isPlaying) 1f else 0.35f, Springs.calm()) }
        if (isPlaying) while (true) {
            pulse.animateTo(1f, androidx.compose.animation.core.tween(1600, easing = androidx.compose.animation.core.FastOutSlowInEasing))
            pulse.animateTo(0f, androidx.compose.animation.core.tween(1600, easing = androidx.compose.animation.core.FastOutSlowInEasing))
        } else pulse.animateTo(0f, Springs.calm())
    }
    Box(
        Modifier.size(68.dp)
            .drawBehind {
                val s = strength.value
                val r = size.minDimension * (0.95f + 0.18f * pulse.value)
                drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = 0.55f * s), glow.copy(alpha = 0.18f * s), Color.Transparent), center, r), r, center)
            }
            .pressable({ MediaHub.playPause() }, CircleShape, PressFeel.CONFIRM, label = "Play/Pause")
            .clip(CircleShape)
            .background(Color.White),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.animation.AnimatedContent(
            isPlaying,
            transitionSpec = {
                (androidx.compose.animation.scaleIn(Springs.press(), initialScale = 0.6f) + androidx.compose.animation.fadeIn()) togetherWith
                    (androidx.compose.animation.scaleOut(Springs.press(), targetScale = 0.6f) + androidx.compose.animation.fadeOut())
            },
            label = "pp",
        ) { playing ->
            Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/Pause", Modifier.size(38.dp), tint = Color(0xFF111114))
        }
    }
}

@Composable
private fun TopActions(fullscreen: Boolean, onToggleFullscreen: () -> Unit, onShare: () -> Unit, look: GlassLook, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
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
            androidx.compose.material3.FilledTonalButton(onClick = onToggleFullscreen, modifier = Modifier.focusRing()) {
                Icon(Icons.Rounded.Fullscreen, null, Modifier.size(18.dp))
                Text(" Deko-Modus")
            }
        } else {
            // phone: to the TV (find it, remote, style live)
            var castOpen by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            val live by app.vynl.data.TvLink.live.collectAsStateWithLifecycle()
            if (castOpen) PhoneTvDialog { castOpen = false }
            Row(Modifier.liquidGlass(look, RoundedCornerShape(50)).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                GlassIconButton(Icons.Rounded.LibraryMusic, "Plattenkiste", { playOpen = true }, size = 42.dp, iconSize = 22.dp, look = look)
                GlassIconButton(Icons.Rounded.Cast, "Auf den Fernseher", { castOpen = true }, size = 42.dp, iconSize = 22.dp, look = look, active = live)
                GlassIconButton(Icons.Rounded.Share, "Teilen", onShare, size = 42.dp, iconSize = 22.dp, look = look)
            }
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

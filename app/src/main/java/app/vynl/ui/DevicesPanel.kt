package app.vynl.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TabletAndroid
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.vynl.data.TvLink
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Icon and colour per kind of device. */
internal fun TvLink.Kind.icon(): ImageVector = when (this) {
    TvLink.Kind.PHONE -> Icons.Rounded.PhoneAndroid
    TvLink.Kind.TABLET -> Icons.Rounded.TabletAndroid
    TvLink.Kind.TV -> Icons.Rounded.Tv
    TvLink.Kind.PC -> Icons.Rounded.Computer
}

internal fun TvLink.Kind.tint(): Color = when (this) {
    TvLink.Kind.PHONE -> Ios.Blue
    TvLink.Kind.TABLET -> Ios.Indigo
    TvLink.Kind.TV -> Ios.Purple
    TvLink.Kind.PC -> Ios.Teal
}

/**
 * "Geräte": every Vinyla in the Wi-Fi, tap = connect (it glows for a moment), then a small remote for it:
 * cover, swipe for next / back, pause, seek, send the style once or live, and "Musik überall".
 * Works with fingers and with the TV remote (every part can be focused and shows a ring).
 */
@Composable
fun DevicesCard(modifier: Modifier = Modifier) {
    val screens by TvLink.screens.collectAsStateWithLifecycle()
    val chosen by TvLink.chosenFlow.collectAsStateWithLifecycle()
    val state by TvLink.tvState.collectAsStateWithLifecycle()
    val live by TvLink.live.collectAsStateWithLifecycle()
    val follow by TvLink.follow.collectAsStateWithLifecycle()
    val context = LocalContext.current
    DisposableEffect(Unit) {
        TvLink.startSearch()
        onDispose { TvLink.stopSearch() }
    }
    val target = screens.firstOrNull { it.name == chosen } ?: screens.firstOrNull { it.kind == TvLink.Kind.TV }
    // ask the connected device what it plays, now and then
    LaunchedEffect(target?.name) {
        while (target != null) { TvLink.poll(); delay(1_500) }
    }
    // the row that was just connected glows once
    var glowName by remember { mutableStateOf<String?>(null) }
    var glowAt by remember { mutableLongStateOf(0L) }

    val list: @Composable () -> Unit = {
        IosGroup(header = "Im WLAN gefunden", footer = "Dieses Gerät: ${TvLink.myKind(context).label}" +
            runCatching { " · " + TvLink.myName() }.getOrDefault("") + ". Vinyla muss auf den anderen Geräten einmal geöffnet sein.") {
            if (screens.isEmpty()) SearchingRow()
            screens.forEach { s ->
                key(s.name) {
                    DeviceRow(s, selected = s.name == target?.name, state = state.takeIf { s.name == target?.name },
                        glow = if (glowName == s.name) glowAt else 0L) {
                        TvLink.connect(s); glowName = s.name; glowAt = System.nanoTime()
                    }
                }
            }
        }
    }
    val remote: @Composable () -> Unit = {
        AnimatedVisibility(target != null, enter = fadeIn() + scaleIn(initialScale = 0.96f), exit = fadeOut() + scaleOut(targetScale = 0.96f)) {
            val t = target ?: return@AnimatedVisibility
            Column {
                RemoteCard(t, state)
                IosGroup(header = "Stil", footer = "Live: Was du hier an Platte, Farben, Lyrics, Uhr oder Hintergrund änderst, ändert sich sofort auch auf „${t.label}“.") {
                    var sent by remember { mutableStateOf<String?>(null) }
                    IosRow(Icons.Rounded.Send, Ios.Pink, "Meinen Stil jetzt senden", value = sent, modifier = Modifier.testTag("sendStyle"),
                        onClick = { sent = "…"; TvLink.sendStyle(toast = true) { ok -> sent = if (ok) "✓ gesendet" else "nicht erreicht" } })
                    IosToggleRow(Icons.Rounded.Palette, Ios.Orange, "Stil live mitschicken", checked = live, modifier = Modifier.testTag("liveStyle")) { TvLink.setLive(it) }
                }
                IosGroup(header = "Musik überall", footer = "Zeigt hier denselben Song wie auf „${t.label}“ – Wischen, Pause und Spulen steuern dann dort.") {
                    IosToggleRow(Icons.Rounded.Sync, Ios.Green, "Song von „${t.label}“ hier zeigen", checked = follow, modifier = Modifier.testTag("followDevice")) { TvLink.setFollow(it) }
                }
                if (t.kind == TvLink.Kind.TV) IosGroup(header = "Fernseher") {
                    IosRow(Icons.Rounded.Visibility, Ios.Purple, "Vinyla am TV zeigen", sub = "Auch über YouTube", onClick = { TvLink.command("show") })
                    IosRow(Icons.Rounded.VisibilityOff, Ios.Gray, "Ausblenden", onClick = { TvLink.command("hide") })
                }
            }
        }
    }
    // wide (tablet across, TV, PC-sized windows): list left, remote right - everything in view at once
    BoxWithConstraints(modifier.fillMaxWidth().testTag("devices")) {
        val wide = maxWidth >= 760.dp
        Column {
            DevicesHeader(searching = screens.isEmpty())
            if (wide) Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Column(Modifier.weight(1f)) { list() }
                Column(Modifier.weight(1.15f)) { remote() }
            } else { list(); remote() }
        }
    }
}

/** Two rings that keep spreading out while looking for devices. */
@Composable
private fun Radar() {
    val pulse = rememberInfiniteTransition(label = "radar")
    val p by pulse.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "p")
    Box(Modifier.size(44.dp).drawBehind {
        for (k in 0..1) {
            val q = (p + k * 0.5f) % 1f
            drawCircle(Ios.Blue.copy(alpha = (1f - q) * 0.5f), radius = size.minDimension * (0.3f + q * 0.5f), style = Stroke(1.5.dp.toPx()))
        }
    })
}

/** Big title with a radar that pulses while looking for devices. */
@Composable
private fun DevicesHeader(searching: Boolean) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            if (searching && PreviewSpin.on) Radar()
            Box(Modifier.size(30.dp).clip(SquircleShape).background(Brush.verticalGradient(listOf(Color(0xFF3A8DFF), Ios.Indigo))), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Wifi, null, Modifier.size(19.dp), tint = Color.White)
            }
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text("Geräte", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text("Handy, Tablet, Fernseher und PC im selben WLAN", color = Ios.Secondary, fontSize = 13.sp)
        }
    }
}

@Composable
private fun SearchingRow() {
    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(Modifier.size(20.dp), color = Ios.Blue, strokeWidth = 2.dp)
        Spacer(Modifier.width(14.dp))
        Text("Suche Vinyla im WLAN …\nAndere Geräte an, Vinyla dort einmal geöffnet und alle im selben WLAN?",
            color = Ios.Secondary, fontSize = 14.sp, lineHeight = 19.sp)
    }
}

/** One device: kind tile, name, what plays there; a soft light runs around it when it was just connected. */
@Composable
private fun DeviceRow(s: TvLink.Screen, selected: Boolean, state: TvLink.TvState?, glow: Long, onClick: () -> Unit) {
    val g = remember { Animatable(0f) }
    LaunchedEffect(glow) {
        if (glow != 0L) { g.snapTo(1f); g.animateTo(0f, tween(1400, easing = FastOutSlowInEasing)) }
    }
    val sub = buildString {
        append(s.kind.label)
        if (state?.title != null) append(if (state.playing) "  ▶ " else "  ❚❚ ").append(state.title)
        else if (selected) append(" · verbunden")
    }
    Box(Modifier.drawBehind {
        if (g.value > 0.01f) drawRoundRect(
            Brush.horizontalGradient(listOf(s.kind.tint().copy(alpha = 0.55f * g.value), Color.Transparent, s.kind.tint().copy(alpha = 0.35f * g.value))),
        )
    }) {
        IosRow(s.kind.icon(), s.kind.tint(), s.label, sub = sub, modifier = Modifier.testTag("device_${s.label}"), onClick = onClick, trailing = {
            if (selected) Icon(Icons.Rounded.CheckCircle, "Verbunden", Modifier.size(24.dp), tint = Ios.Green)
        })
    }
}

/** The remote for the connected device: cover (swipe it), song, progress, buttons. */
@Composable
private fun RemoteCard(t: TvLink.Screen, st: TvLink.TvState?) {
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val drag = remember { Animatable(0f) }
    var now by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
    LaunchedEffect(st?.playing) { while (st?.playing == true) { now = android.os.SystemClock.elapsedRealtime(); delay(500) } }
    val pos = st?.position(now) ?: 0L
    val dur = st?.durationMs ?: 0L
    IosGroup(header = "Fernbedienung · ${t.label}") {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(
                Modifier.fillMaxWidth().testTag("remoteSwipe").pointerSwipe(
                    onDrag = { dx -> scope.launch { drag.snapTo((drag.value + dx).coerceIn(-240f, 240f)) } },
                    onEnd = {
                        val d = drag.value
                        if (abs(d) > 90f) { haptics.confirm(); TvLink.command(if (d < 0) "next" else "previous") }
                        scope.launch { drag.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 380f)) }
                    },
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(84.dp).graphicsLayer { translationX = drag.value * 0.5f; rotationZ = drag.value / 40f }
                    .clip(RoundedCornerShape(16.dp)).background(Brush.linearGradient(listOf(t.kind.tint(), Color(0xFF1C1C1E)))),
                    contentAlignment = Alignment.Center) {
                    val art = st?.art
                    if (art != null) Image(art.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else Icon(t.kind.icon(), null, Modifier.size(34.dp), tint = Color.White.copy(alpha = 0.85f))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f).graphicsLayer { alpha = 1f - (abs(drag.value) / 400f) }) {
                    Text(st?.title ?: "Dort läuft gerade nichts", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(listOfNotNull(st?.artist, st?.app).joinToString(" · ").ifEmpty { t.kind.label }, color = Ios.Secondary, fontSize = 14.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("← wischen = nächster Song →", color = Ios.Secondary.copy(alpha = 0.7f), fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
            // progress
            Box(Modifier.fillMaxWidth().padding(top = 14.dp).height(4.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.14f))) {
                val f = if (dur > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f
                Box(Modifier.fillMaxWidth(f).height(4.dp).clip(RoundedCornerShape(50)).background(Color.White))
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Text(fmt(pos), color = Ios.Secondary, fontSize = 11.sp)
                Spacer(Modifier.weight(1f))
                Text(if (dur > 0) "-" + fmt(dur - pos) else "", color = Ios.Secondary, fontSize = 11.sp)
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                RoundKey(Icons.Rounded.Replay10, "10 s zurück", Modifier.testTag("remoteBack10")) { TvLink.command("seek", -10_000) }
                RoundKey(Icons.Rounded.SkipPrevious, "Zurück", Modifier.testTag("remotePrev")) { TvLink.command("previous") }
                RoundKey(if (st?.playing == true) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Pause", Modifier.testTag("remotePlay"), big = true) { TvLink.command("playPause") }
                RoundKey(Icons.Rounded.SkipNext, "Weiter", Modifier.testTag("remoteNext")) { TvLink.command("next") }
                RoundKey(Icons.Rounded.Forward10, "10 s vor", Modifier.testTag("remoteFwd10")) { TvLink.command("seek", 10_000) }
            }
        }
    }
}


@Composable
private fun RoundKey(icon: ImageVector, label: String, modifier: Modifier = Modifier, big: Boolean = false, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    val size = if (big) 60.dp else 46.dp
    Box(
        modifier.size(size).focusRing(CircleShape, if (big) Ios.Blue else Color.White).clip(CircleShape)
            .background(if (big) Color.White else Color.White.copy(alpha = 0.1f))
            .clickable { haptics.tap(); onClick() },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, Modifier.size(if (big) 32.dp else 24.dp), tint = if (big) Color.Black else Color.White) }
}

private fun Modifier.pointerSwipe(onDrag: (Float) -> Unit, onEnd: () -> Unit): Modifier =
    pointerInput(Unit) { detectHorizontalDragGestures(onDragEnd = onEnd, onDragCancel = onEnd) { c, dx -> c.consume(); onDrag(dx) } }

/** The "Geräte" window - from the cast button on the record screen and in the player, without the settings. */
@Composable
fun DevicesDialog(onDismiss: () -> Unit) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.padding(vertical = 20.dp).widthIn(max = 940.dp).fillMaxWidth(0.94f).clip(RoundedCornerShape(30.dp)).background(Color.Black)
            .border(0.5.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(30.dp))) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(14.dp)) {
                DevicesCard()
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End).padding(top = 8.dp).focusRing()) { Text("Fertig", color = Ios.Blue, fontSize = 17.sp) }
            }
        }
    }
}

/**
 * When another device connects to this one: a soft coloured light along the screen edge and a small pill
 * "Handy von Sara ist verbunden" - fades out by itself after a moment.
 */
@Composable
fun BoxScope.ConnectGlow() {
    val greet by TvLink.greet.collectAsStateWithLifecycle()
    val a = remember { Animatable(0f) }
    var shown by remember { mutableStateOf<TvLink.Greet?>(null) }
    LaunchedEffect(greet?.at) {
        val gr = greet ?: return@LaunchedEffect
        shown = gr
        a.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
        delay(1600)
        a.animateTo(0f, tween(900))
    }
    val gr = shown ?: return
    if (a.value <= 0.01f) return
    val tint = gr.kind?.tint() ?: Ios.Blue
    Box(Modifier.matchParentSize().drawBehind {
        val w = 26.dp.toPx() * a.value
        drawRect(Brush.verticalGradient(listOf(tint.copy(alpha = 0.55f * a.value), Color.Transparent), endY = w * 3))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, tint.copy(alpha = 0.55f * a.value)), startY = size.height - w * 3))
        drawRect(Brush.horizontalGradient(listOf(tint.copy(alpha = 0.4f * a.value), Color.Transparent), endX = w * 2))
        drawRect(Brush.horizontalGradient(listOf(Color.Transparent, tint.copy(alpha = 0.4f * a.value)), startX = size.width - w * 2))
    })
    Row(
        Modifier.align(Alignment.TopCenter).padding(top = 18.dp).graphicsLayer { alpha = a.value; translationY = (1f - a.value) * -40f }
            .clip(RoundedCornerShape(50)).background(Color(0xE61C1C1E)).border(0.5.dp, tint.copy(alpha = 0.6f), RoundedCornerShape(50))
            .padding(horizontal = 16.dp, vertical = 9.dp).testTag("connectGlow"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(gr.kind?.icon() ?: Icons.Rounded.Wifi, null, Modifier.size(18.dp), tint = tint)
        Spacer(Modifier.width(8.dp))
        Text("${gr.name} ist verbunden", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

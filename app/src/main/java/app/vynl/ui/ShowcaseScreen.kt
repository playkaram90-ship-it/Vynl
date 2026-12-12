package app.vynl.ui

import app.vynl.ui.glass.ProvideGlass
import app.vynl.ui.glass.glassSource
import app.vynl.ui.glass.liquidGlass
import app.vynl.ui.glass.rememberGlassBackdrop
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.platform.testTag
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Gif
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.Refresh
import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.ui.graphics.toArgb
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.automirrored.rounded.ManageSearch
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.vynl.data.BgMode
import app.vynl.data.DesignStore
import app.vynl.data.MAX_RPM
import app.vynl.data.MIN_RPM
import app.vynl.data.Prefs
import app.vynl.data.matchAll
import kotlinx.coroutines.launch
import app.vynl.data.SpinSpeed
import app.vynl.lyrics.LyricsRepo
import app.vynl.music.MediaHub
import app.vynl.music.Track
import app.vynl.render.ColorUtil
import app.vynl.render.VinylRenderer
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Background colour for a cover in the given mode. */
fun backdropColor(mode: BgMode, art: Bitmap?): Int {
    val dom = ColorUtil.palette(art).firstOrNull() ?: 0xFF8A8A8A.toInt()
    return when (mode) {
        BgMode.COVER_LIGHT, BgMode.BLUR -> if (art == null) 0xFFE4E1DC.toInt() else ColorUtil.pastel(dom)
        BgMode.COVER_DARK -> if (art == null) 0xFF1C1A18.toInt() else ColorUtil.darkTint(dom, 0.2f)
        BgMode.BLACK -> 0xFF000000.toInt()
        BgMode.WHITE -> 0xFFF4F3F1.toInt()
        BgMode.PHOTO -> app.vynl.data.PhotoBg.tone()
        BgMode.VIDEO, BgMode.MESH -> if (art == null) 0xFF17141E.toInt() else ColorUtil.darkTint(dom, 0.24f)
        else -> app.vynl.render.Backdrops.tone(mode, art)
    }
}

private fun blurred(art: Bitmap): Bitmap {
    val tiny = Bitmap.createScaledBitmap(art, 8, 8, true)
    val mid = Bitmap.createScaledBitmap(tiny, 32, 32, true)
    return Bitmap.createScaledBitmap(mid, 256, 256, true)
}

/** Rotation that spins up / slows down like a real platter. */
@Composable
fun rememberSpin(isPlaying: Boolean, rpm: Float): State<Float> {
    val angle = remember { mutableFloatStateOf(0f) }
    // motor: quick at first, then settles at speed - stop: the platter coasts out evenly in about a second
    val spin = animateFloatAsState(
        if (isPlaying) 1f else 0f,
        if (isPlaying) tween(750, easing = androidx.compose.animation.core.LinearOutSlowInEasing) else tween(1050, easing = androidx.compose.animation.core.LinearEasing),
        label = "spin",
    )
    val spinState = rememberUpdatedState(spin)
    val rpmState = rememberUpdatedState(rpm)
    LaunchedEffect(isPlaying) {
        var last = 0L
        while (isActive) {
            val keep = withFrameNanos { t ->
                if (last != 0L) angle.floatValue = (angle.floatValue + (t - last) / 1e9f * rpmState.value * 6f * spinState.value.value) % 360f
                last = t
                isPlaying || spinState.value.value > 0.01f
            }
            if (!keep) break
        }
    }
    return angle
}

/** Where the tonearm is on screen, to grab it with a finger. */
private class ArmGeometry(val cx: Float, val cy: Float, val r: Float, val vertical: Boolean, private val angleState: State<Float>) {
    val angle: Float get() = angleState.value
    private val px get() = cx + r * 1.08f
    private val py get() = cy - r * 0.9f
    private val len get() = r * 1.55f

    /** Undo the 90° turn of the arm in portrait layout. */
    private fun local(p: Offset): Offset = if (!vertical) p else Offset(cx + (p.y - cy), cy - (p.x - cx))

    fun angleAt(p: Offset): Float {
        val q = local(p)
        return Math.toDegrees(atan2((px - q.x).toDouble(), (q.y - py).toDouble())).toFloat()
    }

    fun hit(p: Offset): Boolean {
        val q = local(p)
        val rad = Math.toRadians(angle.toDouble())
        val dx = -sin(rad).toFloat()
        val dy = cos(rad).toFloat()
        val vx = q.x - px
        val vy = q.y - py
        val t = vx * dx + vy * dy
        if (t < r * 0.35f || t > len * 1.2f) return false
        return abs(vx * dy - vy * dx) < r * 0.24f
    }
}

private const val ON_RECORD = 15f

private enum class Panel { NONE, SPEED, DESIGN, EDIT, LYRICS, LAYOUT, BACKGROUND, CLOCK, EFFECTS, ARRANGE, PHOTO, LOOKS, CONSOLE }

/** Where record and cover are, to know what two fingers are resizing. */
private class SceneHit(val cx: Float, val cy: Float, val r: Float, val left: Float, val top: Float, val right: Float, val bottom: Float, val discOnTop: Boolean)

/**
 * The "deco" view: album sleeve with the record sliding out and spinning, colours taken from the cover.
 * The tonearm can be grabbed: put it on the record to play (where you drop it = position in the song),
 * lift it off to pause.
 */
@Composable
fun ShowcaseScreen(interactive: Boolean = true, onOpenMenu: () -> Unit = {}) {
    // The scene is laid out by hand (record left, lyrics right, buttons in their corners). On a device set to
    // Arabic or another right-to-left language Android would mirror only parts of it - the lyrics then landed on
    // the cover. So the scene always uses left-to-right; Arabic lyrics themselves still read right to left.
    CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
        Box(Modifier.fillMaxSize()) {
            ShowcaseContent(interactive, onOpenMenu)
            // another Vinyla just connected: short glow along the edges
            ConnectGlow()
        }
    }
}

@Composable
private fun ShowcaseContent(interactive: Boolean, onOpenMenu: () -> Unit) {
    var ytLinkOpen by remember { mutableStateOf(false) }
    if (ytLinkOpen) YoutubeLinkDialog { ytLinkOpen = false }
    var castOpen by remember { mutableStateOf(false) }
    if (castOpen) PhoneTvDialog { castOpen = false }
    val castLive by app.vynl.data.TvLink.live.collectAsStateWithLifecycle()
    val castFollow by app.vynl.data.TvLink.follow.collectAsStateWithLifecycle()
    val ytStatus by app.vynl.music.YtLounge.status.collectAsStateWithLifecycle()
    val st by MediaHub.state.collectAsStateWithLifecycle()
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val designs by DesignStore.designs.collectAsStateWithLifecycle()
    val lyrics by LyricsRepo.state.collectAsStateWithLifecycle()
    val design = designs.firstOrNull { it.id == settings.selectedDesignId } ?: designs.first()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    // --- track change: record slides into the sleeve, sleeve swaps, record slides out again ---
    var shown by remember { mutableStateOf<Track?>(st.track) }
    val slide = remember { Animatable(0f) }
    val latest = rememberUpdatedState(st.track)
    LaunchedEffect(st.track?.key) {
        if (shown?.key != latest.value?.key && slide.value > 0.05f) slide.animateTo(0f, tween(500, easing = FastOutSlowInEasing))
        shown = latest.value
        delay(150)
        slide.animateTo(1f, tween(1100, easing = FastOutSlowInEasing))
    }
    val track = if (shown?.key == st.track?.key) st.track else shown
    val art = track?.art

    // "Neuer Look bei jedem Lied": the same song always gets the same look
    LaunchedEffect(st.track?.key, settings.autoLook) {
        val t = st.track
        if (settings.autoLook && t != null) surprise(t.art, app.vynl.data.StatsStore.songKey(t.title, t.artist).hashCode().toLong(), perSong = true)
    }

    // several own photos: another one for every new song
    LaunchedEffect(st.track?.key) {
        val t = st.track ?: return@LaunchedEffect
        val s0 = Prefs.settings.value
        if (s0.photoRotate && s0.bgMode == BgMode.PHOTO && app.vynl.data.PhotoBg.count() > 1) {
            app.vynl.data.PhotoBg.selectRandom(kotlin.random.Random(app.vynl.data.StatsStore.songKey(t.title, t.artist).hashCode()))
        }
    }

    // "Uhr passt sich jedem Lied an": a fitting clock style per song (same song = same style)
    LaunchedEffect(st.track?.key, settings.clockAuto) {
        val t = st.track
        if (settings.clockAuto && t != null) clockStyleFor(app.vynl.data.StatsStore.songKey(t.title, t.artist).hashCode().toLong())
    }

    LaunchedEffect(settings.showLyrics, st.track?.key) {
        if (settings.showLyrics) st.track.let { LyricsRepo.request(it?.title, it?.artist, it?.album, it?.durationMs ?: 0) }
    }

    // playback position, updated often enough for karaoke
    // (kept in its own state and only read where it is needed - reading it up here rebuilt the whole screen 10x a second)
    val nowState = remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
    LaunchedEffect(st.isPlaying, settings.showLyrics) {
        while (isActive) {
            nowState.longValue = android.os.SystemClock.elapsedRealtime()
            if (!st.isPlaying) break
            delay(if (settings.showLyrics) 100 else 1000)
        }
    }
    val duration = track?.durationMs ?: 0L
    // the tonearm only needs a rough song progress: changes at most 200 times per song
    val progress by remember(duration, st) {
        derivedStateOf { if (duration > 0) ((st.currentPosition(nowState.longValue).toFloat() / duration).coerceIn(0f, 1f) * 200f).toInt() / 200f else 0f }
    }
    val backdrop = rememberGlassBackdrop(settings.glassBlur)

    val bgTarget = Color(backdropColor(settings.bgMode, art))
    val bg by animateColorAsState(bgTarget, tween(1200), label = "bg")
    val blur = remember(art, settings.bgMode) { if (settings.bgMode == BgMode.BLUR && art != null) blurred(art).asImageBitmap() else null }
    val onBg = if (bg.luminance() > 0.5f && blur == null) Color(0xFF1A1A1A) else Color.White

    // Schlaf-Modus: the record gets slower and slower (down to a quarter) while the evening goes on
    val dream by app.vynl.music.SleepTimer.dream.collectAsStateWithLifecycle()
    var dreamNow by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
    LaunchedEffect(dream) { while (dream != null) { dreamNow = android.os.SystemClock.elapsedRealtime(); delay(2_000) } }
    val dreamP = dream?.progress(dreamNow) ?: 0f
    // Nachtuhr: dark room, the clock glides big into the middle
    val standOn by NightClock.on.collectAsStateWithLifecycle()
    val standP by animateFloatAsState(if (standOn) 1f else 0f, tween(if (standOn) 1300 else 800, easing = FastOutSlowInEasing), label = "stand")
    var clockRect by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    val angle by rememberSpin(st.isPlaying, settings.rpm * (1f - 0.75f * dreamP))

    // music light: real loudness when allowed, otherwise a gentle pulse
    val vizOn = settings.visualizer != app.vynl.data.Visualizer.OFF
    val useReal = vizOn && settings.realBeat && app.vynl.music.BeatHub.hasPermission(context)
    androidx.compose.runtime.DisposableEffect(useReal) {
        if (useReal) app.vynl.music.BeatHub.acquire(context)
        onDispose { if (useReal) app.vynl.music.BeatHub.release() }
    }
    val realWorking by app.vynl.music.BeatHub.working.collectAsStateWithLifecycle()
    val realBands by app.vynl.music.BeatHub.bands.collectAsStateWithLifecycle()
    var vizTime by remember { mutableLongStateOf(0L) }
    LaunchedEffect(vizOn, st.isPlaying) {
        while (vizOn && isActive) { withFrameNanos { vizTime = it / 1_000_000 } }
    }
    // the leading picture for every "passend" colour: your own photo when it is the background, otherwise the cover
    val photoVer by app.vynl.data.PhotoBg.version.collectAsStateWithLifecycle()
    val leadArt = remember(art, settings.bgMode, photoVer, settings.colorFromCover) {
        if (settings.bgMode == BgMode.PHOTO && app.vynl.data.PhotoBg.has() && !(settings.colorFromCover && art != null)) app.vynl.data.PhotoBg.thumb(app.vynl.data.PhotoBg.current, 160, 160) ?: art else art
    }
    val frameColor = remember(leadArt, settings.autoMatch, settings.frameColor, onBg) {
        if (!settings.autoMatch || leadArt == null) settings.frameColor else {
            val pal = ColorUtil.palette(leadArt, 4)
            val accent = pal.maxByOrNull { ColorUtil.saturation(it) } ?: ColorUtil.dominant(leadArt)
            if (onBg.red < 0.5f) ColorUtil.pastel(accent) else ColorUtil.darkTint(accent, 0.35f)
        }
    }
    val vizAccent = remember(leadArt, settings.vizColorMode, settings.vizColor) { vizColors(leadArt, settings.vizColorMode, settings.vizColor) }
    val dustBmp = remember(settings.dust) { if (settings.dust > 0.01f) VinylRenderer.renderDust(1024, settings.dust).asImageBitmap() else null }
    val lyricsLook = rememberLyricsLook(settings, leadArt, onBg)

    // --- tonearm: follows playback, unless the user is holding it ---
    var armDrag by remember { mutableStateOf<Float?>(null) }
    var armHold by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(armHold) { if (armHold != null) { delay(1600); armHold = null } }
    val armAuto = if (slide.value > 0.95f) armAngle(st.isPlaying, progress) else -3f
    val armTarget = armDrag ?: armHold ?: armAuto
    // a real arm swings in and settles with a little bounce; read only while drawing (no rebuild per frame)
    val armAnim = animateFloatAsState(armTarget, if (armDrag != null) snap() else spring(dampingRatio = 0.6f, stiffness = 45f), label = "arm")
    val arm by armAnim

    // gentle drift so nothing burns into OLED screens
    var drift by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current
    LaunchedEffect(Unit) {
        val amp = with(density) { 8.dp.toPx() }
        while (isActive) {
            val t = System.currentTimeMillis() / 1000.0
            drift = Offset((sin(t / 97.0) * amp).toFloat(), (cos(t / 131.0) * amp).toFloat())
            delay(15_000)
        }
    }

    var controls by remember { mutableStateOf(false) }
    var panel by remember { mutableStateOf(Panel.NONE) }
    // panels opened by tapping something while arranging: open on the colour tab, with a way back
    var fromArrange by remember { mutableStateOf(false) }
    var lastCat by remember { mutableStateOf(Panel.DESIGN) }
    var startTab by remember { mutableIntStateOf(0) }
    fun openFromArrange(p: Panel, tab: Int) { startTab = tab; fromArrange = true; panel = p }
    LaunchedEffect(panel) { if (panel == Panel.ARRANGE || panel == Panel.NONE) { fromArrange = false; startTab = 0 } }
    var poke by remember { mutableIntStateOf(0) }
    var searchOpen by remember { mutableStateOf(false) }
    var playOpen by remember { mutableStateOf(false) }
    if (playOpen) CrateDialog { playOpen = false }
    if (searchOpen) LyricsSearchDialog(st.track?.title, st.track?.artist, { searchOpen = false }, duration)
    // lyrics as a picture for friends: null = closed, -1 = open without a chosen line
    var lyricsShareAt by remember { mutableStateOf<Int?>(null) }
    val shareLines = lyricsLines(lyrics)
    lyricsShareAt?.let { at ->
        LyricsShareDialog(shareLines, at.takeIf { it >= 0 }, st.track?.title ?: "", st.track?.artist ?: "", st.track?.art, design) { lyricsShareAt = null }
    }
    // comes by itself on the charger when nobody touches the screen for 1½ minutes (in the screensaver after 20 s)
    val (charging, _) = rememberCharging()
    val landscapeNow = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    LaunchedEffect(settings.standAuto, charging, controls, poke, panel, interactive, landscapeNow) {
        // lying sideways on the charger (on the night stand): a bit sooner
        if (settings.standAuto && !Tv.isTv(context) && (charging || !interactive) && !controls && panel == Panel.NONE) {
            delay(if (!interactive) 20_000 else if (landscapeNow) 45_000 else 90_000); NightClock.show()
        }
    }
    LaunchedEffect(standOn) { if (standOn) { controls = false; panel = Panel.NONE } }
    LaunchedEffect(controls, poke, panel) { if (controls && panel != Panel.ARRANGE && panel != Panel.PHOTO) { delay(when (panel) { Panel.NONE -> if (Tv.isTv(context)) 3500 else 8000; Panel.EDIT, Panel.LYRICS, Panel.LAYOUT, Panel.BACKGROUND, Panel.CLOCK, Panel.EFFECTS, Panel.LOOKS, Panel.CONSOLE -> 25000; else -> 9000 }); controls = false; panel = Panel.NONE } }

    // layout values glide instead of jumping
    // while arranging with the fingers everything follows directly, otherwise it glides
    val arranging = panel == Panel.ARRANGE || panel == Panel.LAYOUT
    val lay: androidx.compose.animation.core.AnimationSpec<Float> = if (arranging) snap() else spring(dampingRatio = 0.86f, stiffness = 260f)
    val discScale by animateFloatAsState(settings.discScale, lay, label = "ds")
    val coverScale by animateFloatAsState(settings.coverScale, lay, label = "cs")
    val coverTilt by animateFloatAsState(settings.coverTilt, lay, label = "tilt")
    val discOut by animateFloatAsState(settings.discOut, lay, label = "out")
    val sceneX by animateFloatAsState(settings.sceneX, if (arranging) snap() else spring(stiffness = 900f), label = "sx")
    val sceneY by animateFloatAsState(settings.sceneY, if (arranging) snap() else spring(stiffness = 900f), label = "sy")
    val sceneZoom by animateFloatAsState(settings.sceneZoom, lay, label = "sz")
    val lyricsWidth by animateFloatAsState(settings.lyricsWidth, lay, label = "lw")
    val lyricsHeight by animateFloatAsState(settings.lyricsHeight, if (arranging) snap() else lay, label = "lh")
    val panelState = rememberUpdatedState(panel)
    val controlsState = rememberUpdatedState(controls)

    // --- TV: everything with the remote ---
    // buttons hidden: OK shows them, left/right = song back/ahead, down/up = more/less lyrics, menu key = menu
    // buttons shown: the arrows move between them (white ring), Back closes the panel / the buttons
    val isTv = remember { Tv.isTv(context) }
    // how the buttons show up (TV: only the modes that work with a remote)
    val consoleMode = settings.decoConsole.let { if (isTv && !it.tv) app.vynl.data.DecoConsole.CLASSIC else it }
    val consoleModeState = rememberUpdatedState(consoleMode)
    val coverCols = app.vynl.ui.glass.rememberCoverColors(art)
    // feedback for a double tap: big play / pause sign in the middle
    var flash by remember { mutableStateOf(0 to false) }
    // a light streak on the record that follows the phone's tilt (not on TVs, not in the screensaver)
    val tilt = rememberTilt(interactive && settings.tiltSheen && !isTv)
    val tiltOn = interactive && settings.tiltSheen && !isTv
    val rootFocus = remember { FocusRequester() }
    val controlsFocus = remember { FocusRequester() }
    if (interactive && isTv) {
        androidx.activity.compose.BackHandler(enabled = controls || panel != Panel.NONE || standOn) {
            when {
                standOn -> NightClock.hide()
                panel != Panel.NONE -> panel = Panel.NONE
                else -> controls = false
            }
        }
        val inputMode = androidx.compose.ui.platform.LocalInputModeManager.current
        LaunchedEffect(controls, panel) {
            delay(120) // let the buttons appear first
            // remote = keys: buttons can only take the focus in key mode
            @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
            inputMode.requestInputMode(androidx.compose.ui.input.InputMode.Keyboard)
            try {
                if (controls && panel == Panel.NONE) controlsFocus.requestFocus()
                else if (!controls) rootFocus.requestFocus()
            } catch (_: IllegalStateException) {}
        }
    }
    val tvKeys = if (!(interactive && isTv)) Modifier else Modifier
        .onPreviewKeyEvent { e ->
            if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            if (controls || panel != Panel.NONE) { poke++; return@onPreviewKeyEvent false }
            if (NightClock.on.value) {
                if (e.key == Key.DirectionCenter || e.key == Key.Enter) { NightClock.hide(); return@onPreviewKeyEvent true }
                return@onPreviewKeyEvent false
            }
            val s0 = Prefs.settings.value
            when (e.key) {
                Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> { controls = true; true }
                Key.DirectionLeft -> { RemoteSeek.press(-1); true }
                Key.DirectionRight -> { RemoteSeek.press(1); true }
                Key.DirectionDown -> {
                    // no lyrics -> record with lyrics -> only lyrics
                    if (!s0.showLyrics) Prefs.update { it.copy(showLyrics = true, lyricsOnly = false) }
                    else Prefs.update { it.copy(lyricsOnly = true) }
                    true
                }
                Key.DirectionUp -> {
                    if (s0.showLyrics && s0.lyricsOnly) Prefs.update { it.copy(lyricsOnly = false) }
                    else if (s0.showLyrics) Prefs.update { it.copy(showLyrics = false) }
                    true
                }
                Key.Menu -> { onOpenMenu(); true }
                else -> false
            }
        }
        .focusRequester(rootFocus)
        .focusable()
    // double tap on the left / right side: 5 s back / ahead, every further tap 5 s more (like YouTube)
    var seekFlash by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var seekFlashKey by remember { mutableIntStateOf(0) }
    LaunchedEffect(seekFlashKey) { if (seekFlashKey > 0) { delay(800); seekFlash = null } }
    // the same bubble when jumping with the remote (also in the window over YouTube)
    val remoteFlash by RemoteSeek.flash.collectAsStateWithLifecycle()
    LaunchedEffect(remoteFlash) {
        remoteFlash?.let { (side, secs, at) -> if (android.os.SystemClock.uptimeMillis() - at < 1000) { seekFlash = side to secs; seekFlashKey++ } }
    }
    val seekTaps = if (!interactive) Modifier else Modifier.pointerInput(Unit) {
        var lastUp = Long.MIN_VALUE / 2
        var lastUpPos = Offset.Zero
        var base = 0L
        var pendingBase = 0L
        var chainSide = 0
        var chainUntil = Long.MIN_VALUE / 2
        var count = 0
        var lastUpFree = false
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
            val now = down.uptimeMillis
            val side = when { down.position.x < size.width * 0.35f -> -1; down.position.x > size.width * 0.65f -> 1; else -> 0 }
            val st0 = MediaHub.state.value
            // a double tap on the clock is for the Nachtuhr, not for jumping in the song
            val onClock = clockRect?.inflate(24.dp.toPx())?.contains(down.position) == true
            val free = panelState.value == Panel.NONE && st0.canSeek && st0.track != null && !onClock
            val chaining = free && side != 0 && side == chainSide && now < chainUntil
            // only when the buttons were hidden at the first tap - two quick taps on a button stay two button taps
            val double = free && lastUpFree && side != 0 && now - lastUp < 320 && (down.position - lastUpPos).getDistance() < 140.dp.toPx()
            val hiddenNow = !controlsState.value
            if (chaining || double) {
                if (chaining) count++ else { count = 1; base = pendingBase }
                val dur = st0.track?.durationMs ?: 0L
                val target = (base + side * 5000L * count).let { t -> if (dur > 0) t.coerceIn(0L, dur - 500) else t.coerceAtLeast(0L) }
                MediaHub.seekTo(target)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                chainSide = side; chainUntil = now + 700
                seekFlash = side to count * 5; seekFlashKey++
                lastUp = Long.MIN_VALUE / 2
                down.consume()
                do {
                    val e = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                    e.changes.forEach { it.consume() }
                } while (e.changes.any { it.pressed })
                chainUntil = (currentEvent.changes.firstOrNull()?.uptimeMillis ?: now) + 700
                return@awaitEachGesture
            }
            chainSide = 0
            // remember where the song was before this tap: a tap on a lyrics line jumps, the double tap should not count that
            pendingBase = st0.currentPosition()
            var moved = false
            var up: androidx.compose.ui.input.pointer.PointerInputChange? = null
            while (true) {
                val e = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                val c = e.changes.firstOrNull { it.id == down.id } ?: break
                if ((c.position - down.position).getDistance() > viewConfiguration.touchSlop || e.changes.size > 1) moved = true
                if (!c.pressed) { up = c; break }
            }
            val u = up
            if (u != null && !moved && u.uptimeMillis - now < 300) { lastUp = u.uptimeMillis; lastUpPos = u.position; lastUpFree = hiddenNow } else lastUp = Long.MIN_VALUE / 2
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().then(seekTaps).then(tvKeys)) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val landscape = w >= h
        // "Untertitel" / "Poster": the lyrics lie over the full record scene (the scene itself acts as if lyrics were off)
        val overlayStage = settings.showLyrics && (settings.stage == app.vynl.data.LyricsStage.SUBTITLE || settings.stage == app.vynl.data.LyricsStage.POSTER)
        val lyricsOn = settings.showLyrics && !overlayStage
        // "Nur Lyrics": lyrics over the whole screen, small spinning record in the corner
        val onlyTarget = lyricsOn && settings.lyricsOnly
        // morph between the two: the record flies (in a soft arc) and shrinks into the corner or grows back,
        // the cover folds into it, the lyrics fade out in the old place and in at the new one
        val morph = remember { Animatable(if (onlyTarget) 1f else 0f) }
        LaunchedEffect(onlyTarget) {
            morph.animateTo(if (onlyTarget) 1f else 0f, tween(800, easing = FastOutSlowInEasing))
        }
        val mv = morph.value
        val morphing = mv > 0.003f && mv < 0.997f
        val only = if (morphing) mv > 0.5f else onlyTarget
        // lyrics and texts: gone in the middle of the morph
        val lyricsFade = if (morphing) abs(mv * 2f - 1f) else 1f
        // the whole scene: the glass bars and panels on top see it blurred
        Box(Modifier.fillMaxSize().glassSource(backdrop).background(bg)) {
        val miniR = minOf(w, h) * 0.085f
        val miniMargin = with(density) { 28.dp.toPx() }
        // area used by the record scene (the rest shows lyrics)
        // swiping the lyrics away / back: the record grows into the free space (and shrinks back) smoothly
        val side by androidx.compose.animation.core.animateFloatAsState(if (lyricsOn) 1f else 0f,
            spring(dampingRatio = 1f, stiffness = 200f), label = "lyricsSide")
        val lyricsVisible = lyricsOn || side > 0.01f
        val areaW = if (landscape) w - w * lyricsWidth * side else w
        val areaH = if (!landscape) h - h * lyricsHeight * side else h
        val titleSpace = if (settings.showTitle && !lyricsOn) with(density) { 72.dp.toPx() } * (1f - side) else 0f
        val clockSp = clockBaseSize(with(density) { minOf(w, h).toDp().value }) * settings.clockScale
        val clockTop = settings.showClock && settings.clockPos.name.startsWith("TOP")
        val clockBottom = settings.showClock && !clockTop
        val clockSpace = if (settings.showClock && !(only && !morphing)) with(density) { clockSp.dp.toPx() } * (1.25f + (if (settings.clockDate) 0.35f else 0f)) + with(density) { 24.dp.toPx() } else 0f
        val sceneW0 = areaW * 0.92f
        val sceneH0 = (areaH - titleSpace - (if (lyricsOn && landscape && settings.clockPos == app.vynl.data.ClockPos.TOP_RIGHT) 0f else clockSpace)) * 0.9f
        val sceneW = sceneW0 * sceneZoom
        val sceneH = sceneH0 * sceneZoom
        val clockShift = if (clockTop && !(lyricsOn && landscape && settings.clockPos == app.vynl.data.ClockPos.TOP_RIGHT)) clockSpace else 0f
        val lyricsLeftNow = lyricsVisible && landscape && !only && settings.lyricsLeft
        val ox = areaW * 0.04f + drift.x + sceneX * w - sceneW0 * (sceneZoom - 1f) / 2f + (if (lyricsLeftNow) w - areaW else 0f)
        val oy = (areaH - titleSpace - (if (clockShift > 0f || clockBottom) clockSpace else 0f)) * 0.05f + clockShift + drift.y + sceneY * h - sceneH0 * (sceneZoom - 1f) / 2f
        val base = VinylRenderer.sceneLayout(sceneW, sceneH, 1f, discScale, coverScale, discOut)
        val discPx = (((if (only && !morphing) miniR else base.r) * 2 / 48f).roundToInt() * 48).coerceAtLeast(48)
        val disc = rememberDiscFade(discPx, design, art, track?.title, track?.artist)
        val sheen = remember(discPx, settings.sheen) { VinylRenderer.renderSheen(discPx, settings.sheen).asImageBitmap() }
        val nativePaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
        val geo = ArmGeometry(base.cx + ox, base.cy + oy, base.r, base.vertical, armAnim)
        val geoState = rememberUpdatedState(geo)
        val hitState = rememberUpdatedState(SceneHit(base.cx + ox, base.cy + oy, base.r, base.sleeve.left + ox, base.sleeve.top + oy,
            base.sleeve.right + ox, base.sleeve.bottom + oy, settings.discOnTop))
        val stState = rememberUpdatedState(st)
        val durState = rememberUpdatedState(duration)
        val progState = rememberUpdatedState(progress)

        val gestures = if (!interactive) Modifier else Modifier
            .pointerInput(Unit) {
                // no waiting for a possible double tap: the first tap shows the buttons at once,
                // a quick second tap undoes that and plays/pauses instead
                var lastTap = Long.MIN_VALUE / 2
                detectTapGestures(
                    onLongPress = {
                        // "Unsichtbar": holding is the way to the buttons
                        if (consoleModeState.value == app.vynl.data.DecoConsole.HIDDEN && !controlsState.value) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            controls = true
                            return@detectTapGestures
                        }
                        // hold anywhere: arrange the scene with the fingers
                        if (panelState.value != Panel.ARRANGE) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            controls = true; panel = Panel.ARRANGE
                        }
                    },
                    onTap = {
                        if (panelState.value == Panel.ARRANGE) {
                            val hit = hitState.value
                            val onDisc = kotlin.math.hypot(it.x - hit.cx, it.y - hit.cy) <= hit.r
                            val onCover = it.x in hit.left..hit.right && it.y in hit.top..hit.bottom
                            when {
                                onCover && (!onDisc || !hit.discOnTop) -> openFromArrange(Panel.LAYOUT, 1) // frame & colour
                                onDisc -> openFromArrange(Panel.EDIT, 0) // record colours
                            }
                            return@detectTapGestures
                        }
                        val t = android.os.SystemClock.uptimeMillis()
                        val onClock = clockRect?.inflate(24.dp.toPx())?.contains(it) == true
                        val hiddenMode = consoleModeState.value == app.vynl.data.DecoConsole.HIDDEN && !controlsState.value
                        if (t - lastTap < 320 && onClock) { lastTap = Long.MIN_VALUE / 2; controls = false; NightClock.show() } // double tap on the clock: Nachtuhr
                        else if (t - lastTap < 320) {
                            lastTap = Long.MIN_VALUE / 2
                            if (!hiddenMode) controls = !controls
                            flash = (flash.first + 1) to !stState.value.isPlaying
                            MediaHub.playPause()
                        }
                        else { lastTap = t; if (!hiddenMode) controls = !controls }
                        if (!controls) panel = Panel.NONE
                    },
                )
            }
            .pointerInput(Unit) {
                var armMode = false
                var dx = 0f
                var dy = 0f
                var onScene = false
                var lastTheta = 0f
                detectDragGestures(
                    onDragStart = { pos ->
                        val hit = hitState.value
                        onScene = kotlin.math.hypot(pos.x - hit.cx, pos.y - hit.cy) <= hit.r * 1.05f ||
                            (pos.x in hit.left..hit.right && pos.y in hit.top..hit.bottom)
                        dy = 0f
                        armMode = Prefs.settings.value.showTonearm && !(Prefs.settings.value.showLyrics && Prefs.settings.value.lyricsOnly) &&
                            geoState.value.hit(pos)
                        dx = 0f
                        if (armMode) {
                            lastTheta = geoState.value.angle
                            armDrag = lastTheta
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    },
                    onDragEnd = {
                        if (armMode) {
                            val theta = armDrag ?: 0f
                            armDrag = null
                            armHold = theta
                            val s = stState.value
                            if (theta >= ON_RECORD) {
                                val target = ((theta - 18f) / 12f).coerceIn(0f, 1f)
                                val dur = durState.value
                                if (s.canSeek && dur > 0 && abs(target - progState.value) > 0.04f) MediaHub.seekTo((target * dur).toLong())
                                if (!s.isPlaying) MediaHub.play()
                            } else if (s.isPlaying) {
                                MediaHub.pause()
                            }
                        } else if (panelState.value == Panel.LAYOUT) {
                            // moved the scene, nothing else to do
                        } else if (onScene && panelState.value == Panel.NONE && !(Prefs.settings.value.showLyrics && Prefs.settings.value.lyricsOnly) &&
                            dy > size.height * 0.1f && abs(dy) > abs(dx) * 1.3f) {
                            // record swiped down: only the lyrics, big
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            Prefs.update { it.copy(showLyrics = true, lyricsOnly = true) }
                        } else if (onScene && panelState.value == Panel.NONE && abs(dx) > size.width * 0.12f && abs(dx) > abs(dy) * 1.3f &&
                            !(Prefs.settings.value.showLyrics && Prefs.settings.value.lyricsOnly) &&
                            ((dx > 0 && Prefs.settings.value.showLyrics) || (dx < 0 && !Prefs.settings.value.showLyrics))) {
                            // record/cover swiped right: lyrics away, record big - swiped left: lyrics back
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            Prefs.update { it.copy(showLyrics = dx < 0) }
                        } else if (abs(dx) > size.width * 0.15f) {
                            if (dx < 0) MediaHub.next() else MediaHub.previous()
                        }
                    },
                    onDragCancel = { armDrag = null },
                ) { change, amount ->
                    change.consume()
                    if (armMode) {
                        val theta = geoState.value.angleAt(change.position).coerceIn(-10f, 33f)
                        if ((lastTheta < ON_RECORD) != (theta < ON_RECORD)) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        lastTheta = theta
                        armDrag = theta
                    } else if (panelState.value == Panel.LAYOUT) {
                        val w0 = size.width.toFloat(); val h0 = size.height.toFloat()
                        Prefs.update { it.copy(sceneX = (it.sceneX + amount.x / w0).coerceIn(-0.4f, 0.4f), sceneY = (it.sceneY + amount.y / h0).coerceIn(-0.4f, 0.4f)) }
                    } else {
                        dx += amount.x
                        dy += amount.y
                    }
                }
            }
            .pointerInput(Unit) {
                // arranging: one finger moves the scene, two fingers resize what they started on
                // (record, cover, or the whole scene) and turn the cover
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val pn = panelState.value
                    if (pn != Panel.ARRANGE && pn != Panel.LAYOUT) return@awaitEachGesture
                    val hit = hitState.value
                    val p = down.position
                    val onDisc = kotlin.math.hypot(p.x - hit.cx, p.y - hit.cy) <= hit.r
                    val onCover = p.x in hit.left..hit.right && p.y in hit.top..hit.bottom
                    val target = when {
                        onDisc && onCover -> if (hit.discOnTop) 2 else 1
                        onCover -> 1
                        onDisc -> 2
                        else -> 0
                    }
                    var target2 = target
                    while (true) {
                        val ev = awaitPointerEvent()
                        val pressed = ev.changes.count { it.pressed }
                        if (pressed == 0) break
                        val zoom = ev.calculateZoom()
                        val pan = ev.calculatePan()
                        val rot = ev.calculateRotation()
                        // second finger landed: if the first one was on empty space, resize the whole scene
                        if (pressed > 1 && target2 == 0) target2 = 0
                        val W = size.width.toFloat(); val H = size.height.toFloat()
                        if (pan != Offset.Zero || zoom != 1f || rot != 0f) {
                            poke++
                            Prefs.update { s0 ->
                                var n = s0.copy(sceneX = (s0.sceneX + pan.x / W).coerceIn(-0.5f, 0.5f), sceneY = (s0.sceneY + pan.y / H).coerceIn(-0.5f, 0.5f))
                                if (pressed > 1 && zoom != 1f) n = when (target2) {
                                    1 -> n.copy(coverScale = (n.coverScale * zoom).coerceIn(0.4f, 1.5f))
                                    2 -> n.copy(discScale = (n.discScale * zoom).coerceIn(0.5f, 1.6f))
                                    else -> n.copy(sceneZoom = (n.sceneZoom * zoom).coerceIn(0.4f, 1.9f))
                                }
                                if (pressed > 1 && target2 == 1 && rot != 0f) n = n.copy(coverTilt = (n.coverTilt + rot).coerceIn(-20f, 20f))
                                n
                            }
                        }
                        ev.changes.forEach { if (it.positionChanged()) it.consume() }
                    }
                }
            }

        // painted backgrounds (wood, marble, aurora …), rendered off the main thread at half size
        val texW = (w / 2).roundToInt().coerceAtLeast(1)
        val texH = (h / 2).roundToInt().coerceAtLeast(1)
        val photoVersion by app.vynl.data.PhotoBg.version.collectAsStateWithLifecycle()
        val isPhoto = settings.bgMode == BgMode.PHOTO
        val texture by androidx.compose.runtime.produceState<ImageBitmap?>(null, settings.bgMode, if (isPhoto) null else art, texW, texH,
            photoVersion, if (isPhoto) settings.photoBlur else 0f, if (isPhoto) settings.photoDim else 0f) {
            if (isPhoto) delay(60) // slider dragging: only render where the finger stops
            value = if (!settings.bgMode.textured && !isPhoto) null else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                if (isPhoto) app.vynl.data.PhotoBg.render(if (settings.photoBlur < 0.02f) w.roundToInt() else texW, if (settings.photoBlur < 0.02f) h.roundToInt() else texH,
                    settings.photoBlur, settings.photoDim)?.asImageBitmap()
                else app.vynl.render.Backdrops.render(settings.bgMode, texW, texH, art)?.asImageBitmap()
            }
        }
        androidx.compose.animation.Crossfade(texture, animationSpec = tween(900), label = "tex") { t ->
            if (t != null) androidx.compose.foundation.Image(t, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        }
        // moving backgrounds: own video / GIF, or "Farbfluss" (also where the video is missing, e.g. a look from another device)
        if (settings.bgMode.live) {
            val videoVer by app.vynl.data.VideoBg.version.collectAsStateWithLifecycle()
            val vfile = remember(videoVer, settings.bgMode) { if (settings.bgMode == BgMode.VIDEO) app.vynl.data.VideoBg.file() else null }
            if (vfile != null) {
                if (app.vynl.data.VideoBg.isGif) GifBackground(vfile, st.isPlaying, settings.videoSync, settings.videoBlur)
                else VideoBackground(vfile, app.vynl.data.VideoBg.startMs, app.vynl.data.VideoBg.endMs, st.isPlaying, settings.videoSync, st.track?.key, settings.videoBlur)
                BackdropShade(settings.videoDim, settings.vignette)
            } else {
                MeshBackground(meshColors(leadArt), st.isPlaying || !interactive)
                BackdropShade(0f, settings.vignette * 0.7f)
            }
        }


        if (blur != null) {
            Canvas(Modifier.fillMaxSize()) {
                val s = maxOf(size.width, size.height)
                drawImage(blur, dstOffset = IntOffset(((size.width - s) / 2).roundToInt(), ((size.height - s) / 2).roundToInt()),
                    dstSize = IntSize(s.roundToInt(), s.roundToInt()))
                drawRect(Color.Black.copy(alpha = 0.18f))
            }
        }

        // wet glass in front: the built-in rain/winter windows, or rain/snow over any background
        // the rain/winter window backgrounds bring their own glass; otherwise the "Nasses Fenster" choice counts
        val fx = if (settings.bgMode.animated) app.vynl.data.GlassFx.OFF else settings.glassFx
        val glassOn = settings.bgMode.animated || fx != app.vynl.data.GlassFx.OFF
        val snowy = settings.bgMode == BgMode.WINTER || fx == app.vynl.data.GlassFx.SNOW
        val wet = fx != app.vynl.data.GlassFx.SNOW
        if (glassOn) {
            // what the drops show: your photo sharp (it's only blurry "outside"), else the background itself
            val lensView by androidx.compose.runtime.produceState<ImageBitmap?>(null, isPhoto, photoVersion, settings.photoDim, texture, blur, art) {
                value = if (isPhoto) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    val f = (640f / maxOf(texW, texH)).coerceAtMost(1f)
                    app.vynl.data.PhotoBg.render((texW * f).roundToInt().coerceAtLeast(1), (texH * f).roundToInt().coerceAtLeast(1), 0f, settings.photoDim)?.asImageBitmap()
                } else texture ?: blur ?: art?.asImageBitmap()
            }
            WindowGlass(snowy, Modifier.fillMaxSize(), lensView, drops = wet, calm = panel != Panel.NONE)
        }

        if (morphing) Canvas(Modifier.fillMaxSize()) {
            val l = VinylRenderer.sceneLayout(sceneW, sceneH, slide.value, discScale, coverScale, discOut)
            val t = mv
            val fx = l.cx + ox; val fy = l.cy + oy
            val mx = miniMargin + miniR + drift.x; val my = size.height - miniMargin - miniR + drift.y
            val arc = kotlin.math.sin(t * Math.PI).toFloat() * minOf(size.width, size.height) * 0.07f
            val cx = fx + (mx - fx) * t
            val cy = fy + (my - fy) * t - arc
            val r = l.r + (miniR - l.r) * t
            // the cover and the tonearm fold into the record and fade
            val fold = (1f - t * 1.7f).coerceIn(0f, 1f)
            if (fold > 0.01f) {
                drawIntoCanvas { c -> c.saveLayer(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height), androidx.compose.ui.graphics.Paint().apply { alpha = fold }) }
                val k = 0.55f + 0.45f * fold
                scale(k, k, Offset(cx, cy)) {
                    drawIntoCanvas { c ->
                        val rect = android.graphics.RectF(l.sleeve.left + ox + (cx - fx), l.sleeve.top + oy + (cy - fy), l.sleeve.right + ox + (cx - fx), l.sleeve.bottom + oy + (cy - fy))
                        VinylRenderer.drawSleeve(c.nativeCanvas, rect, art, nativePaint, settings.coverFrame, frameColor, coverTilt * fold)
                    }
                }
                if (settings.showTonearm) {
                    if (l.vertical) rotate(90f, Offset(cx, cy)) { drawTonearm(cx, cy, r, arm, settings.tonearmStyle) } else drawTonearm(cx, cy, r, arm, settings.tonearmStyle)
                }
                drawIntoCanvas { it.restore() }
            }
            drawCircle(Color.Black.copy(alpha = 0.2f), r, Offset(cx + r * 0.03f, cy + r * 0.06f))
            drawDisc(disc, sheen, cx, cy, r, discPx, angle, dustBmp)
        } else if (only) Canvas(Modifier.fillMaxSize().then(gestures)) {
            val cx = miniMargin + miniR + drift.x
            val cy = size.height - miniMargin - miniR + drift.y
            drawCircle(Color.Black.copy(alpha = 0.2f), miniR, Offset(cx + miniR * 0.03f, cy + miniR * 0.06f))
            drawDisc(disc, sheen, cx, cy, miniR, discPx, angle, dustBmp)
        } else Canvas(Modifier.fillMaxSize().then(gestures)) {
            val l = VinylRenderer.sceneLayout(sceneW, sceneH, slide.value, discScale, coverScale, discOut)
            val cx = l.cx + ox
            val cy = l.cy + oy
            val r = l.r
            val record = {
                if (vizOn) {
                    val bands = if (useReal && realWorking) realBands else simulatedBands(vizTime, track?.key, st.isPlaying)
                    drawMusicLight(settings.visualizer, bands, cx, cy, r, vizAccent, settings.vizStrength, vizTime)
                }
                drawCircle(Color.Black.copy(alpha = 0.18f), r, Offset(cx + r * 0.02f, cy + r * 0.04f))
                drawDisc(disc, sheen, cx, cy, r, discPx, angle, dustBmp)
                if (tiltOn) drawTiltSheen(cx, cy, r, tilt.value)
            }
            val sleeve = {
                drawIntoCanvas { c ->
                    val rect = android.graphics.RectF(l.sleeve.left + ox, l.sleeve.top + oy, l.sleeve.right + ox, l.sleeve.bottom + oy)
                    VinylRenderer.drawSleeve(c.nativeCanvas, rect, art, nativePaint, settings.coverFrame, frameColor, coverTilt)
                }
            }
            if (settings.discOnTop) { sleeve(); record() } else { record(); sleeve() }
            if (arranging) {
                // dashed frames: each part can be pinched on its own
                val dash = androidx.compose.ui.graphics.drawscope.Stroke(2.5f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(18f, 12f)))
                drawCircle(onBg.copy(alpha = 0.55f), r + 10f, Offset(cx, cy), style = dash)
                rotate(coverTilt, Offset(l.sleeve.centerX() + ox, l.sleeve.centerY() + oy)) {
                    drawRoundRect(onBg.copy(alpha = 0.55f), Offset(l.sleeve.left + ox - 10f, l.sleeve.top + oy - 10f),
                        androidx.compose.ui.geometry.Size(l.sleeve.width() + 20f, l.sleeve.height() + 20f), androidx.compose.ui.geometry.CornerRadius(18f), style = dash)
                }
            }
            if (settings.showTonearm) {
                if (l.vertical) rotate(90f, Offset(cx, cy)) { drawTonearm(cx, cy, r, arm, settings.tonearmStyle) } else drawTonearm(cx, cy, r, arm, settings.tonearmStyle)
            }
        }

        // small title + artist under the cover (in portrait under the record), plain or in the cover's colours
        if (settings.songInfo != app.vynl.data.SongInfo.OFF && !only && !overlayStage && track != null && !(settings.showTitle && !lyricsOn)) {
            val gap = with(density) { 12.dp.toPx() }
            val sw = base.sleeve.width()
            val (x0, y0, boxW) = if (base.vertical) Triple(base.cx + ox - base.r, base.cy + oy + base.r + gap, base.r * 2)
                else Triple(base.sleeve.left + ox, base.sleeve.bottom + oy + gap, sw)
            val titleSp = with(density) { (sw * 0.052f).toSp() }.value.coerceIn(12f, 24f)
            val infoAlpha = ((slide.value - 0.6f) / 0.4f).coerceIn(0f, 1f) * lyricsFade
            SongTitleText(
                track.title, track.artist, settings, leadArt, onBg, titleSp,
                Modifier.offset { IntOffset(x0.roundToInt(), y0.roundToInt()) }.width(with(density) { boxW.toDp() })
                    .graphicsLayer { alpha = infoAlpha }.testTag("songInfo"),
                center = base.vertical,
            )
        }

        if (lyricsVisible) {
            val m = if (only) {
                Modifier.fillMaxSize().padding(horizontal = with(density) { (w * 0.08f).toDp() }, vertical = 24.dp)
            } else if (landscape) {
                Modifier.align(if (lyricsLeftNow) Alignment.CenterStart else Alignment.CenterEnd).width(with(density) { (w * lyricsWidth).toDp() })
                    .padding(end = if (lyricsLeftNow) 8.dp else 32.dp, start = if (lyricsLeftNow) 32.dp else 8.dp)
                    .fillMaxSize().padding(top = with(density) { (if (settings.showClock && settings.clockPos == app.vynl.data.ClockPos.TOP_RIGHT) clockSpace else 0f).toDp() })
            } else {
                Modifier.align(Alignment.BottomCenter).padding(horizontal = 24.dp)
                    .offset(y = 0.dp).fillMaxSize().padding(top = with(density) { (h * (1f - lyricsHeight)).toDp() })
            }
            WithPosition(nowState, st) { position -> LyricsView(
                lyrics, position, lyricsLook, centered = !landscape || only,
                modifier = m.graphicsLayer {
                    alpha = lyricsFade * side; val k = (0.94f + 0.06f * lyricsFade) * (0.92f + 0.08f * side); scaleX = k; scaleY = k
                    // slide out to the side the lyrics live on (or down, in portrait)
                    if (!only) {
                        if (landscape) translationX = (1f - side) * w * lyricsWidth * 0.5f * (if (lyricsLeftNow) -1f else 1f)
                        else translationY = (1f - side) * h * 0.25f
                    }
                },
                mode = settings.lyricsMode, big = only, scale = settings.lyricsScale, fill = settings.lyricsFill, depth = settings.lyricsDepth,
                onSeek = if (interactive && st.canSeek) { t -> MediaHub.seekTo(t); if (!st.isPlaying) MediaHub.play() } else null,
                onSearch = if (interactive) { { searchOpen = true } } else null,
                onShareLine = if (interactive && !isTv) { i -> poke++; lyricsShareAt = i } else null,
                livePosition = { MediaHub.state.value.currentPosition() },
            ) }
            if (arranging && interactive) {
                val lyricsBeside = landscape && !only
                Box(
                    m.border(1.5.dp, onBg.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                        .pointerInput(lyricsBeside, landscape, only, h) {
                            // two fingers: lyrics bigger / smaller; one finger sideways (next to the record): more or less room
                            awaitEachGesture {
                                val d0 = awaitFirstDown(requireUnconsumed = false)
                                var moved = false
                                var multi = false
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val pressed = ev.changes.count { it.pressed }
                                    if (pressed > 1) multi = true
                                    ev.changes.firstOrNull { it.id == d0.id }?.let { if ((it.position - d0.position).getDistance() > viewConfiguration.touchSlop) moved = true }
                                    if (pressed == 0) {
                                        if (!moved && !multi) openFromArrange(Panel.LYRICS, 1) // tap: lyrics colours
                                        break
                                    }
                                    val zoom = ev.calculateZoom(); val pan = ev.calculatePan()
                                    if (zoom != 1f || pan != Offset.Zero) {
                                        poke++
                                        Prefs.update {
                                            var n = it
                                            if (pressed > 1 && zoom != 1f) n = n.copy(lyricsScale = (n.lyricsScale * zoom).coerceIn(0.5f, 2.4f))
                                            if (pressed == 1 && lyricsBeside && pan.x != 0f) n = n.copy(lyricsWidth = (n.lyricsWidth + (if (n.lyricsLeft) pan.x else -pan.x) / w).coerceIn(0.25f, 0.7f))
                                            // portrait: pull the lyrics box up for more lyrics (the record moves up), down for less
                                            if (pressed == 1 && !landscape && !only && pan.y != 0f) n = n.copy(lyricsHeight = (n.lyricsHeight - pan.y / h).coerceIn(0.3f, 0.75f))
                                            n
                                        }
                                    }
                                    ev.changes.forEach { c -> if (c.positionChanged()) c.consume() }
                                }
                            }
                        },
                ) {
                    Text("Lyrics  ·  zwei Finger = Größe" + (if (lyricsBeside) "  ·  seitlich ziehen = Platz" else if (!landscape && !only) "  ·  hoch/runter ziehen = Platz" else "") + "  ·  antippen = Farben", color = onBg.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(10.dp))
                }
            }
        }

        // lyrics only: tap the little record (or swipe it up) and the record comes back next to the lyrics
        if (only && interactive) Box(
            Modifier.align(Alignment.BottomStart)
                .offset { IntOffset((miniMargin - 14.dp.toPx() + drift.x).roundToInt(), (-miniMargin + 14.dp.toPx() + drift.y).roundToInt()) }
                .size(with(density) { (miniR * 2).toDp() } + 28.dp + 240.dp, with(density) { (miniR * 2).toDp() } + 28.dp)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        var end = down.position
                        while (true) {
                            val e = awaitPointerEvent()
                            val c = e.changes.firstOrNull { it.id == down.id } ?: break
                            c.consume()
                            end = c.position
                            if (!c.pressed) break
                        }
                        val d = end - down.position
                        val tap = d.getDistance() < viewConfiguration.touchSlop
                        val up = d.y < -40.dp.toPx() && abs(d.y) > abs(d.x)
                        if (tap || up) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            Prefs.update { it.copy(lyricsOnly = false) }
                        }
                    }
                },
        )

        if (only && track != null) {
            Column(
                Modifier.graphicsLayer { alpha = lyricsFade }.align(Alignment.BottomStart)
                    .padding(start = with(density) { (miniMargin + miniR * 2).toDp() } + 16.dp, bottom = with(density) { (miniMargin + miniR * 0.55f).toDp() })
                    .widthIn(max = 360.dp),
            ) {
                Text(track.title, color = onBg, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(track.artist, color = onBg.copy(alpha = 0.65f), style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        // Untertitel: the sung line at the bottom like in the cinema; Poster: the line huge, the record dimmed behind
        val bigScreen = with(density) { minOf(w, h).toDp() } >= 600.dp
        AnimatedVisibility(
            overlayStage && settings.stage == app.vynl.data.LyricsStage.POSTER, Modifier.fillMaxSize(),
            enter = fadeIn(tween(600)), exit = fadeOut(tween(350)),
        ) {
            WithPosition(nowState, st) { position ->
                PosterLyrics(lyrics, position, lyricsLook, track?.title ?: "", track?.artist ?: "", big = bigScreen, scale = settings.lyricsScale)
            }
        }
        // the subtitles move up out of the way of the buttons (and the mini pill)
        val subLift by animateDpAsState(
            when {
                controls && interactive -> if (with(density) { w.toDp() } < 600.dp) 210.dp else 120.dp
                consoleMode == app.vynl.data.DecoConsole.PILL -> 72.dp
                else -> 8.dp
            }, spring(dampingRatio = 0.85f, stiffness = 300f), label = "subLift",
        )
        AnimatedVisibility(
            overlayStage && settings.stage == app.vynl.data.LyricsStage.SUBTITLE, Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(tween(500)) + slideInVertically(spring(dampingRatio = 0.8f, stiffness = 300f)) { it / 3 }, exit = fadeOut(tween(300)),
        ) {
            WithPosition(nowState, st) { position ->
                SubtitleLyrics(lyrics, position, lyricsLook, { MediaHub.state.value.currentPosition() },
                    Modifier.padding(bottom = subLift), big = bigScreen, scale = settings.lyricsScale,
                    clean = settings.lyricsFill == app.vynl.data.LyricsFill.CLEAN)
            }
        }

        if (settings.showTitle && !lyricsOn && !overlayStage && track != null) {
            // big title at the bottom: serif like before, or the own title style ("Eigene")
            if (settings.songInfo == app.vynl.data.SongInfo.CUSTOM) SongTitleText(
                track.title, track.artist, settings, leadArt, onBg, 22f,
                Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp).widthIn(max = 600.dp), center = true,
            ) else Column(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp).widthIn(max = 600.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(track.title, color = onBg, style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                Text(track.artist, color = onBg.copy(alpha = 0.7f), style = MaterialTheme.typography.bodyLarge, fontFamily = FontFamily.Serif,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        if (settings.showClock) {
            val pos = settings.clockPos
            // make room for the buttons at the top right while they are shown
            val clockDrop by animateFloatAsState(if (controls && interactive && pos == app.vynl.data.ClockPos.TOP_RIGHT) 1f else 0f, spring(dampingRatio = 0.85f, stiffness = 380f), label = "cd")
            val align = when (pos) {
                app.vynl.data.ClockPos.TOP_LEFT -> Alignment.TopStart
                app.vynl.data.ClockPos.TOP_CENTER -> Alignment.TopCenter
                app.vynl.data.ClockPos.TOP_RIGHT -> Alignment.TopEnd
                app.vynl.data.ClockPos.BOTTOM_LEFT -> Alignment.BottomStart
                app.vynl.data.ClockPos.BOTTOM_RIGHT -> Alignment.BottomEnd
            }
            ClockView(
                settings, leadArt, onBg, androidx.compose.ui.unit.TextUnit(clockSp, androidx.compose.ui.unit.TextUnitType.Sp),
                center = pos == app.vynl.data.ClockPos.TOP_CENTER,
                alignEnd = pos == app.vynl.data.ClockPos.TOP_RIGHT || pos == app.vynl.data.ClockPos.BOTTOM_RIGHT,
                modifier = Modifier.align(align).padding(horizontal = 14.dp, vertical = 8.dp)
                    .offset { IntOffset((drift.x + settings.clockDX * w).roundToInt(), (drift.y + settings.clockDY * h).roundToInt() + (clockDrop * 72.dp.toPx()).roundToInt()) }
                    .then(if ((panel == Panel.CLOCK || panel == Panel.ARRANGE) && interactive) Modifier
                        .border(1.5.dp, onBg.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .pointerInput(Unit) { detectTapGestures { if (panelState.value == Panel.ARRANGE) openFromArrange(Panel.CLOCK, 1) } }
                        .pointerInput(Unit) {
                            // move with one finger, pinch to resize
                            detectTransformGestures { _, pan, zoom, _ ->
                                poke++
                                Prefs.update {
                                    it.copy(
                                        clockDX = (it.clockDX + pan.x / w).coerceIn(-0.9f, 0.9f),
                                        clockDY = (it.clockDY + pan.y / h).coerceIn(-0.9f, 0.9f),
                                        clockScale = (it.clockScale * zoom).coerceIn(MIN_CLOCK, MAX_CLOCK),
                                    )
                                }
                            }
                        } else Modifier)
                    .onGloballyPositioned { clockRect = it.boundsInParent() }
                    .graphicsLayer { alpha = if (standP > 0.001f) 0f else 1f },
            )
        } else clockRect = null

        // hint for the tonearm when paused
        if (interactive && settings.showTonearm && !only && !st.isPlaying && track != null && armDrag == null && !controls) {
            val pulse by rememberInfiniteTransition(label = "hint").animateFloat(0.35f, 0.8f,
                infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "p")
            Text(
                "Tonarm auf die Platte ziehen",
                color = onBg.copy(alpha = pulse), fontFamily = FontFamily.Serif,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp),
            )
        }

        // moving the own photo: one finger moves, two fingers zoom
        if (panel == Panel.PHOTO && interactive) Box(
            Modifier.fillMaxSize().pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    poke++
                    val pb = app.vynl.data.PhotoBg
                    val z = (pb.zoom() * zoom).coerceIn(1f, 4f)
                    pb.setFrame(z, pb.offX() - pan.x * 2f / size.width, pb.offY() - pan.y * 2f / size.height)
                }
            },
        )

        seekFlash?.let { (side, secs) ->
            Box(
                Modifier.align(if (side < 0) Alignment.CenterStart else Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(0.32f)
                    .background(Brush.horizontalGradient(
                        if (side < 0) listOf(Color.White.copy(alpha = 0.16f), Color.Transparent) else listOf(Color.Transparent, Color.White.copy(alpha = 0.16f)))),
                contentAlignment = Alignment.Center,
            ) {
                Text(if (side < 0) "−$secs s" else "+$secs s", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                    modifier = Modifier.background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(50)).padding(horizontal = 18.dp, vertical = 10.dp))
            }
        }

        if (interactive && !st.hasPermission) {
            Box(Modifier.align(Alignment.TopCenter).padding(16.dp).widthIn(max = 520.dp)) {
                CompositionLocalProvider(LocalContentColor provides Color.White) { PermissionCard() }
            }
        }

        dream?.let { d -> DreamOverlay(d, dreamP, interactive) }
        NightClockOverlay(settings, leadArt, track, st.isPlaying, { angle }, clockRect, clockSp, interactive, standP)
        } // end of the scene (glass source)

        if (interactive) ProvideGlass(backdrop) {
            // the glass takes the colour of the scene behind it (that is what real glass would show)
            val glassLook = app.vynl.ui.glass.GlassLook(dark = onBg == Color.White, tint = bg)
            val safe = Modifier.fillMaxSize()
                .windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.mandatorySystemGestures
                    .only(androidx.compose.foundation.layout.WindowInsetsSides.Bottom))
                .padding(16.dp)
            // "Frei": the console floats where it was put (hidden while a panel other than "Knöpfe" is open)
            if (consoleMode == app.vynl.data.DecoConsole.FREE && !standOn && (panel == Panel.NONE || panel == Panel.CONSOLE)) {
                app.vynl.ui.glass.FreeConsole(
                    st, glassLook, coverCols.bright, settings.consoleX, settings.consoleY, settings.consoleScale, settings.consoleAlpha,
                    onPoke = { poke++ },
                    onMoved = { x, y -> Prefs.update { it.copy(consoleX = x, consoleY = y) } },
                    modifier = safe,
                )
            }
            // "Mini-Pille": small and quiet at the bottom while the buttons are hidden
            AnimatedVisibility(
                consoleMode == app.vynl.data.DecoConsole.PILL && !controls && !standOn && panel == Panel.NONE,
                safe, enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut() + slideOutVertically { it / 2 },
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                    app.vynl.ui.glass.MicroPill(
                        st, glassLook, coverCols.bright, settings.consoleAlpha, settings.consoleScale,
                        onOpen = { poke++; controls = true },
                        modifier = Modifier.blockParentGestures(),
                    )
                }
            }
            // "Unsichtbar": a short reminder of the gestures each time the Deko-Modus opens
            var gestureHint by remember { mutableStateOf(false) }
            LaunchedEffect(consoleMode) {
                if (consoleMode == app.vynl.data.DecoConsole.HIDDEN) { gestureHint = true; delay(4500); gestureHint = false } else gestureHint = false
            }
            AnimatedVisibility(gestureHint && !controls, safe, enter = fadeIn(), exit = fadeOut()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                    Text(
                        "Doppeltipp Mitte: Play/Pause · links/rechts: spulen · lange drücken: Knöpfe",
                        color = glassLook.content, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
                        modifier = Modifier.liquidGlass(glassLook).padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
            }
            app.vynl.ui.glass.PlayFlash(flash.first, flash.second, glassLook)
            AnimatedVisibility(controls, Modifier.fillMaxSize(), enter = fadeIn(), exit = fadeOut()) {
                CompositionLocalProvider(LocalContentColor provides onBg) {
                    Box(
                        Modifier.fillMaxSize()
                            // stay clear of the system swipe zones: touches there get eaten by the home/back gestures
                            .windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.mandatorySystemGestures
                                .only(androidx.compose.foundation.layout.WindowInsetsSides.Bottom))
                            .padding(16.dp),
                    ) {
                        val g = GlassColors(dark = onBg == Color.White)
                        val pill = Modifier.glass(g)
                        // top right
                        Row(pill.align(Alignment.TopEnd)) {
                            IconButton(modifier = Modifier.focusRing(), onClick = { poke++; Prefs.update { it.copy(showLyrics = !it.showLyrics) } }) {
                                Icon(Icons.Rounded.Lyrics, "Lyrics", tint = if (settings.showLyrics) MaterialTheme.colorScheme.primary else onBg)
                            }
                            if (!isTv) IconButton(modifier = Modifier.focusRing(), onClick = { poke++; playOpen = true }) { Icon(Icons.Rounded.LibraryMusic, "Plattenkiste") }
                            // "Geräte": every Vinyla in the Wi-Fi - remote, style live, Musik überall (lit up while live / following)
                            IconButton(modifier = Modifier.focusRing().testTag("castButton"), onClick = { poke++; castOpen = true }) {
                                Icon(if (isTv) Icons.Rounded.Devices else Icons.Rounded.Cast, "Geräte", tint = if (castLive || castFollow) MaterialTheme.colorScheme.primary else onBg)
                            }
                            // TV: open YouTube, Vinyla lies on top as soon as a song plays there
                            if (isTv && TvOverlay.youtubeInstalled(context)) IconButton(modifier = Modifier.focusRing(), onClick = {
                                if (!TvOverlay.canShow(context)) android.widget.Toast.makeText(context, "Erst erlauben: Menü → Einstellungen → Fernseher", android.widget.Toast.LENGTH_LONG).show()
                                else TvOverlay.startYoutube(context)
                            }) { Icon(Icons.Rounded.SmartDisplay, "YouTube mit Vinyla starten") }
                            // TV: link with YouTube without the settings (paste field + number buttons)
                            if (isTv) IconButton(modifier = Modifier.focusRing().testTag("ytLinkShowcase"), onClick = { poke++; ytLinkOpen = true }) {
                                Icon(Icons.Rounded.Link, "Mit YouTube verbinden", tint = if (ytStatus.linked) MaterialTheme.colorScheme.primary else onBg)
                            }
                            if (settings.showLyrics) IconButton(modifier = Modifier.focusRing(), onClick = { poke++; searchOpen = true }) { Icon(Icons.AutoMirrored.Rounded.ManageSearch, "Lyrics suchen") }
                            if (!isTv) ShareMenuButton(
                                hasLyrics = shareLines.isNotEmpty(),
                                onRecord = { ShareUtil.shareNowPlaying(context, design, track, settings.bgMode) },
                                onLyrics = { poke++; lyricsShareAt = -1 },
                                modifier = Modifier.focusRing(),
                            )
                            IconButton(modifier = Modifier.focusRing(), onClick = onOpenMenu) { Icon(Icons.Rounded.GridView, "Menü") }
                        }

                        // phones: the button row gets the whole width, play/pause sits above it
                        val narrow = with(density) { w.toDp() } < 600.dp
                        Column(Modifier.align(Alignment.BottomStart).then(if (narrow) Modifier.fillMaxWidth() else Modifier), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            AnimatedContent(
                                panel,
                                transitionSpec = {
                                    (fadeIn(tween(260)) + slideInVertically(spring(dampingRatio = 0.82f, stiffness = 420f)) { it / 6 }) togetherWith
                                        (fadeOut(tween(160)) + slideOutVertically(tween(200)) { it / 8 }) using SizeTransform(clip = false)
                                },
                                contentAlignment = Alignment.BottomStart, label = "panel",
                            ) { pnl ->
                                when (pnl) {
                                    Panel.SPEED -> SpeedPanel(settings.rpm, g) { poke++ }
                                    Panel.DESIGN -> DesignPanel(art, track, settings.selectedDesignId, settings.hiddenDesigns, g, onEdit = { poke++; panel = Panel.EDIT }) { poke++ }
                                    Panel.EDIT -> EditPanel(design, art, g) { poke++ }
                                    Panel.LYRICS -> LyricsStylePanel(settings, art, lyricsLook, g, startTab) { poke++ }
                                    Panel.LAYOUT -> LayoutPanel(settings, art, g, lyricsOn && landscape, startTab, lyricsBelow = lyricsOn && !landscape && !only, onArrange = { poke++; panel = Panel.ARRANGE }) { poke++ }
                                    Panel.ARRANGE -> ArrangeHelp(g, settings.discOnTop, if (lyricsOn && landscape && !only) settings.lyricsLeft else null,
                                        onSides = { left -> poke++; Prefs.update { it.copy(lyricsLeft = left) } },
                                        onColors = { p, t -> poke++; openFromArrange(p, t) },
                                        onOrder = { top -> poke++; Prefs.update { it.copy(discOnTop = top) } }, onReset = {
                                        poke++; Prefs.update { it.withDefaultLayout().copy(clockDX = 0f, clockDY = 0f, clockScale = 1f) }
                                    }) { panel = Panel.NONE }
                                    Panel.BACKGROUND -> BackgroundPanel(settings.bgMode, art, g, onAdjust = { poke++; panel = Panel.PHOTO }) { poke++ }
                                    Panel.PHOTO -> PhotoAdjustHelp(g, onReset = { poke++; app.vynl.data.PhotoBg.setFrame(1f, 0f, 0f) }) { poke++; panel = Panel.BACKGROUND }
                                    Panel.CLOCK -> ClockPanel(settings, art, g, startTab) { poke++ }
                                    Panel.EFFECTS -> EffectsPanel(settings, g) { poke++ }
                                    Panel.LOOKS -> LooksPanel(art, g) { poke++ }
                                    Panel.CONSOLE -> ConsolePanel(settings, g) { poke++ }
                                    Panel.NONE -> {}
                                }
                            }
                            if (fromArrange && panel != Panel.ARRANGE) IconChip(Icons.AutoMirrored.Rounded.ArrowBack, "Zurück zum Anordnen", true, g, Modifier.blockParentGestures().widthIn(max = 260.dp)) { poke++; panel = Panel.ARRANGE }
                            // the studio: every design setting is one tap away in the tab bar under the open panel
                            if (panel in studioCats.map { it.panel }) StudioNav(studioCats.filter { !(only && it.panel == Panel.LAYOUT) }, panel, g) { p ->
                                poke++; if (p != Panel.NONE) lastCat = p; panel = p
                            }
                            // lyrics too early / too late: right there while the buttons are shown
                            if (panel == Panel.NONE && settings.showLyrics && interactive && lyrics is app.vynl.lyrics.LyricsState.Synced) {
                                LyricsTimingPill(g, Modifier.align(if (narrow) Alignment.CenterHorizontally else Alignment.Start)) { poke++ }
                            }
                            // song progress + back / play / next (the free console is already on screen in "Frei")
                            if (narrow && panel == Panel.NONE && consoleMode != app.vynl.data.DecoConsole.FREE) app.vynl.ui.glass.DecoTransport(
                                st, glassLook, coverCols.bright, { poke++ },
                                Modifier.align(Alignment.CenterHorizontally).widthIn(max = 300.dp * settings.consoleScale).fillMaxWidth().blockParentGestures(),
                                scale = settings.consoleScale,
                            )
                            // three main buttons: design it, surprise me, arrange with the fingers
                            val studio = panel in studioCats.map { it.panel }
                            if (panel != Panel.ARRANGE && panel != Panel.PHOTO && !(narrow && studio)) {
                                val mains = buildList {
                                    add(Triple(Icons.Rounded.Tune, "Gestalten", 0))
                                    add(Triple(Icons.Rounded.Casino, "Überrasch mich", 1))
                                    if (!only && !isTv) add(Triple(Icons.Rounded.OpenWith, "Anordnen", 2))
                                }
                                fun act(i: Int) {
                                    poke++
                                    when (i) {
                                        0 -> panel = if (studio) Panel.NONE else lastCat
                                        1 -> surprise(art)
                                        else -> panel = Panel.ARRANGE
                                    }
                                }
                                if (narrow) Row(
                                    Modifier.glass(g, RoundedCornerShape(24.dp)).fillMaxWidth().blockParentGestures().padding(6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    mains.forEach { (icon, label, i) ->
                                        if (i == 1) SplitSurprise(g, tall = true, Modifier.weight(1.25f), { act(1) }, { poke++; surpriseStyle(art) })
                                        else Tile(icon, label, i == 0 && studio, g, Modifier.weight(1f).testTag("bar_$label")) { act(i) }
                                    }
                                } else Row(
                                    pill.blockParentGestures().padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    mains.forEach { (icon, label, i) ->
                                        if (i == 1) SplitSurprise(g, tall = false, Modifier, { act(1) }, { poke++; surpriseStyle(art) })
                                        else Box(Modifier.testTag("bar_$label")) { Chip(icon, label, i == 0 && studio, g, if (i == 0) controlsFocus else null) { act(i) } }
                                    }
                                }
                            }
                        }
                        // bottom right: song progress + transport
                        if (!narrow && consoleMode != app.vynl.data.DecoConsole.FREE) app.vynl.ui.glass.DecoTransport(
                            st, glassLook, coverCols.bright, { poke++ },
                            Modifier.align(Alignment.BottomEnd).width(250.dp * settings.consoleScale).blockParentGestures(),
                            scale = settings.consoleScale,
                        )
                    }
                }
            }
        }
    }
}

/** Reads the ticking playback position in its own small scope, so only [content] is rebuilt when it moves. */
@Composable
private fun WithPosition(now: androidx.compose.runtime.LongState, st: app.vynl.music.PlayerState, content: @Composable (Long) -> Unit) {
    content(st.currentPosition(now.longValue))
}

/** The design areas of the studio, in the order of the tab bar. */
private class StudioCat(val panel: Panel, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val studioCats = listOf(
    // first: own saved styles (record + colours + lyrics + clock + background under one name)
    StudioCat(Panel.LOOKS, "Meine Stile", Icons.Rounded.Bookmarks),
    StudioCat(Panel.DESIGN, "Platten", Icons.Rounded.Album),
    StudioCat(Panel.EDIT, "Farben", Icons.Rounded.Palette),
    StudioCat(Panel.BACKGROUND, "Hintergrund", Icons.Rounded.Wallpaper),
    StudioCat(Panel.LYRICS, "Lyrics", Icons.Rounded.TextFields),
    StudioCat(Panel.CLOCK, "Uhr", Icons.Rounded.Schedule),
    StudioCat(Panel.EFFECTS, "Licht", Icons.Rounded.AutoAwesome),
    StudioCat(Panel.LAYOUT, "Layout", Icons.Rounded.Dashboard),
    StudioCat(Panel.SPEED, "Tempo", Icons.Rounded.Speed),
    StudioCat(Panel.CONSOLE, "Knöpfe", Icons.Rounded.PlayCircle),
)

/** Tab bar of the studio: all areas side by side, the open one highlighted, X closes. */
@Composable
private fun StudioNav(cats: List<StudioCat>, current: Panel, g: GlassColors, onPick: (Panel) -> Unit) {
    val c = g.content
    Row(
        Modifier.glass(g, RoundedCornerShape(22.dp)).blockParentGestures().widthIn(max = 640.dp)
            .horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        cats.forEach { cat ->
            val sel = cat.panel == current
            val tint = if (sel) (if (g.dark) Color.Black else Color.White) else c
            Column(
                Modifier.widthIn(min = 62.dp).clip(RoundedCornerShape(16.dp)).background(if (sel) c else Color.Transparent)
                    .testTag("tab_${cat.label}").tap { onPick(cat.panel) }.padding(horizontal = 8.dp, vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(cat.icon, null, Modifier.size(20.dp), tint = tint)
                Text(cat.label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
            }
        }
        Box(
            Modifier.align(Alignment.CenterVertically).padding(start = 4.dp).size(40.dp).clip(CircleShape).background(c.copy(alpha = 0.09f))
                .testTag("tab_close").tap { onPick(Panel.NONE) },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.Close, "Schließen", Modifier.size(20.dp), tint = c) }
    }
}

/** Phone button: icon over a short label, big enough to hit with a thumb. */
@Composable
private fun Tile(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, active: Boolean, g: GlassColors, modifier: Modifier, onClick: () -> Unit) {
    val c = g.content
    val tint = if (active) (if (g.dark) Color.Black else Color.White) else c
    Column(
        modifier.heightIn(min = 58.dp).clip(RoundedCornerShape(16.dp))
            .background(if (active) c else c.copy(alpha = 0.08f))
            .tap(onClick).padding(vertical = 8.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = tint)
        Text(text, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false, color = tint,
            overflow = TextOverflow.Clip, modifier = Modifier.padding(top = 3.dp))
    }
}

@Composable
private fun Chip(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, active: Boolean, g: GlassColors, focus: FocusRequester? = null, onClick: () -> Unit) {
    val c = g.content
    Row(
        Modifier.clip(RoundedCornerShape(50))
            .background(if (active) c else c.copy(alpha = 0.1f))
            .then(if (focus != null) Modifier.focusRequester(focus) else Modifier)
            .tap(onClick).padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val tint = if (active) (if (g.dark) Color.Black else Color.White) else c
        Icon(icon, null, Modifier.size(18.dp), tint = tint)
        Text(" $text", style = MaterialTheme.typography.labelLarge, maxLines = 1, color = tint)
    }
}

@Composable
private fun SpeedPanel(rpm: Float, g: GlassColors, onInteract: () -> Unit) {
    val onBg = g.content
    Column(
        Modifier.panelWidth(320.dp).glass(g, RoundedCornerShape(26.dp)).blockParentGestures().padding(14.dp),
    ) {
        Text("Drehgeschwindigkeit: ${rpm.roundToInt()} U/min", style = MaterialTheme.typography.labelLarge)
        // curved scale: the slow end gets most of the slider, so small steps around "Chill" are easy
        val span = MAX_RPM - MIN_RPM
        GlassSlider(
            kotlin.math.sqrt(((rpm - MIN_RPM) / span).coerceIn(0f, 1f)),
            { p -> onInteract(); Prefs.update { it.copy(rpm = MIN_RPM + span * p * p) } },
            0f..1f, g, Modifier.padding(vertical = 6.dp),
        )
        SpinSpeed.entries.chunked(3).forEach { row -> Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { s ->
                val sel = abs(s.rpm - rpm) < 0.5f
                Text(
                    s.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (sel) (if (g.dark) Color.Black else Color.White) else onBg,
                    modifier = Modifier.clip(RoundedCornerShape(50))
                        .background(if (sel) onBg else onBg.copy(alpha = 0.1f))
                        .tap { onInteract(); Prefs.update { it.copy(rpm = s.rpm) } }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        } }
    }
}

/**
 * Quick picker: the prettiest records first, the "Auto" ones rendered with the current cover.
 * Two rows to scroll through. Long-press a record: edit, hide (built-in) or delete (your own). "+" makes a new one.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun DesignPanel(art: Bitmap?, track: Track?, selectedId: String, hidden: Set<String>, g: GlassColors, onEdit: () -> Unit, onInteract: () -> Unit) {
    val designs by DesignStore.designs.collectAsStateWithLifecycle()
    val list = remember(designs, hidden) { app.vynl.data.Presets.sorted(designs.filter { it.id !in hidden && it.id != DesignStore.LIVE_ID }) }
    var menuFor by remember { mutableStateOf<String?>(null) }
    Column(Modifier.panelWidth(600.dp).glass(g, RoundedCornerShape(26.dp)).blockParentGestures().panelScroll().padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)) {
            Text("Platten", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            if (hidden.isNotEmpty()) {
                Text("${hidden.size} ausgeblendet · zeigen", style = MaterialTheme.typography.labelMedium, color = g.subtle,
                    modifier = Modifier.clip(RoundedCornerShape(50)).tap { onInteract(); Prefs.update { it.copy(hiddenDesigns = emptySet()) } }
                        .padding(horizontal = 8.dp, vertical = 2.dp))
            }
            Text("Farben anpassen", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(50)).tap(onEdit).padding(horizontal = 10.dp, vertical = 10.dp))
        }
        Text("${list.size} Platten  ·  zur Seite wischen für mehr", style = MaterialTheme.typography.labelSmall, color = g.subtle,
            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
        androidx.compose.foundation.lazy.grid.LazyHorizontalGrid(
            rows = androidx.compose.foundation.lazy.grid.GridCells.Fixed(2),
            modifier = Modifier.height(212.dp).fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(end = 40.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item(key = "new") {
                Column(
                    Modifier.width(74.dp).clip(RoundedCornerShape(12.dp))
                        .clickable {
                            onInteract()
                            val n = DesignStore.designs.value.count { !it.builtIn && it.id != DesignStore.LIVE_ID } + 1
                            val d = VinylRenderer.resolve(DesignStore.current(), art).copy(
                                id = java.util.UUID.randomUUID().toString(), name = "Mein Vinyl $n", builtIn = false)
                            DesignStore.save(d)
                            Prefs.update { it.copy(selectedDesignId = d.id) }
                            onEdit()
                        }.padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.size(64.dp).clip(CircleShape).border(1.5.dp, g.content.copy(alpha = 0.4f), CircleShape), contentAlignment = Alignment.Center) {
                        Text("+", style = MaterialTheme.typography.headlineMedium, color = g.content)
                    }
                    Text("Neue Platte", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
            items(list.size, key = { list[it].id }) { i ->
                val d = list[i]
                val sel = d.id == selectedId
                Box {
                    Column(
                        Modifier.width(74.dp).animateItem().clip(RoundedCornerShape(12.dp))
                            .background(if (sel) g.selected else Color.Transparent)
                            .combinedClickable(
                                onClick = { onInteract(); Prefs.update { it.copy(selectedDesignId = d.id) }; MediaHub.refresh() },
                                onLongClick = { onInteract(); menuFor = d.id },
                            )
                            .padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        DiscPreview(d, art, Modifier.size(64.dp), track?.title)
                        Text(d.name, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    androidx.compose.material3.DropdownMenu(expanded = menuFor == d.id, onDismissRequest = { menuFor = null }) {
                        androidx.compose.material3.DropdownMenuItem(text = { Text("Bearbeiten") }, onClick = {
                            menuFor = null; Prefs.update { it.copy(selectedDesignId = d.id) }; onEdit()
                        })
                        if (d.builtIn) androidx.compose.material3.DropdownMenuItem(text = { Text("Ausblenden") }, onClick = {
                            menuFor = null; Prefs.update { it.copy(hiddenDesigns = it.hiddenDesigns + d.id) }
                        }) else androidx.compose.material3.DropdownMenuItem(text = { Text("Löschen") }, onClick = {
                            menuFor = null; DesignStore.delete(d.id)
                        })
                    }
                }
            }
        }
        Text("Gedrückt halten: bearbeiten, ausblenden oder löschen", style = MaterialTheme.typography.labelSmall, color = g.subtle,
            modifier = Modifier.padding(start = 4.dp, top = 2.dp))
        Text("Tonarm", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 6.dp))
        val s by Prefs.settings.collectAsStateWithLifecycle()
        TonearmPicker(s.tonearmStyle, g, onInteract)
        Spacer(Modifier.height(8.dp))
        SliderRow("Spiegelung", "${(s.sheen * 100).roundToInt()} %", g) { m -> GlassSlider(s.sheen, { v -> onInteract(); Prefs.update { it.copy(sheen = v) } }, 0f..1f, g, m) }
    }
}

/**
 * "Überrasch mich": a complete random look that still fits the cover - a pretty record (mostly the
 * cover-coloured ones), a background, sometimes a frame and a crooked cover, tonearm and lyrics font.
 */
private fun surprise(art: Bitmap?, seed: Long = System.nanoTime(), perSong: Boolean = false, keepBg: Boolean = false) {
    val r = kotlin.random.Random(seed)
    fun <T> List<T>.pick() = this[r.nextInt(size)]
    // read the cover: how bright, how colourful, warm or cool - and build everything from that
    val pal = ColorUtil.palette(art, 4)
    val dom = ColorUtil.dominant(art)
    val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(dom, it) }
    val light = art != null && ColorUtil.isLight(dom)
    val vivid = pal.maxOfOrNull { ColorUtil.saturation(it) } ?: 0f
    val warm = hsv[1] > 0.15f && (hsv[0] < 70f || hsv[0] > 300f)
    val cur = Prefs.settings.value

    val records = when {
        light -> listOf("preset_auto_floral", "preset_auto_lily", "preset_auto", "preset_floral_cream", "preset_auto_splatter")
        vivid > 0.6f -> listOf("preset_auto_galaxy", "preset_auto_splatter", "preset_auto_smoke", "preset_auto")
        warm -> listOf("preset_auto_smoke", "preset_auto", "preset_espresso", "preset_rose", "preset_auto_floral")
        else -> listOf("preset_auto_galaxy", "preset_auto_smoke", "preset_lily_night", "preset_auto_lily", "preset_auto")
    }
    val backgrounds = when {
        light && warm -> listOf(BgMode.COVER_LIGHT, BgMode.GRADIENT, BgMode.LINEN, BgMode.SUNSET, BgMode.MARBLE)
        light -> listOf(BgMode.COVER_LIGHT, BgMode.GRADIENT, BgMode.MARBLE, BgMode.WINTER, BgMode.LINEN)
        vivid > 0.6f -> listOf(BgMode.AURORA, BgMode.NEON, BgMode.SPOTLIGHT, BgMode.BLUR, BgMode.VELVET, BgMode.MESH)
        warm -> listOf(BgMode.COVER_DARK, BgMode.WOOD, BgMode.VELVET, BgMode.SPOTLIGHT, BgMode.BLUR)
        else -> listOf(BgMode.COVER_DARK, BgMode.STARS, BgMode.RAIN, BgMode.AURORA, BgMode.BLUR, BgMode.CONCRETE, BgMode.MESH)
    }.filter { it != cur.bgMode }
    val frames = when {
        warm -> listOf(app.vynl.data.CoverFrame.GOLD, app.vynl.data.CoverFrame.WOOD, app.vynl.data.CoverFrame.COLOR, app.vynl.data.CoverFrame.NONE)
        light -> listOf(app.vynl.data.CoverFrame.GALLERY, app.vynl.data.CoverFrame.COLOR, app.vynl.data.CoverFrame.NONE)
        else -> listOf(app.vynl.data.CoverFrame.METAL, app.vynl.data.CoverFrame.COLOR, app.vynl.data.CoverFrame.NONE, app.vynl.data.CoverFrame.MOSAIC)
    }
    val arms = when {
        warm && !light -> listOf(app.vynl.data.TonearmStyle.BLACK_GOLD, app.vynl.data.TonearmStyle.WOOD)
        light -> listOf(app.vynl.data.TonearmStyle.WHITE, app.vynl.data.TonearmStyle.CHROME)
        else -> listOf(app.vynl.data.TonearmStyle.CHROME, app.vynl.data.TonearmStyle.BLACK_GOLD)
    }
    // frame colour: the strongest cover colour, deep on dark scenes, soft on light ones
    val accent = pal.maxByOrNull { ColorUtil.saturation(it) } ?: dom
    val frameColor = if (light) ColorUtil.pastel(accent) else ColorUtil.darkTint(accent, 0.35f)
    val (font, fx) = clockLooks.pick()
    // your own photo stays when it is showing ("Bild bleibt"); only "Wechselt pro Lied" or the button may take another one.
    // A new look for every song never throws your photo away.
    // Where backgrounds come from is your choice: mixed, only the app's, or only your gallery photos.
    val hasPhoto = app.vynl.data.PhotoBg.has()
    val keepPhoto = perSong && cur.bgMode == BgMode.PHOTO && hasPhoto && cur.surpriseBg != 1
    val usePhoto = keepPhoto || when (cur.surpriseBg) {
        1 -> false
        2 -> hasPhoto
        else -> hasPhoto && r.nextInt(2) == 0
    }
    if (usePhoto && !perSong && !keepBg && app.vynl.data.PhotoBg.count() > 1) app.vynl.data.PhotoBg.selectRandom(r)
    Prefs.update {
        it.copy(
            selectedDesignId = records.pick(),
            bgMode = if (keepBg) cur.bgMode else if (usePhoto) BgMode.PHOTO else backgrounds.pick(),
            coverFrame = if (art == null) app.vynl.data.CoverFrame.NONE else frames.pick(),
            frameColor = frameColor,
            coverTilt = if (r.nextInt(3) == 0) (if (r.nextBoolean()) -5f else 5f) else 0f,
            discOnTop = r.nextInt(3) == 0,
            tonearmStyle = arms.pick(),
            lyricsFont = app.vynl.data.LyricsFont.entries.pick(),
            clockFont = font, clockEffect = fx,
        ).matchAll() // every colour follows the leading picture: the photo when it is the background, else the cover
    }
    MediaHub.refresh()
}

/**
 * The right half of "Überrasch mich": the picture behind stays. If the colours already follow it
 * ("Alles passt sich an"), they stay too - only fonts, the arrangement, tonearm, frame and the way the
 * lyrics appear change. Otherwise everything but the background gets a new look.
 */
private fun surpriseStyle(art: Bitmap?) {
    val cur = Prefs.settings.value
    if (!cur.autoMatch) {
        surprise(art, keepBg = true)
        shuffleArrangement()
        return
    }
    val r = kotlin.random.Random(System.nanoTime())
    fun <T> List<T>.pickOther(now: T) = filter { it != now }.ifEmpty { this }.let { it[r.nextInt(it.size)] }
    shuffleArrangement()
    val (font, fx) = clockLooks.filter { it.first != cur.clockFont || it.second != cur.clockEffect }.let { it[r.nextInt(it.size)] }
    Prefs.update {
        it.copy(
            lyricsFont = app.vynl.data.LyricsFont.entries.pickOther(cur.lyricsFont),
            lyricsMode = app.vynl.data.LyricsMode.entries.pickOther(cur.lyricsMode),
            clockFont = font, clockEffect = fx,
            tonearmStyle = app.vynl.data.TonearmStyle.entries.pickOther(cur.tonearmStyle),
            coverFrame = if (art == null) cur.coverFrame else app.vynl.data.CoverFrame.entries.pickOther(cur.coverFrame),
        )
    }
    MediaHub.refresh()
}

/** "Überrasch mich", split in two: left changes everything, right keeps the picture (and fitting colours). */
@Composable
private fun SplitSurprise(g: GlassColors, tall: Boolean, modifier: Modifier, onAll: () -> Unit, onStyle: () -> Unit) {
    val c = g.content
    Row(
        modifier.then(if (tall) Modifier.heightIn(min = 58.dp) else Modifier).clip(RoundedCornerShape(if (tall) 16.dp else 50.dp))
            .background(c.copy(alpha = 0.1f)).height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        @Composable
        fun Half(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, tag: String, m: Modifier, onClick: () -> Unit) {
            if (tall) Column(
                m.fillMaxHeight().tap(onClick).padding(vertical = 8.dp, horizontal = 2.dp).testTag(tag),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Icon(icon, null, Modifier.size(22.dp), tint = c)
                Text(text, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false, color = c,
                    overflow = TextOverflow.Clip, modifier = Modifier.padding(top = 3.dp))
            } else Row(m.tap(onClick).padding(horizontal = 12.dp, vertical = 11.dp).testTag(tag), verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, Modifier.size(18.dp), tint = c)
                Text(" $text", style = MaterialTheme.typography.labelLarge, maxLines = 1, color = c)
            }
        }
        Half(Icons.Rounded.Casino, if (tall) "Alles neu" else "Überrasch mich", "bar_Überrasch mich", if (tall) Modifier.weight(1f) else Modifier, onAll)
        Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 10.dp).background(c.copy(alpha = 0.3f)))
        Half(Icons.Rounded.AutoAwesome, if (tall) "Bild bleibt" else "Bild bleibt", "surpriseStyle", if (tall) Modifier.weight(1f) else Modifier, onStyle)
    }
}

/** All backgrounds as little previews, the painted ones with the current cover's colours. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun BackgroundPanel(selected: BgMode, art: Bitmap?, g: GlassColors, onAdjust: () -> Unit = {}, onInteract: () -> Unit) {
    val context = LocalContext.current
    val photoVersion by app.vynl.data.PhotoBg.version.collectAsStateWithLifecycle()
    val s by Prefs.settings.collectAsStateWithLifecycle()
    // Android's photo picker: no permission needed, you only share the pictures you choose - several at once
    val importScope = androidx.compose.runtime.rememberCoroutineScope()
    var importing by remember { mutableStateOf(false) }
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia(app.vynl.data.PhotoBg.MAX),
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        importing = true
        importScope.launch {
            val room = app.vynl.data.PhotoBg.MAX - app.vynl.data.PhotoBg.count()
            val n = app.vynl.data.PhotoBg.importAll(context, uris.take(room))
            importing = false
            if (n > 0) Prefs.update { it.copy(bgMode = BgMode.PHOTO).matchAll() }
            val msg = when {
                n == 0 -> "Das Bild ließ sich nicht öffnen – bitte ein anderes probieren"
                n < uris.size && uris.size > room -> "$n Bilder hinzugefügt – mehr als ${app.vynl.data.PhotoBg.MAX} gehen nicht"
                n < uris.size -> "$n von ${uris.size} Bildern hinzugefügt"
                n == 1 -> "Bild hinzugefügt"
                else -> "$n Bilder hinzugefügt"
            }
            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    // own video / GIF: copied into the app, replaces the old one
    var videoImporting by remember { mutableStateOf(false) }
    val videoPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        videoImporting = true
        importScope.launch {
            val r = app.vynl.data.VideoBg.import(context, uri)
            videoImporting = false
            when (r) {
                is app.vynl.data.VideoBg.Result.Ok -> { Prefs.update { it.copy(bgMode = BgMode.VIDEO) }; android.widget.Toast.makeText(context, "Läuft jetzt als Hintergrund", android.widget.Toast.LENGTH_SHORT).show() }
                is app.vynl.data.VideoBg.Result.Failed -> android.widget.Toast.makeText(context, r.why, android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }
    fun pickVideo(gif: Boolean) = videoPicker.launch(androidx.activity.result.PickVisualMediaRequest(
        if (gif) androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.SingleMimeType("image/gif")
        else androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.VideoOnly,
    ))
    val videoVer by app.vynl.data.VideoBg.version.collectAsStateWithLifecycle()
    val isTvHere = remember { Tv.isTv(context) }
    fun pick() {
        if (app.vynl.data.PhotoBg.count() >= app.vynl.data.PhotoBg.MAX) {
            android.widget.Toast.makeText(context, "Schon ${app.vynl.data.PhotoBg.MAX} Bilder – lösch erst eins mit ✕", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        picker.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
    val previews = androidx.compose.runtime.produceState<Map<BgMode, ImageBitmap>>(emptyMap(), art, photoVersion, videoVer) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            BgMode.entries.mapNotNull { m ->
                val b = if (m == BgMode.BLUR && art != null) blurred(art)
                    else if (m == BgMode.PHOTO) app.vynl.data.PhotoBg.render(192, 120, 0f, 0f)
                    else if (m == BgMode.VIDEO) app.vynl.data.VideoBg.still(192)
                    else if (m == BgMode.MESH) meshStill(art, 192, 120)
                    else app.vynl.render.Backdrops.render(m, 192, 120, art)
                b?.let { m to it.asImageBitmap() }
            }.toMap()
        }
    }.value
    Column(
        Modifier.panelWidth(380.dp).glass(g, RoundedCornerShape(26.dp)).blockParentGestures()
            .panelScroll().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Hintergrund", style = MaterialTheme.typography.labelLarge)
        if (app.vynl.data.PhotoBg.has()) SurpriseSource(s.surpriseBg, g, onInteract)
        if (selected == BgMode.PHOTO) {
            // your photos: tap = show it, ✕ = remove, + = add another (up to 30)
            val thumbs = androidx.compose.runtime.produceState<List<Pair<Int, ImageBitmap>>>(emptyList(), photoVersion) {
                value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    app.vynl.data.PhotoBg.slots().mapNotNull { i -> app.vynl.data.PhotoBg.thumb(i, 120, 80)?.let { i to it.asImageBitmap() } }
                }
            }.value
            // all your photos as a small grid (no sideways scrolling), up to 30
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                thumbs.forEach { (i, img) ->
                    val cur = i == app.vynl.data.PhotoBg.current
                    Box(
                        Modifier.size(64.dp, 46.dp).clip(RoundedCornerShape(10.dp))
                            .border(if (cur) 2.dp else 1.dp, if (cur) g.content else g.content.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                            .tap { onInteract(); app.vynl.data.PhotoBg.select(i) },
                    ) {
                        androidx.compose.foundation.Image(img, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                        if (cur && thumbs.size > 1) Icon(Icons.Rounded.Close, "Entfernen", tint = Color.White,
                            modifier = Modifier.align(Alignment.TopEnd).background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(bottomStart = 8.dp))
                                .tap { onInteract(); app.vynl.data.PhotoBg.remove(i) }.padding(4.dp).size(14.dp))
                    }
                }
                if (thumbs.size < app.vynl.data.PhotoBg.MAX) Box(
                    Modifier.size(64.dp, 46.dp).clip(RoundedCornerShape(10.dp)).background(g.content.copy(alpha = 0.08f))
                        .border(1.dp, g.content.copy(alpha = 0.25f), RoundedCornerShape(10.dp)).tap { onInteract(); pick() },
                    contentAlignment = Alignment.Center,
                ) {
                    if (importing) androidx.compose.material3.CircularProgressIndicator(Modifier.size(20.dp), color = g.content, strokeWidth = 2.dp)
                    else Icon(Icons.Rounded.Add, "Bilder hinzufügen", tint = g.content)
                }
            }
            if (thumbs.size > 1) Segmented(listOf("Bild bleibt", "Wechselt pro Lied"), if (s.photoRotate) 1 else 0, g) { i ->
                onInteract(); Prefs.update { it.copy(photoRotate = i == 1) }
            }
            IconChip(Icons.Rounded.OpenWith, "Bild verschieben & zoomen", false, g, Modifier.fillMaxWidth()) { onInteract(); onAdjust() }
            AutoMatchSwitch(g, onInteract)
            SliderRow("Unschärfe", "${(s.photoBlur * 100).roundToInt()} %", g) { m -> GlassSlider(s.photoBlur, { v -> onInteract(); Prefs.update { it.copy(photoBlur = if (v < 0.03f) 0f else v) } }, 0f..1f, g, m) }
            SliderRow("Abdunkeln", "${(s.photoDim * 100).roundToInt()} %", g) { m -> GlassSlider(s.photoDim, { v -> onInteract(); Prefs.update { it.copy(photoDim = v) } }, 0f..0.8f, g, m) }
        } else {
            IconChip(Icons.Rounded.AddPhotoAlternate, "Eigenes Bild aus der Galerie", false, g, Modifier.fillMaxWidth()) { onInteract(); pick() }
        }
        if (!selected.animated) {
            Text("Nasses Fenster davor – die Tropfen zeigen die Welt dahinter", color = g.subtle, style = MaterialTheme.typography.labelMedium)
            Segmented(app.vynl.data.GlassFx.entries.map { it.label }, s.glassFx.ordinal, g) { i ->
                onInteract(); Prefs.update { it.copy(glassFx = app.vynl.data.GlassFx.entries[i]) }
            }
        }
        if (selected == BgMode.VIDEO) VideoSection(s, g, videoImporting, onPick = { gif -> onInteract(); pickVideo(gif) }, onInteract = onInteract)
        if (selected == BgMode.MESH) {
            Text("Farbfluss: weiche Farben vom Cover fließen langsam ineinander – bei Pause fast still.", color = g.subtle, style = MaterialTheme.typography.bodySmall)
            SliderRow("Dunkle Ränder", "${(s.vignette * 100).roundToInt()} %", g) { m -> GlassSlider(s.vignette, { v -> onInteract(); Prefs.update { it.copy(vignette = v) } }, 0f..1f, g, m) }
        }
        // TV: no gallery to pick a video from (and videos are not sent over) - only Farbfluss
        BgMode.entries.filter { !(isTvHere && it == BgMode.VIDEO) }.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { m ->
                    val sel = m == selected
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                            .background(if (sel) g.selected else Color.Transparent)
                            .tap {
                                onInteract()
                                if (m == BgMode.PHOTO && !app.vynl.data.PhotoBg.has()) pick()
                                else if (m == BgMode.VIDEO && !app.vynl.data.VideoBg.has()) pickVideo(false)
                                else Prefs.update { it.copy(bgMode = m) }
                            }.padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val shape = RoundedCornerShape(10.dp)
                        Box(
                            Modifier.fillMaxWidth().height(46.dp).clip(shape).background(Color(backdropColor(m, art)))
                                .border(if (sel) 2.dp else 1.dp, if (sel) g.content else g.content.copy(alpha = 0.2f), shape),
                        ) {
                            previews[m]?.let { androidx.compose.foundation.Image(it, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop) }
                            if (m == BgMode.PHOTO && previews[m] == null) {
                                Icon(Icons.Rounded.AddPhotoAlternate, "Foto hinzufügen", Modifier.align(Alignment.Center).size(24.dp), tint = g.content)
                            }
                            if (m == BgMode.VIDEO) Icon(if (previews[m] == null) Icons.Rounded.VideoLibrary else Icons.Rounded.PlayCircle, "Video",
                                Modifier.align(Alignment.Center).size(22.dp), tint = if (previews[m] == null) g.content else Color.White)
                        }
                        Text(m.label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 3.dp))
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Text("Verlauf, Aurora, Spotlight und Sternenhimmel nehmen die Farben vom Cover – bei jedem Song anders.",
            color = g.subtle, style = MaterialTheme.typography.bodySmall)
    }
}

private fun DrawScope.drawDisc(fade: DiscFade, sheen: ImageBitmap, cx: Float, cy: Float, r: Float, @Suppress("UNUSED_PARAMETER") px0: Int, angle: Float, dust: ImageBitmap? = null) {
    val off = IntOffset((cx - r).roundToInt(), (cy - r).roundToInt())
    val px = (r * 2).roundToInt().coerceAtLeast(1)
    val disc = fade.current
    if (disc != null) {
        rotate(angle, Offset(cx, cy)) {
            val prev = fade.previous
            if (prev != null && fade.mix < 1f) drawImage(prev, dstOffset = off, dstSize = IntSize(px, px))
            drawImage(disc, dstOffset = off, dstSize = IntSize(px, px), alpha = if (prev != null) fade.mix else 1f)
            if (dust != null) drawImage(dust, dstOffset = off, dstSize = IntSize(px, px))
        }
    } else {
        drawCircle(Color(0xFF151515), r, Offset(cx, cy))
    }
    drawImage(sheen, dstOffset = off, dstSize = IntSize(px, px))
}

/** Bright, glowing version of a colour. */
private fun glowy(c: Int): Color {
    val hsv = FloatArray(3); android.graphics.Color.colorToHSV(c, hsv)
    hsv[1] = hsv[1].coerceIn(0.45f, 0.9f); hsv[2] = hsv[2].coerceAtLeast(0.9f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

/**
 * Two colours for the music light. From the cover: the two most colourful cover colours (so it changes
 * with every song); white; or the user's own colour with a neighbour shade.
 */
private fun vizColors(art: Bitmap?, mode: app.vynl.data.LyricsColorMode, own: Int): Pair<Color, Color> = when (mode) {
    app.vynl.data.LyricsColorMode.AUTO -> {
        val vivid = ColorUtil.palette(art, 5).sortedByDescending { ColorUtil.saturation(it) }
        val a = vivid.firstOrNull() ?: 0xFFFF5A8A.toInt()
        val b = vivid.getOrNull(1)?.takeIf { ColorUtil.saturation(it) > 0.2f } ?: a
        glowy(a) to glowy(b)
    }
    app.vynl.data.LyricsColorMode.WHITE -> Color.White to Color(0xFFDDE6FF)
    app.vynl.data.LyricsColorMode.CUSTOM -> {
        val hsv = FloatArray(3); android.graphics.Color.colorToHSV(own, hsv); hsv[0] = (hsv[0] + 30f) % 360f
        Color(own) to Color(android.graphics.Color.HSVToColor(hsv))
    }
}

/** Gentle pulse when the real sound is not used: a calm beat (tempo depends on the song) plus slow waves. */
private fun simulatedBands(ms: Long, key: String?, playing: Boolean): FloatArray {
    val n = app.vynl.music.BeatHub.BANDS
    if (!playing) return FloatArray(n) { 0.08f }
    val h = (key?.hashCode() ?: 0)
    val bpm = 86 + ((h ushr 3) and 0x1F)
    val beatMs = 60_000f / bpm
    val phase = (ms % beatMs.toLong()) / beatMs
    val kick = kotlin.math.exp(-phase * 5f)
    val t = ms / 1000f
    return FloatArray(n) { i ->
        val f = i / (n - 1f)
        val wave = 0.5f + 0.5f * sin(t * (1.3f + f * 2.1f) + i * 0.9f + (h and 7))
        ((1f - f) * kick * 0.85f + wave * (0.25f + 0.25f * f) + 0.06f).coerceIn(0f, 1f)
    }
}

/** Light around the record: a glowing ring, bars or a soft wave, moving with the music. */
private fun DrawScope.drawMusicLight(style: app.vynl.data.Visualizer, bands: FloatArray, cx: Float, cy: Float, r: Float, cols: Pair<Color, Color>, strength: Float, ms: Long) {
    val col = cols.first
    val col2 = cols.second
    if (bands.isEmpty()) return
    val bass = (bands[0] + bands[1] + bands[2] + bands.getOrElse(3) { 0f }) / 4f
    val c = Offset(cx, cy)
    when (style) {
        app.vynl.data.Visualizer.GLOW -> {
            val outer = r * (1.12f + 0.22f * bass * strength)
            val inner = r * 0.96f / outer
            drawCircle(
                androidx.compose.ui.graphics.Brush.radialGradient(
                    0f to Color.Transparent, inner to col.copy(alpha = (0.35f + 0.5f * bass) * strength),
                    (inner + 1f) / 2f to col2.copy(alpha = 0.2f * strength), 1f to Color.Transparent,
                    center = c, radius = outer,
                ), outer, c,
            )
        }
        app.vynl.data.Visualizer.BARS -> {
            val count = 72
            val rot = (ms / 120f) % 360f
            for (i in 0 until count) {
                // mirrored, so the bass sits at the top and bottom
                val bi = ((if (i < count / 2) i else count - 1 - i) * bands.size / (count / 2)).coerceIn(0, bands.size - 1)
                val v = bands[bi]
                val a = Math.toRadians((i * 360f / count + rot).toDouble())
                val dx = cos(a).toFloat(); val dy = sin(a).toFloat()
                val r0 = r * 1.035f
                val r1 = r0 + r * (0.02f + 0.2f * v * strength)
                val mixT = kotlin.math.abs((i % (count / 2)) / (count / 2f) * 2f - 1f)
                drawLine(androidx.compose.ui.graphics.lerp(col, col2, mixT).copy(alpha = 0.55f + 0.4f * v), Offset(cx + dx * r0, cy + dy * r0), Offset(cx + dx * r1, cy + dy * r1),
                    strokeWidth = r * 0.018f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            }
        }
        app.vynl.data.Visualizer.WAVE -> {
            val pts = 160
            listOf(0f to 1f, 0.6f to 0.45f).forEach { (shift, alpha) ->
                val path = androidx.compose.ui.graphics.Path()
                for (k in 0..pts) {
                    val f = k / pts.toFloat()
                    val pos = (kotlin.math.abs(f * 2f - 1f)) * (bands.size - 1)
                    val i0 = pos.toInt().coerceIn(0, bands.size - 1); val i1 = (i0 + 1).coerceAtMost(bands.size - 1)
                    val v = bands[i0] + (bands[i1] - bands[i0]) * (pos - i0)
                    val ang = f * 2 * Math.PI + ms / 2400.0 + shift
                    val rr = r * (1.05f + 0.12f * v * strength + 0.012f * sin(f * 40f + ms / 300f))
                    val x = cx + cos(ang).toFloat() * rr; val y = cy + sin(ang).toFloat() * rr
                    if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                drawPath(path, (if (shift == 0f) col else col2).copy(alpha = 0.8f * alpha), style = androidx.compose.ui.graphics.drawscope.Stroke(r * 0.012f))
            }
            drawCircle(col.copy(alpha = 0.12f * strength * (0.5f + bass)), r * 1.1f, c)
        }
        app.vynl.data.Visualizer.HAIRLINE -> {
            // a single fine line around the record, gently breathing with the music - quiet, like iOS
            val hair = maxOf(1f, r * 0.0045f)
            val pts = 220
            val path = androidx.compose.ui.graphics.Path()
            for (k in 0..pts) {
                val f = k / pts.toFloat()
                val pos = (kotlin.math.abs(f * 2f - 1f)) * (bands.size - 1)
                val i0 = pos.toInt().coerceIn(0, bands.size - 1); val i1 = (i0 + 1).coerceAtMost(bands.size - 1)
                val v = bands[i0] + (bands[i1] - bands[i0]) * (pos - i0)
                val ang = f * 2 * Math.PI - Math.PI / 2 + ms / 9000.0
                val rr = r * (1.045f + 0.035f * v * strength)
                val x = cx + cos(ang).toFloat() * rr; val y = cy + sin(ang).toFloat() * rr
                if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path, androidx.compose.ui.graphics.Brush.sweepGradient(listOf(col, col2, col), c),
                alpha = 0.55f + 0.4f * bass * strength, style = androidx.compose.ui.graphics.drawscope.Stroke(hair))
            // a second, still ring: the "rest" position, very faint
            drawCircle(col.copy(alpha = 0.16f), r * 1.075f, c, style = androidx.compose.ui.graphics.drawscope.Stroke(hair * 0.7f))
        }
        app.vynl.data.Visualizer.OFF -> {}
    }
}

/** While moving the photo: what to do, reset, done. */
@Composable
private fun PhotoAdjustHelp(g: GlassColors, onReset: () -> Unit, onDone: () -> Unit) {
    Column(
        Modifier.panelWidth(420.dp).glass(g, RoundedCornerShape(24.dp)).blockParentGestures().padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Ein Finger verschiebt das Bild  ·  zwei Finger zoomen", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconChip(Icons.Rounded.Refresh, "Zurücksetzen", false, g, Modifier.weight(1f), onReset)
            IconChip(Icons.Rounded.Check, "Fertig", true, g, Modifier.weight(1f), onDone)
        }
    }
}


/** Shown while arranging: how it works, reset and done. */
@Composable
private fun ArrangeHelp(
    g: GlassColors, discOnTop: Boolean, lyricsLeft: Boolean?, onSides: (Boolean) -> Unit, onColors: (Panel, Int) -> Unit,
    onOrder: (Boolean) -> Unit, onReset: () -> Unit, onDone: () -> Unit,
) {
    Column(
        Modifier.panelWidth(460.dp).glass(g, RoundedCornerShape(24.dp)).blockParentGestures().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // the one button that does it for you
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconChip(Icons.Rounded.Casino, "Zufällig anordnen", true, g, Modifier.weight(1.5f).testTag("shuffleArrange")) { shuffleArrangement() }
            IconChip(Icons.Rounded.Refresh, "Standard", false, g, Modifier.weight(1f), onReset)
            IconChip(Icons.Rounded.Check, "Fertig", false, g, Modifier.weight(1f), onDone)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Segmented(listOf("Platte hinten", "Platte vorn"), if (discOnTop) 1 else 0, g, Modifier.weight(1f)) { i -> onOrder(i == 1) }
            if (lyricsLeft != null) Segmented(listOf("Lyrics rechts", "links"), if (lyricsLeft) 1 else 0, g, Modifier.weight(1f)) { i -> onSides(i == 1) }
        }
        Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                Triple(Icons.Rounded.Palette, "Platte", Panel.EDIT to 0), Triple(Icons.Rounded.CropSquare, "Rahmen", Panel.LAYOUT to 1),
                Triple(Icons.Rounded.Schedule, "Uhr", Panel.CLOCK to 1), Triple(Icons.Rounded.TextFields, "Lyrics", Panel.LYRICS to 1),
                Triple(Icons.Rounded.AutoAwesome, "Licht", Panel.EFFECTS to 0), Triple(Icons.Rounded.Wallpaper, "Hintergrund", Panel.BACKGROUND to 0),
            ).forEach { (icon, label, target) -> IconChip(icon, label, false, g, Modifier) { onColors(target.first, target.second) } }
        }
        Text("Ziehen verschiebt  ·  zwei Finger: Größe & Drehen  ·  antippen: Farben",
            style = MaterialTheme.typography.labelSmall, color = g.subtle, modifier = Modifier.padding(start = 4.dp))
    }
}

/**
 * "Zufällig anordnen": record and cover play around a little - the record sticks out more or less, sits
 * in front of or behind the cover, one of them a bit bigger, the cover sometimes slightly crooked.
 * Always a different look than the one before; the scene stays in the middle.
 */
private fun shuffleArrangement() {
    val r = kotlin.random.Random(System.nanoTime())
    val cur = Prefs.settings.value
    val looks = listOf(
        // classic: record half out behind the cover
        floatArrayOf(0.72f, 1f, 1f, 0f, 0f),
        // record all the way out
        floatArrayOf(1f, 0.95f, 0.95f, 0f, 0f),
        // big record peeking out, small cover in front
        floatArrayOf(0.62f, 1.15f, 0.82f, 0f, 0f),
        // record on top of the cover, overlapping
        floatArrayOf(0.5f, 0.92f, 1f, 1f, 0f),
        // big cover, small record tucked behind
        floatArrayOf(0.45f, 0.82f, 1.1f, 0f, 0f),
        // crooked cover, record in front
        floatArrayOf(0.66f, 1f, 0.95f, 1f, 1f),
        // just a little bit out
        floatArrayOf(0.35f, 1f, 1.05f, 0f, 1f),
    )
    var pick: FloatArray
    do {
        pick = looks[r.nextInt(looks.size)]
    } while (kotlin.math.abs(pick[0] - cur.discOut) < 0.03f && (pick[3] > 0.5f) == cur.discOnTop && looks.size > 1)
    // a little variation inside every look
    fun jitter(v: Float, a: Float) = v + (r.nextFloat() * 2f - 1f) * a
    Prefs.update {
        it.copy(
            discOut = jitter(pick[0], 0.05f).coerceIn(0.3f, 1f),
            discScale = jitter(pick[1], 0.03f),
            coverScale = jitter(pick[2], 0.03f),
            discOnTop = pick[3] > 0.5f,
            coverTilt = if (pick[4] > 0.5f) (if (r.nextBoolean()) -1f else 1f) * (4f + r.nextFloat() * 4f) else 0f,
            sceneX = 0f, sceneY = 0f, sceneZoom = 1f,
        )
    }
}

/** Font + effect pairs that look good together; colours always come from the cover. */
private val clockLooks = listOf(
    app.vynl.data.ClockFont.THIN to app.vynl.data.ClockEffect.REFLECT,
    app.vynl.data.ClockFont.THIN to app.vynl.data.ClockEffect.SHADOW,
    app.vynl.data.ClockFont.ELEGANT to app.vynl.data.ClockEffect.GRADIENT,
    app.vynl.data.ClockFont.HAND to app.vynl.data.ClockEffect.NEON,
    app.vynl.data.ClockFont.DIGITAL to app.vynl.data.ClockEffect.NEON,
    app.vynl.data.ClockFont.POSTER to app.vynl.data.ClockEffect.SHADOW,
    app.vynl.data.ClockFont.POSTER to app.vynl.data.ClockEffect.OUTLINE,
    app.vynl.data.ClockFont.MODERN to app.vynl.data.ClockEffect.GRADIENT,
    app.vynl.data.ClockFont.CLASSIC to app.vynl.data.ClockEffect.REFLECT,
    app.vynl.data.ClockFont.MARKER to app.vynl.data.ClockEffect.SHADOW,
)

private fun clockStyleFor(seed: Long) {
    val r = kotlin.random.Random(seed xor 0x5EEDL)
    val (font, fx) = clockLooks[r.nextInt(clockLooks.size)]
    Prefs.update { it.copy(clockFont = font, clockEffect = fx, clockColorMode = if (it.autoMatch) app.vynl.data.ClockColor.AUTO else app.vynl.data.ClockColor.DARK) }
}

/** Which backgrounds "Überrasch mich" may pick: mixed, only the app's own, or only your gallery photos. */
@Composable
private fun SurpriseSource(sel: Int, g: GlassColors, onInteract: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Casino, null, Modifier.padding(end = 8.dp).size(18.dp), tint = g.subtle)
        Segmented(listOf("Gemischt", "Nur App", "Nur Galerie"), sel, g, Modifier.weight(1f).testTag("surpriseBg")) { i ->
            onInteract(); Prefs.update { it.copy(surpriseBg = i) }
        }
    }
    Text(
        when (sel) {
            1 -> "„Überrasch mich“ nimmt nur die Hintergründe der App."
            2 -> "„Überrasch mich“ nimmt nur deine Bilder aus der Galerie."
            else -> "„Überrasch mich“ mischt: mal ein App-Hintergrund, mal eins deiner Bilder."
        },
        color = g.subtle, style = MaterialTheme.typography.bodySmall,
    )
}

/**
 * Schlaf-Modus over the scene: the room gets darker and warmer bit by bit, a few stars come out and twinkle
 * slowly, a small moon shows how long it's left. At the end: dark, a crescent moon and "Gute Nacht".
 */
@Composable
private fun DreamOverlay(d: app.vynl.music.SleepTimer.Dream, p: Float, interactive: Boolean) {
    val shown by animateFloatAsState(if (d.done) 1f else p, tween(2000), label = "dreamP")
    val t = rememberInfiniteTransition(label = "dream")
    val tw by t.animateFloat(0f, (2 * Math.PI).toFloat(), infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "tw")
    val stars = remember { List(34) { i -> val r = kotlin.random.Random(i * 977L); floatArrayOf(r.nextFloat(), r.nextFloat() * 0.75f, r.nextFloat() * 6.28f, 0.6f + r.nextFloat() * 1.6f) } }
    Box(Modifier.fillMaxSize().then(if (d.done && interactive) Modifier.pointerInput(Unit) { detectTapGestures { app.vynl.music.SleepTimer.dismissDream() } } else Modifier)) {
        Canvas(Modifier.fillMaxSize()) {
            // warm dusk: darker towards the edges, an amber touch in the middle
            val dark = if (d.done) 0.93f else 0.08f + 0.62f * shown
            drawRect(Color(0xFF07040C).copy(alpha = dark))
            drawRect(Brush.radialGradient(listOf(Color(0xFFFF9A3C).copy(alpha = 0.10f * shown), Color.Transparent),
                center = Offset(size.width / 2, size.height * 0.55f), radius = size.maxDimension * 0.6f))
            drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f * shown)),
                center = center, radius = size.maxDimension * 0.75f))
            // stars come out after the first third
            val sa = ((shown - 0.25f) / 0.5f).coerceIn(0f, 1f)
            if (sa > 0f) stars.forEach { st ->
                val a = sa * (0.35f + 0.65f * (0.5f + 0.5f * kotlin.math.sin(tw * st[3] + st[2])))
                drawCircle(Color(0xFFFFF4DC).copy(alpha = a * 0.85f), radius = st[3] * 1.6f, center = Offset(st[0] * size.width, st[1] * size.height))
            }
            if (d.done) {
                // crescent moon
                val r = size.minDimension * 0.07f
                val c = Offset(size.width / 2, size.height * 0.42f)
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE7B0).copy(alpha = 0.25f), Color.Transparent), center = c, radius = r * 3.2f), r * 3.2f, c)
                val moon = androidx.compose.ui.graphics.Path().apply {
                    addOval(androidx.compose.ui.geometry.Rect(c, r))
                    val cut = androidx.compose.ui.graphics.Path().apply { addOval(androidx.compose.ui.geometry.Rect(c + Offset(r * 0.45f, -r * 0.3f), r * 0.9f)) }
                    op(this, cut, androidx.compose.ui.graphics.PathOperation.Difference)
                }
                drawPath(moon, Color(0xFFFFE7B0))
            }
        }
        if (d.done) {
            Column(Modifier.align(Alignment.Center).padding(top = 180.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Gute Nacht", color = Color(0xFFFFE7B0), fontSize = 34.sp, fontFamily = FontFamily.Serif)
                Text("Antippen zum Aufwachen", color = Color.White.copy(alpha = 0.35f), fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
            }
        } else {
            val left = ((d.end - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0) + 59_999) / 60_000
            Text("☾  Schlaf-Modus · noch $left Min.", color = Color(0xFFFFE7B0).copy(alpha = 0.45f + 0.2f * shown), fontSize = 13.sp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp))
        }
    }
}


/** Four deep colours from the picture for "Farbfluss" - vivid, but dark enough for white text. */
private fun meshColors(art: Bitmap?): List<Color> {
    val pal = ColorUtil.palette(art, 5).sortedByDescending { ColorUtil.saturation(it) }
    if (pal.isEmpty()) return emptyList()
    fun at(i: Int) = pal[i % pal.size]
    return listOf(
        Color(ColorUtil.darkTint(at(0), 0.34f)), Color(ColorUtil.darkTint(at(1), 0.5f)),
        Color(ColorUtil.darkTint(at(2), 0.26f)), Color(ColorUtil.darkTint(at(0), 0.58f)),
    )
}

/** A still picture of "Farbfluss" for the tile in the background panel. */
private fun meshStill(art: Bitmap?, w: Int, h: Int): Bitmap {
    val cols = meshColors(art).ifEmpty { listOf(Color(0xFF2A1B3D), Color(0xFF44318D), Color(0xFFE98074), Color(0xFF0B3D63)) }
    val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(b)
    c.drawColor(cols[0].toArgb())
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    listOf(0.8f to 0.22f, 0.25f to 0.8f, 0.75f to 0.76f).forEachIndexed { i, (x, y) ->
        val r = maxOf(w, h) * 0.62f
        p.shader = android.graphics.RadialGradient(x * w, y * h, r, cols[(i + 1) % cols.size].copy(alpha = 0.85f).toArgb(), 0, android.graphics.Shader.TileMode.CLAMP)
        c.drawCircle(x * w, y * h, r, p)
    }
    return b
}

/** Background panel part for the own video / GIF: choose, trim, how it moves, darker / softer. */
@Composable
private fun VideoSection(s: app.vynl.data.Settings, g: GlassColors, importing: Boolean, onPick: (Boolean) -> Unit, onInteract: () -> Unit) {
    val ver by app.vynl.data.VideoBg.version.collectAsStateWithLifecycle()
    val has = remember(ver) { app.vynl.data.VideoBg.has() }
    val gif = remember(ver) { app.vynl.data.VideoBg.isGif }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        IconChip(Icons.Rounded.VideoLibrary, if (has && !gif) "Anderes Video" else "Video wählen", false, g, Modifier.weight(1f)) { onPick(false) }
        IconChip(Icons.Rounded.Gif, if (gif) "Anderes GIF" else "GIF wählen", false, g, Modifier.weight(1f)) { onPick(true) }
    }
    if (importing) Text("Wird kopiert …", color = g.subtle, style = MaterialTheme.typography.bodySmall)
    if (!has) {
        Text("Bis das Video da ist, fließen die Cover-Farben (Farbfluss). Videos bleiben auf diesem Gerät – sie werden nicht in die Cloud oder zum Fernseher geschickt.",
            color = g.subtle, style = MaterialTheme.typography.bodySmall)
        return
    }
    val dur = remember(ver) { app.vynl.data.VideoBg.durationMs }
    if (!gif && dur > 2000) {
        val start = remember(ver) { app.vynl.data.VideoBg.startMs }
        val end = remember(ver) { app.vynl.data.VideoBg.endMs.let { if (it <= 0L) dur else it } }
        fun t(ms: Long) = "${ms / 60000}:${((ms / 1000) % 60).toString().padStart(2, '0')}"
        Text("Ausschnitt", color = g.subtle, style = MaterialTheme.typography.labelMedium)
        SliderRow("Anfang", t(start), g) { m -> GlassSlider(start.toFloat() / dur, { v -> onInteract(); app.vynl.data.VideoBg.setTrim((v * dur).toLong(), end) }, 0f..1f, g, m) }
        SliderRow("Ende", t(end), g) { m -> GlassSlider(end.toFloat() / dur, { v -> onInteract(); app.vynl.data.VideoBg.setTrim(start, (v * dur).toLong()) }, 0f..1f, g, m) }
    }
    Segmented(app.vynl.data.VideoSync.entries.map { it.label }, s.videoSync.ordinal, g) { i -> onInteract(); Prefs.update { it.copy(videoSync = app.vynl.data.VideoSync.entries[i]) } }
    Text(
        when (s.videoSync) {
            app.vynl.data.VideoSync.LOOP -> "Das Video läuft immer weiter, auch wenn die Musik pausiert."
            app.vynl.data.VideoSync.MUSIC -> "Pause in der Musik: das Video wird langsam und bleibt stehen. Weiter: es läuft wieder."
            app.vynl.data.VideoSync.SONG -> "Bei jedem neuen Lied fängt das Video von vorne an."
        },
        color = g.subtle, style = MaterialTheme.typography.bodySmall,
    )
    SliderRow("Abdunkeln", "${(s.videoDim * 100).roundToInt()} %", g) { m -> GlassSlider(s.videoDim, { v -> onInteract(); Prefs.update { it.copy(videoDim = v) } }, 0f..0.7f, g, m) }
    if (android.os.Build.VERSION.SDK_INT >= 31) SliderRow("Unschärfe", "${(s.videoBlur * 100).roundToInt()} %", g) { m ->
        GlassSlider(s.videoBlur, { v -> onInteract(); Prefs.update { it.copy(videoBlur = if (v < 0.03f) 0f else v) } }, 0f..1f, g, m)
    }
    SliderRow("Dunkle Ränder", "${(s.vignette * 100).roundToInt()} %", g) { m -> GlassSlider(s.vignette, { v -> onInteract(); Prefs.update { it.copy(vignette = v) } }, 0f..1f, g, m) }
    LayoutChip("Video entfernen", false, g, Modifier.fillMaxWidth()) { onInteract(); app.vynl.data.VideoBg.remove(); Prefs.update { it.copy(bgMode = BgMode.MESH) } }
}

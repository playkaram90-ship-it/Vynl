package app.vynl.ui

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.os.BatteryManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.vynl.data.Settings
import app.vynl.music.Track
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/** Nachtuhr on/off, reachable from the clock panel and the screensaver. */
object NightClock {
    private val _on = MutableStateFlow(false)
    val on: StateFlow<Boolean> = _on.asStateFlow()
    fun show() { _on.value = true }
    fun hide() { _on.value = false }

    /** Night = 22 to 6 o'clock: then everything gets even darker and warmer. */
    fun isNight(now: Long = System.currentTimeMillis()): Boolean {
        val h = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
        return h >= 22 || h < 6
    }
}

/** Whether the device is on the charger right now (updates live). */
@Composable
fun rememberCharging(): Pair<Boolean, Int> {
    val context = LocalContext.current
    var state by remember { mutableStateOf(false to -1) }
    DisposableEffect(Unit) {
        fun read(i: Intent?) {
            if (i == null) return
            val st = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val lvl = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
            state = (st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL) to (if (lvl >= 0) lvl * 100 / scale else -1)
        }
        val r = object : BroadcastReceiver() { override fun onReceive(c: Context?, i: Intent?) = read(i) }
        read(runCatching { context.registerReceiver(r, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) }.getOrNull())
        onDispose { runCatching { context.unregisterReceiver(r) } }
    }
    return state
}

/**
 * Nachtuhr: the room goes dark and the clock - wherever it sat - glides into the middle and grows big
 * (morph). Under it the date, the next alarm and the battery while charging; at the bottom a small turning
 * record with the song. Everything drifts very slowly so nothing burns into the screen; at night it is
 * dimmer and warmer. Tap: everything glides back.
 *
 * [from] is where the normal clock sits (null if it is hidden: then the big one fades in from the middle).
 */
@Composable
fun NightClockOverlay(
    settings: Settings, art: Bitmap?, track: Track?, playing: Boolean, angle: () -> Float,
    from: Rect?, fromSp: Float, interactive: Boolean, v: Float,
) {
    if (v <= 0.001f) return
    val context = LocalContext.current
    val density = LocalDensity.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(30_000 - now % 30_000) } }
    val night = NightClock.isNight(now)
    val (charging, level) = rememberCharging()
    val alarm = remember(now / 60_000) {
        runCatching { (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).nextAlarmClock?.triggerTime }.getOrNull()
            ?.takeIf { it - now in 0..(16 * 3_600_000L) }
            ?.let { "⏰ " + SimpleDateFormat(if (settings.clock24h) "HH:mm" else "h:mm a", Locale.GERMAN).format(Date(it)) }
    }
    val date = remember(now / 60_000) { SimpleDateFormat("EEEE, d. MMMM", Locale.GERMAN).format(Date(now)) }
    // slow wander against burn-in: one lap takes about 20 minutes
    val t = rememberInfiniteTransition(label = "stand")
    val wander by t.animateFloat(0f, (2 * Math.PI).toFloat(), infiniteRepeatable(tween(20 * 60_000, easing = LinearEasing)), label = "w")
    val glow by t.animateFloat(0f, (2 * Math.PI).toFloat(), infiniteRepeatable(tween(8_000, easing = LinearEasing)), label = "g")
    var box by remember { mutableStateOf(IntSize.Zero) }
    var bigSize by remember { mutableStateOf(IntSize.Zero) }
    val warm = Color(0xFFFFD9A8)
    val dim = if (night) 0.62f else 0.9f

    Box(
        Modifier.fillMaxSize().onSizeChanged { box = it }.testTag("nightClock")
            .then(if (interactive) Modifier.pointerInput(Unit) { detectTapGestures { NightClock.hide() } } else Modifier),
    ) {
        // the room goes dark: deep blue-black, a faint warm glow behind the clock
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Color(0xFF05040A).copy(alpha = (if (night) 0.985f else 0.94f) * v))
            val c = Offset(size.width / 2, size.height * 0.45f)
            drawCircle(
                Brush.radialGradient(listOf((if (night) Color(0xFFFF8A3C) else Color(0xFF7C6CFF)).copy(alpha = 0.10f * v * (0.8f + 0.2f * sin(glow))), Color.Transparent),
                    center = c, radius = size.minDimension * 0.6f), size.minDimension * 0.6f, c,
            )
        }
        if (box.width == 0) return@Box
        val minDp = with(density) { minOf(box.width, box.height).toDp().value }
        val bigSp = (minDp * if (box.width > box.height) 0.30f else 0.26f).coerceAtMost(220f)
        val dx = with(density) { 14.dp.toPx() } * cos(wander)
        val dy = with(density) { 10.dp.toPx() } * sin(wander * 2)
        // the big clock: drawn big, scaled down to the small one's size at the start and moved to its place
        val target = Offset(box.width / 2f + dx, box.height * 0.42f + dy)
        val start = from?.center ?: target
        val s0 = if (from != null) (fromSp / bigSp).coerceIn(0.05f, 1f) else 0.6f
        val pos = start + (target - start) * v
        val scale = s0 + (1f - s0) * v
        ClockView(
            settings.copy(clockDate = false, clockSeconds = false), art, Color.White,
            TextUnit(bigSp, TextUnitType.Sp), center = true, alignEnd = false,
            modifier = Modifier
                .offset { IntOffset((pos.x - bigSize.width / 2f).roundToInt(), (pos.y - bigSize.height / 2f).roundToInt()) }
                .onSizeChanged { bigSize = it }.graphicsLayer {
                transformOrigin = TransformOrigin.Center
                scaleX = scale; scaleY = scale
                alpha = (if (from != null) 1f else v) * (1f - (1f - dim) * v)
            },
        )
        // date, alarm, battery: come in when the clock has arrived
        val late = ((v - 0.55f) / 0.45f).coerceIn(0f, 1f)
        Column(
            Modifier.fillMaxWidth()
                .offset { IntOffset(dx.roundToInt(), (target.y + bigSize.height * 0.40f + (1f - late) * 30.dp.toPx()).roundToInt()) }
                .graphicsLayer { alpha = late * dim },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(date, color = warm.copy(alpha = 0.8f), fontSize = (bigSp * 0.13f).coerceIn(15f, 30f).sp, fontFamily = FontFamily.Serif)
            val extras = listOfNotNull(alarm, if (charging && level >= 0) "⚡ $level %" else null)
            if (extras.isNotEmpty()) Text(extras.joinToString("     "), color = Color.White.copy(alpha = 0.45f),
                fontSize = (bigSp * 0.09f).coerceIn(12f, 20f).sp, modifier = Modifier.padding(top = 6.dp))
        }
        // bottom: a little turning record and the song
        if (track != null) Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp).widthIn(max = 520.dp)
                .offset { IntOffset((dx * 0.5f).roundToInt(), 0) }.graphicsLayer { alpha = late * dim * 0.9f },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(40.dp).graphicsLayer { rotationZ = if (playing) angle() else 0f }.clip(CircleShape).background(Color(0xFF111111)), contentAlignment = Alignment.Center) {
                if (art != null) Image(art.asImageBitmap(), null, Modifier.size(40.dp).clip(CircleShape).graphicsLayer { alpha = 0.85f })
                Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF05040A)))
            }
            Column {
                Text(track.title, color = Color.White.copy(alpha = 0.75f), fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(track.artist, color = Color.White.copy(alpha = 0.4f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (interactive) Text("Antippen zum Zurückkehren", color = Color.White.copy(alpha = 0.22f * late), fontSize = 11.sp,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 14.dp))
    }
}

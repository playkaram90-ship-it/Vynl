package app.vynl.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * How the phone is tilted, -1..1 on both axes, smoothed. Only listens while the screen is visible
 * and [enabled]; TVs and devices without the sensor just stay at zero.
 * Read the value only while drawing - then a tilt only repaints, it never rebuilds the screen.
 */
@Composable
fun rememberTilt(enabled: Boolean): State<Offset> {
    val context = LocalContext.current
    val tilt = remember { mutableStateOf(Offset.Zero) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(enabled, owner) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (!enabled || sm == null || sensor == null || Tv.isTv(context)) {
            tilt.value = Offset.Zero
            return@DisposableEffect onDispose { }
        }
        var x = 0f
        var y = 0f
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                // gravity in m/s²: ~9.8 = lying flat on its side, 0 = flat on the table
                val nx = (-e.values[0] / 9.81f).coerceIn(-1f, 1f)
                val ny = (e.values[1] / 9.81f).coerceIn(-1f, 1f)
                x += (nx - x) * 0.12f
                y += (ny - y) * 0.12f
                // only repaint when it really moved
                if (kotlin.math.abs(x - tilt.value.x) > 0.004f || kotlin.math.abs(y - tilt.value.y) > 0.004f) tilt.value = Offset(x, y)
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        var on = false
        fun start() { if (!on) { on = sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI) } }
        fun stop() { if (on) { sm.unregisterListener(listener); on = false } }
        val obs = LifecycleEventObserver { _, ev ->
            when (ev) {
                Lifecycle.Event.ON_RESUME -> start()
                Lifecycle.Event.ON_PAUSE -> stop()
                else -> {}
            }
        }
        owner.lifecycle.addObserver(obs)
        if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) start()
        onDispose { owner.lifecycle.removeObserver(obs); stop() }
    }
    return tilt
}

/**
 * A soft band of light across the record that wanders when the phone is tilted - like light from a
 * window gliding over real vinyl. Does not turn with the record.
 */
fun DrawScope.drawTiltSheen(cx: Float, cy: Float, r: Float, tilt: Offset, strength: Float = 1f) {
    if (strength <= 0f) return
    // the band crosses the record diagonally; tilting moves it over the record
    val shift = (tilt.x * 0.65f - tilt.y * 0.35f).coerceIn(-1f, 1f)
    val dir = Offset(0.7071f, 0.7071f) * r
    val c = Offset(cx, cy) + Offset(0.7071f, 0.7071f) * (shift * r * 0.9f)
    val a = (0.16f + 0.08f * kotlin.math.abs(shift)) * strength
    val brush = Brush.linearGradient(
        0f to Color.Transparent,
        0.38f to Color.Transparent,
        0.5f to Color.White.copy(alpha = a),
        0.62f to Color.Transparent,
        1f to Color.Transparent,
        start = c - dir, end = c + dir,
    )
    val clip = Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset(cx, cy), r)) }
    clipPath(clip) { drawRect(brush, topLeft = Offset(cx - r, cy - r), size = androidx.compose.ui.geometry.Size(r * 2, r * 2)) }
}

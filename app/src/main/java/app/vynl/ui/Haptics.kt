package app.vynl.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/**
 * One place for every vibration, so they all feel alike: short and subtle.
 * Uses the system's own haptic patterns (they follow the "Vibration beim Tippen" setting of the device)
 * and picks an older pattern on devices that don't have the newer one. TVs simply do nothing.
 */
@Stable
class HapticsHelper(private val view: View) {
    /** A tiny tick, e.g. while dragging the scrubber over a step. */
    fun tick() = perform(if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_FREQUENT_TICK else HapticFeedbackConstants.CLOCK_TICK)

    /** Normal button press. */
    fun tap() = perform(HapticFeedbackConstants.VIRTUAL_KEY)

    /** Something important happened (play/pause, preset applied, seek finished). */
    fun confirm() = perform(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY)

    /** A finger grabbed something (scrubber, console). */
    fun grab() = perform(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.GESTURE_START else HapticFeedbackConstants.LONG_PRESS)

    /** A switch was turned on / off. */
    fun toggle(on: Boolean) = perform(
        when {
            Build.VERSION.SDK_INT >= 34 -> if (on) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF
            else -> HapticFeedbackConstants.CLOCK_TICK
        },
    )

    /** Something isn't allowed (e.g. too many lines picked). */
    fun reject() = perform(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS)

    /** Snapped into place (segmented control, console grid, sheet detent). */
    fun snap() = perform(if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_TICK else HapticFeedbackConstants.CLOCK_TICK)

    private fun perform(type: Int) {
        runCatching { view.performHapticFeedback(type) }
    }
}

@Composable
fun rememberHaptics(): HapticsHelper {
    val view = LocalView.current
    return remember(view) { HapticsHelper(view) }
}

package app.vynl.ui

import android.app.UiModeManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import app.vynl.music.MediaListenerService

/**
 * Television (Google TV / Android TV - e.g. TCL, Philips, Sony, Xiaomi, Hisense):
 * no touch screen, everything with the remote's arrow keys, OK and Back.
 */
object Tv {
    fun isTv(context: Context): Boolean {
        val ui = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        val pm = context.packageManager
        val tv = ui?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
            (context.resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION ||
            pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
            pm.hasSystemFeature("android.software.leanback_only") ||
            !pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN) && pm.hasSystemFeature("android.hardware.type.television")
        return tv
    }

    /** What the user types on a PC once if the TV hides the switch for notification access. */
    fun adbCommand(context: Context): String =
        "adb shell cmd notification allow_listener ${context.packageName}/${MediaListenerService::class.java.name}"

    /**
     * Opens the screen where Vinyla may be allowed to see the playing song. Many TVs don't have the usual
     * screen, so it tries the direct page for Vinyla, then the general list, then Vinyla's app info.
     * Returns false if none of them exists (then only the way via a PC is left).
     */
    fun openNotificationAccess(context: Context): Boolean {
        val tries = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
                    Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                    ComponentName(context, MediaListenerService::class.java).flattenToString(),
                ))
            }
            add(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        for (i in tries) {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (i.resolveActivity(context.packageManager) == null) continue
            try { context.startActivity(i); return true } catch (_: ActivityNotFoundException) {} catch (_: SecurityException) {}
        }
        try {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {}
        return false
    }
}

/** A clear ring around whatever the remote is on - the TV has no finger, so you must see where you are. */
fun Modifier.focusRing(shape: Shape = RoundedCornerShape(50), color: Color = Color.White): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    this.onFocusChanged { focused = it.isFocused || it.hasFocus }
        // white ring with a dark edge inside: visible on light and on dark backgrounds
        .then(if (focused) Modifier.border(4.5.dp, Color.Black.copy(alpha = 0.55f), shape).border(3.dp, color, shape) else Modifier)
}

/**
 * Left / right on the remote, like the double tap on the iPad:
 * press once = song back / ahead, press twice quickly = 5 s back / ahead, every further press 5 s more.
 */
object RemoteSeek {
    private const val DOUBLE_MS = 350L
    private val main = android.os.Handler(android.os.Looper.getMainLooper())
    private var pendingSide = 0
    private var pendingAt = 0L
    private var chainSide = 0
    private var chainUntil = 0L
    private var count = 0
    private var base = 0L

    /** "+10 s" bubble for the record screen: which side, how many seconds; bumps on every jump. */
    val flash = kotlinx.coroutines.flow.MutableStateFlow<Triple<Int, Int, Long>?>(null)

    private val single = Runnable {
        val s = pendingSide
        pendingSide = 0
        if (s < 0) app.vynl.music.MediaHub.previous() else if (s > 0) app.vynl.music.MediaHub.next()
    }

    /** side: -1 = left, 1 = right */
    fun press(side: Int) {
        val now = android.os.SystemClock.uptimeMillis()
        val st = app.vynl.music.MediaHub.state.value
        if (!st.canSeek || st.track == null) { // this app can't jump inside a song: arrows just change the song
            if (side < 0) app.vynl.music.MediaHub.previous() else app.vynl.music.MediaHub.next()
            return
        }
        if (side == chainSide && now < chainUntil) { count++; seek(side, now); return }
        if (side == pendingSide && now - pendingAt < DOUBLE_MS) {
            main.removeCallbacks(single); pendingSide = 0
            count = 1; base = st.currentPosition(); chainSide = side
            seek(side, now); return
        }
        // first press: wait a moment whether a second one follows
        main.removeCallbacks(single)
        if (pendingSide != 0 && pendingSide != side) single.run()
        chainSide = 0
        pendingSide = side; pendingAt = now
        main.postDelayed(single, DOUBLE_MS)
    }

    private fun seek(side: Int, now: Long) {
        val dur = app.vynl.music.MediaHub.state.value.track?.durationMs ?: 0L
        val target = (base + side * 5000L * count).let { t -> if (dur > 0) t.coerceIn(0L, dur - 500) else t.coerceAtLeast(0L) }
        app.vynl.music.MediaHub.seekTo(target)
        chainUntil = now + 900
        flash.value = Triple(side, count * 5, now)
    }
}

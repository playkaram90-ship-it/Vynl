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

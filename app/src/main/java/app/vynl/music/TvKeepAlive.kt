package app.vynl.music

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import app.vynl.R
import app.vynl.ui.Tv
import app.vynl.ui.TvOverlay

/**
 * TV only: keeps Vinyla awake in the background while you are in YouTube.
 *
 * Vinyla has to notice "a song started in YouTube" to lie on top of it - but TVs have little memory and quietly end
 * apps in the background. As a foreground service Vinyla stays alive (on a TV this shows no notification bar).
 */
class TvKeepAlive : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Vinyla wartet auf YouTube", NotificationManager.IMPORTANCE_MIN))
        }
        val n = (if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL) else @Suppress("DEPRECATION") Notification.Builder(this))
            .setSmallIcon(R.drawable.ic_vinyl)
            .setContentTitle("Vinyla")
            .setContentText("Legt sich über YouTube, sobald ein Lied spielt")
            .setOngoing(true)
            .build()
        try {
            if (Build.VERSION.SDK_INT >= 34) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            else startForeground(ID, n)
        } catch (e: Exception) {
            TvOverlay.note("Hintergrund-Wache ging nicht: ${e.javaClass.simpleName}")
            stopSelf()
        }
        return START_STICKY
    }

    companion object {
        private const val CHANNEL = "tv_keepalive"
        private const val ID = 4711

        /** Start the watch (TV only, when it makes sense: linked with YouTube or the phone may connect). */
        fun start(context: Context) {
            if (!Tv.isTv(context) || Build.FINGERPRINT.contains("robolectric")) return
            try {
                val i = Intent(context, TvKeepAlive::class.java)
                if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(i) else context.startService(i)
            } catch (e: Exception) {
                // not allowed right now (app in the background) - it starts the next time Vinyla is opened
                TvOverlay.note("Hintergrund-Wache startet beim nächsten Öffnen")
            }
        }
    }
}

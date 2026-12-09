package app.vynl.music

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.vynl.R
import app.vynl.data.Prefs
import app.vynl.ui.MainActivity
import app.vynl.widget.WidgetUpdater

/**
 * A quiet Vinyla entry in the notification shade while music plays: song, the lyric line that is sung
 * right now, and a tap opens the record.
 */
object NowPlayingNote {
    private const val CHANNEL = "vynl_now"
    private const val ID = 4711
    private var lastKey: Any? = null

    fun allowed(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun update(ctx: Context, force: Boolean = false) {
        runCatching { post(ctx, force) }
    }

    private fun post(ctx: Context, force: Boolean) {
        val st = MediaHub.state.value
        val t = st.track
        val nm = NotificationManagerCompat.from(ctx)
        if (!Prefs.settings.value.nowPlayingNotif || t == null || !allowed(ctx)) {
            if (lastKey != null) { nm.cancel(ID); lastKey = null }
            return
        }
        val (_, line, next) = WidgetUpdater.lyricLines(st)
        val key = listOf(t.key, st.isPlaying, line, t.art)
        if (!force && key == lastKey) return
        lastKey = key
        if (Build.VERSION.SDK_INT >= 26) {
            val mgr = ctx.getSystemService(NotificationManager::class.java)
            if (mgr.getNotificationChannel(CHANNEL) == null) {
                mgr.createNotificationChannel(
                    NotificationChannel(CHANNEL, "Läuft gerade", NotificationManager.IMPORTANCE_LOW).apply {
                        description = "Song und Lyrics-Zeile, tippen öffnet den Plattenspieler"
                        setShowBadge(false)
                    },
                )
            }
        }
        val open = PendingIntent.getActivity(
            ctx, 8,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(MainActivity.EXTRA_SHOWCASE, true),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val text = line ?: t.artist
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_vinyl)
            .setContentTitle(t.title.ifBlank { "Vinyla" })
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(if (line != null && next.isNotEmpty()) "$line\n$next" else text))
            .setSubText(if (line != null) t.artist else null)
            .setLargeIcon(t.art)
            .setContentIntent(open)
            .setOngoing(st.isPlaying)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        @Suppress("MissingPermission")
        nm.notify(ID, n)
    }
}

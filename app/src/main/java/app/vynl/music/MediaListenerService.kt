package app.vynl.music

import android.content.ComponentName
import android.service.notification.NotificationListenerService

/** Grants Vinyla access to the media sessions of all player apps (Spotify, YouTube Music, ...). */
class MediaListenerService : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        MediaHub.refresh()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        requestRebind(ComponentName(this, MediaListenerService::class.java))
    }
}

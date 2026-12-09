package app.vynl.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import app.vynl.music.MediaHub

abstract class BaseVinylWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        WidgetUpdater.requestUpdate(context)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, newOptions: Bundle) {
        WidgetUpdater.requestUpdate(context)
    }

    override fun onEnabled(context: Context) {
        MediaHub.refresh()
        WidgetUpdater.requestUpdate(context)
    }
}

class VinylWidgetSmall : BaseVinylWidget()
class VinylWidgetMedium : BaseVinylWidget()
class VinylWidgetLarge : BaseVinylWidget()
class VinylWidgetScene : BaseVinylWidget()
class VinylWidgetLyrics : BaseVinylWidget()
class VinylWidgetCover : BaseVinylWidget()

class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_PLAY_PAUSE -> MediaHub.playPause()
            ACTION_NEXT -> MediaHub.next()
            ACTION_PREV -> MediaHub.previous()
        }
    }

    companion object {
        const val ACTION_PLAY_PAUSE = "app.vynl.action.PLAY_PAUSE"
        const val ACTION_NEXT = "app.vynl.action.NEXT"
        const val ACTION_PREV = "app.vynl.action.PREV"
    }
}

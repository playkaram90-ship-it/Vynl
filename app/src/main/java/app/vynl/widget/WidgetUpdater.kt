package app.vynl.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.RemoteViews
import app.vynl.R
import app.vynl.data.DesignStore
import app.vynl.music.MediaHub
import app.vynl.music.PlayerState
import app.vynl.render.ColorUtil
import app.vynl.render.VinylRenderer
import app.vynl.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object WidgetUpdater {
    private const val DISC_SIZE = 440
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))
    private var pending: Job? = null

    private var discKey: Any? = null
    private var disc: Bitmap? = null
    private var sheen: Bitmap? = null
    private var sheenFor = -1f
    private var bgKey: Any? = null
    private var bgColor: Int = 0xFF1A1A1E.toInt()

    private enum class Kind(val cls: Class<*>, val layout: Int) {
        SMALL(VinylWidgetSmall::class.java, R.layout.widget_small),
        MEDIUM(VinylWidgetMedium::class.java, R.layout.widget_medium),
        LARGE(VinylWidgetLarge::class.java, R.layout.widget_large),
        SCENE(VinylWidgetScene::class.java, R.layout.widget_scene),
    }

    fun requestUpdate(context: Context) {
        if (pending?.isActive == true) return
        val app = context.applicationContext
        pending = scope.launch {
            delay(120)
            runCatching { updateAll(app) }
        }
    }

    private fun updateAll(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx) ?: return
        val ids = Kind.entries.associateWith { mgr.getAppWidgetIds(ComponentName(ctx, it.cls)) }
        if (ids.values.all { it.isEmpty() }) return

        val st = MediaHub.state.value
        val design = DesignStore.current()
        val art = st.track?.art
        val key = Triple(design, art, st.track?.title)
        if (key != discKey || disc == null) {
            disc = VinylRenderer.renderDisc(DISC_SIZE, design, art, st.track?.title, st.track?.artist)
            discKey = key
        }
        if (sheen == null || sheenFor != app.vynl.data.Prefs.settings.value.sheen) {
            sheenFor = app.vynl.data.Prefs.settings.value.sheen
            sheen = VinylRenderer.renderSheen(DISC_SIZE, sheenFor)
        }
        if (bgKey !== art) {
            bgKey = art
            bgColor = if (art != null) ColorUtil.darkTint(ColorUtil.dominant(art)) else 0xFF1A1A1E.toInt()
        }
        val frame = VinylRenderer.renderFrame(disc!!, sheen, MediaHub.widgetAngle)

        for ((kind, widgetIds) in ids) {
            if (widgetIds.isEmpty()) continue
            val rv = build(ctx, kind, frame, st)
            widgetIds.forEach { mgr.updateAppWidget(it, rv) }
        }
    }

    /** Builds the views of one widget size (0 = small, 1 = medium, 2 = large) without posting them. Used by tests. */
    fun buildPreview(ctx: Context, kindIndex: Int): RemoteViews {
        val st = MediaHub.state.value
        val disc = VinylRenderer.renderDisc(DISC_SIZE, DesignStore.current(), st.track?.art, st.track?.title, st.track?.artist)
        bgColor = st.track?.art?.let { ColorUtil.darkTint(ColorUtil.dominant(it)) } ?: 0xFF1A1A1E.toInt()
        return build(ctx, Kind.entries[kindIndex], VinylRenderer.renderFrame(disc, VinylRenderer.renderSheen(DISC_SIZE, app.vynl.data.Prefs.settings.value.sheen), 30f), st)
    }

    private fun build(ctx: Context, kind: Kind, frame: Bitmap, st: PlayerState): RemoteViews {
        val rv = RemoteViews(ctx.packageName, kind.layout)
        val openApp = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        if (kind == Kind.SCENE) {
            val bg = app.vynl.ui.backdropColor(app.vynl.data.Prefs.settings.value.bgMode, st.track?.art)
            val scene = VinylRenderer.renderScene(
                640, 330, disc ?: VinylRenderer.renderDisc(DISC_SIZE, DesignStore.current(), st.track?.art, st.track?.title, st.track?.artist),
                st.track?.art, MediaHub.widgetAngle, bg,
                arm = app.vynl.ui.armAngle(st.isPlaying, st.progress()), corner = 44f,
                armStyle = app.vynl.data.Prefs.settings.value.tonearmStyle, sheen = app.vynl.data.Prefs.settings.value.sheen,
            )
            rv.setImageViewBitmap(R.id.vinyl, scene)
            rv.setOnClickPendingIntent(R.id.vinyl, openApp)
            return rv
        }
        rv.setImageViewBitmap(R.id.vinyl, frame)
        rv.setInt(R.id.bg, "setColorFilter", bgColor)
        if (kind == Kind.SMALL) {
            rv.setOnClickPendingIntent(R.id.vinyl, if (st.hasPermission) action(ctx, WidgetActionReceiver.ACTION_PLAY_PAUSE, 1) else openApp)
            return rv
        }
        rv.setOnClickPendingIntent(R.id.vinyl, openApp)
        val t = st.track
        rv.setTextViewText(R.id.title, t?.title?.ifBlank { null } ?: ctx.getString(R.string.nothing_playing))
        rv.setTextViewText(
            R.id.artist,
            when {
                !st.hasPermission -> "Tippen, um Vynl einzurichten"
                t != null -> t.artist
                else -> "Starte Musik in einer beliebigen App"
            },
        )
        if (kind == Kind.MEDIUM) rv.setTextViewText(R.id.app, st.appLabel ?: "Vynl")
        rv.setImageViewResource(R.id.play, if (st.isPlaying) R.drawable.ic_pause else R.drawable.ic_play)
        rv.setOnClickPendingIntent(R.id.play, action(ctx, WidgetActionReceiver.ACTION_PLAY_PAUSE, 1))
        rv.setOnClickPendingIntent(R.id.next, action(ctx, WidgetActionReceiver.ACTION_NEXT, 2))
        rv.setOnClickPendingIntent(R.id.prev, action(ctx, WidgetActionReceiver.ACTION_PREV, 3))
        if (kind == Kind.LARGE) {
            rv.setProgressBar(R.id.progress, 1000, (st.progress() * 1000).toInt(), false)
        }
        return rv
    }

    private fun action(ctx: Context, action: String, code: Int): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, code, Intent(ctx, WidgetActionReceiver::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}

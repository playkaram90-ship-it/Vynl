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
import app.vynl.data.PhotoBg
import app.vynl.data.Prefs
import app.vynl.lyrics.LyricsRepo
import app.vynl.lyrics.LyricsState
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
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
        LYRICS(VinylWidgetLyrics::class.java, R.layout.widget_lyrics),
        COVER(VinylWidgetCover::class.java, R.layout.widget_cover),
    }

    /** True if a lyrics widget is on the home screen (then lyrics are loaded even with the app closed). */
    fun hasLyricsWidget(ctx: Context): Boolean = runCatching {
        AppWidgetManager.getInstance(ctx)?.getAppWidgetIds(ComponentName(ctx, VinylWidgetLyrics::class.java))?.isNotEmpty() == true
    }.getOrDefault(false)

    /** Index of the lyric line at the current position (-1 if none). */
    fun lyricIndex(st: PlayerState): Int {
        val ly = LyricsRepo.state.value as? LyricsState.Synced ?: return -1
        val pos = st.currentPosition()
        var idx = -1
        for (i in ly.lines.indices) if (ly.lines[i].timeMs <= pos) idx = i else break
        return idx
    }

    /** Previous / current / next line to show. The current one stays the last line heard while paused. */
    fun lyricLines(st: PlayerState): Triple<String, String?, String> {
        return when (val ly = LyricsRepo.state.value) {
            is LyricsState.Synced -> {
                val texts = ly.lines.map { it.text }
                val i = lyricIndex(st)
                if (i < 0) {
                    // before the singing starts: show what comes first
                    val sung = texts.filter { it.isNotBlank() }
                    Triple("", sung.getOrNull(0), sung.getOrNull(1).orEmpty())
                }
                else {
                    // blank lines are instrumental pauses: keep showing the last sung line
                    var cur = i; while (cur > 0 && texts[cur].isBlank()) cur--
                    val prev = (cur - 1 downTo 0).firstOrNull { texts[it].isNotBlank() }?.let { texts[it] }.orEmpty()
                    val next = (i + 1 until texts.size).firstOrNull { texts[it].isNotBlank() }?.let { texts[it] }.orEmpty()
                    Triple(prev, texts[cur].ifBlank { null }, next)
                }
            }
            is LyricsState.Plain -> Triple("", ly.lines.firstOrNull { it.isNotBlank() }, ly.lines.drop(1).firstOrNull { it.isNotBlank() }.orEmpty())
            else -> Triple("", null, "")
        }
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
            if (kind == Kind.LYRICS || kind == Kind.COVER) {
                // these draw an image in the widget's own shape, so each one is built for its size
                widgetIds.forEach { id ->
                    val (w, h) = sizeOf(mgr, id)
                    mgr.updateAppWidget(id, build(ctx, kind, frame, st, w, h))
                }
            } else {
                val rv = build(ctx, kind, frame, st)
                widgetIds.forEach { mgr.updateAppWidget(it, rv) }
            }
        }
    }

    /** Widget size in dp (portrait). */
    private fun sizeOf(mgr: AppWidgetManager, id: Int): Pair<Int, Int> {
        val o = runCatching { mgr.getAppWidgetOptions(id) }.getOrNull()
        val w = o?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)?.takeIf { it > 0 } ?: 300
        val h = o?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)?.takeIf { it > 0 } ?: 180
        return w to h
    }

    private var lyBgKey: Any? = null
    private var lyBg: Bitmap? = null

    /** Background of the lyrics widget: own photo or a softly blurred cover, darkened so the text reads well. */
    private fun lyricsBackground(wDp: Int, hDp: Int, art: Bitmap?): Bitmap {
        val f = (720f / maxOf(wDp, hDp)).coerceAtMost(2f)
        val w = (wDp * f).toInt().coerceAtLeast(64); val h = (hDp * f).toInt().coerceAtLeast(64)
        val set = Prefs.settings.value
        val usePhoto = PhotoBg.has() && (set.lyricsWidgetBg == 2 || (set.lyricsWidgetBg == 0 && set.bgMode == app.vynl.data.BgMode.PHOTO))
        val key = listOf(w, h, art, usePhoto, set.lyricsWidgetBg, if (usePhoto) PhotoBg.current else -1, set.bgMode, PhotoBg.zoom(), PhotoBg.offX(), PhotoBg.offY())
        lyBg?.let { if (key == lyBgKey) return it }
        val src: Bitmap? = if (usePhoto) PhotoBg.render(w, h, 0.15f, 0f) else art?.let { a ->
            // shrink a lot, then grow back in small steps: a smooth, soft blur without blocks
            var b = Bitmap.createScaledBitmap(Bitmap.createScaledBitmap(a, 48, 48, true), 14, 14, true)
            val s = maxOf(w, h)
            while (b.width * 2 < s) b = Bitmap.createScaledBitmap(b, b.width * 2, b.height * 2, true)
            Bitmap.createScaledBitmap(b, s, s, true)
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val corner = 26f * f
        if (set.lyricsWidgetBg == 3) {
            // "Glas": see-through frosted pane - the home screen shines through, the cover only as a soft tint
            val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
            c.drawRoundRect(rect, corner, corner, p.apply { color = 0x4D1C1C22 })
            if (src != null) {
                val layer = c.saveLayer(rect, null)
                c.drawRoundRect(rect, corner, corner, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF000000.toInt() })
                p.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN); p.alpha = 70
                val sx = (src.width - w) / 2f; val sy = (src.height - h) / 2f
                c.drawBitmap(src, -sx, -sy, p)
                p.xfermode = null; p.alpha = 255
                c.restoreToCount(layer)
            }
            // light from above, like a glass pane, and a fine bright rim
            p.shader = LinearGradient(0f, 0f, 0f, h * 0.6f, intArrayOf(0x33FFFFFF, 0x00FFFFFF), null, Shader.TileMode.CLAMP)
            c.drawRoundRect(rect, corner, corner, p)
            p.shader = null
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f * f; p.color = 0x59FFFFFF
            c.drawRoundRect(RectF(p.strokeWidth / 2, p.strokeWidth / 2, w - p.strokeWidth / 2, h - p.strokeWidth / 2), corner, corner, p)
            p.style = Paint.Style.FILL
            lyBg = out; lyBgKey = key
            return out
        }
        c.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), corner, corner, p.apply {
            color = if (src == null) app.vynl.ui.backdropColor(set.bgMode, art).let { ColorUtil.darkTint(it, 0.22f) } else 0xFF000000.toInt()
        })
        if (src != null) {
            p.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            val sx = (src.width - w) / 2f; val sy = (src.height - h) / 2f
            c.drawBitmap(src, -sx, -sy, p)
            p.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
            p.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), intArrayOf(0x59000000, 0x40000000, 0xA6000000.toInt()), null, Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
            p.shader = null; p.xfermode = null
        }
        lyBg = out; lyBgKey = key
        return out
    }

    private fun roundedCover(art: Bitmap?, size: Int, radius: Float): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val r = RectF(0f, 0f, size.toFloat(), size.toFloat())
        if (art == null) {
            // no cover: show the record instead
            val d = disc ?: VinylRenderer.renderDisc(DISC_SIZE, DesignStore.current(), null, null, null)
            c.drawBitmap(d, null, r, p)
            return out
        }
        c.drawRoundRect(r, radius, radius, p.apply { color = 0xFF000000.toInt() })
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        c.drawBitmap(art, null, r, p)
        return out
    }

    /** Builds the views of one widget kind (0 small, 1 medium, 2 large, 3 scene, 4 lyrics, 5 cover) without posting them. Used by tests. */
    fun buildPreview(ctx: Context, kindIndex: Int, wDp: Int = 300, hDp: Int = 180): RemoteViews {
        val st = MediaHub.state.value
        val disc = VinylRenderer.renderDisc(DISC_SIZE, DesignStore.current(), st.track?.art, st.track?.title, st.track?.artist)
        bgColor = st.track?.art?.let { ColorUtil.darkTint(ColorUtil.dominant(it)) } ?: 0xFF1A1A1E.toInt()
        lyBg = null
        return build(ctx, Kind.entries[kindIndex], VinylRenderer.renderFrame(disc, VinylRenderer.renderSheen(DISC_SIZE, app.vynl.data.Prefs.settings.value.sheen), 30f), st, wDp, hDp)
    }

    private fun build(ctx: Context, kind: Kind, frame: Bitmap, st: PlayerState, wDp: Int = 300, hDp: Int = 180): RemoteViews {
        val rv = RemoteViews(ctx.packageName, kind.layout)
        val openApp = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        if (kind == Kind.COVER) {
            rv.setImageViewBitmap(R.id.vinyl, roundedCover(st.track?.art, 480, 36f))
            rv.setOnClickPendingIntent(R.id.vinyl, openApp)
            return rv
        }
        if (kind == Kind.LYRICS) {
            val t = st.track
            rv.setImageViewBitmap(R.id.bg, lyricsBackground(wDp, hDp, t?.art))
            val (prev, line, next) = lyricLines(st)
            val small = hDp < 140
            rv.setTextViewText(R.id.prev, prev)
            rv.setViewVisibility(R.id.prev, if (prev.isNotEmpty() && !small) android.view.View.VISIBLE else android.view.View.GONE)
            rv.setTextViewText(R.id.next, next)
            rv.setViewVisibility(R.id.next, if (next.isNotEmpty() && hDp >= 110) android.view.View.VISIBLE else android.view.View.GONE)
            rv.setTextViewText(
                R.id.line,
                line ?: when {
                    !st.hasPermission -> "Tippen, um Vinyla einzurichten"
                    t == null -> ctx.getString(R.string.nothing_playing)
                    LyricsRepo.state.value is LyricsState.Loading -> "Lyrics werden geladen …"
                    LyricsRepo.state.value is LyricsState.Instrumental -> "Instrumental"
                    else -> t.title
                },
            )
            rv.setTextViewTextSize(R.id.line, android.util.TypedValue.COMPLEX_UNIT_SP, if (small) 17f else if (hDp > 260) 26f else 21f)
            rv.setTextViewText(R.id.title, t?.title.orEmpty())
            rv.setTextViewText(R.id.artist, t?.artist.orEmpty())
            rv.setViewVisibility(R.id.info, if (t != null && hDp >= 100) android.view.View.VISIBLE else android.view.View.GONE)
            rv.setImageViewBitmap(R.id.cover, roundedCover(t?.art, 120, 16f))
            rv.setImageViewResource(R.id.play, if (st.isPlaying) R.drawable.ic_pause else R.drawable.ic_play)
            rv.setOnClickPendingIntent(R.id.play, action(ctx, WidgetActionReceiver.ACTION_PLAY_PAUSE, 1))
            rv.setOnClickPendingIntent(R.id.root, openApp)
            return rv
        }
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
                !st.hasPermission -> "Tippen, um Vinyla einzurichten"
                t != null -> t.artist
                else -> "Starte Musik in einer beliebigen App"
            },
        )
        if (kind == Kind.MEDIUM) rv.setTextViewText(R.id.app, st.appLabel ?: "Vinyla")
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

package app.vynl.music

import app.vynl.data.TvLink
import android.content.ComponentName
import android.content.Context
import app.vynl.data.Award
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationManagerCompat
import app.vynl.data.CoverCache
import app.vynl.data.Prefs
import app.vynl.data.StatsStore
import app.vynl.widget.WidgetUpdater
import app.vynl.widget.VynlTile
import app.vynl.lyrics.LyricsRepo
import app.vynl.ui.Tv
import app.vynl.ui.TvOverlay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class Track(
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val art: Bitmap?,
) {
    val key get() = "${artist.lowercase()}|${title.lowercase()}"
}

data class PlayerState(
    val track: Track? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0,
    val updateTime: Long = 0,
    val speed: Float = 1f,
    val packageName: String? = null,
    val appLabel: String? = null,
    val hasPermission: Boolean = false,
    val canSeek: Boolean = false,
) {
    fun currentPosition(now: Long = SystemClock.elapsedRealtime()): Long {
        val p = if (isPlaying) positionMs + ((now - updateTime) * speed).toLong() else positionMs
        val d = track?.durationMs ?: 0
        return if (d > 0) p.coerceIn(0, d) else p.coerceAtLeast(0)
    }

    fun progress(): Float {
        val d = track?.durationMs ?: 0
        return if (d > 0) currentPosition().toFloat() / d else 0f
    }
}

object MediaHub {
    private lateinit var app: Context
    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controller: MediaController? = null
    private var listenerRegistered = false

    private var artKey: String? = null
    private var artCache: Bitmap? = null

    // statistics bookkeeping
    private var statKey: String? = null
    private var statPlayedMs = 0L
    private var statCounted = false

    /** Advances while music plays; used for widget animation frames. */
    var widgetAngle = 0f
        private set

    fun init(context: Context) {
        app = context.applicationContext
        // second source: the YouTube app on a TV, via its remote-control link
        YtLounge.onChange = { main.post { publish() } }
        if (android.os.Build.FINGERPRINT != "robolectric") YtLounge.init(app)
        refresh()
        if (android.os.Build.FINGERPRINT == "robolectric") return // no background ticker in tests
        scope.launch {
            // freshly loaded lyrics: show them on the widget / in the notification right away
            LyricsRepo.state.collect {
                lyricIdx = -2
                WidgetUpdater.requestUpdate(app)
                NowPlayingNote.update(app)
            }
        }
        scope.launch {
            var n = 0
            while (isActive) {
                delay(1000)
                n++
                tick(n)
            }
        }
    }

    /** Only for screenshot tests. */
    fun setStateForTest(s: PlayerState) { _state.value = s }

    fun hasNotificationAccess(context: Context = app): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list ->
        onSessions(list ?: emptyList())
    }

    /** (Re)connects to the system media sessions. Safe to call often. */
    fun refresh() {
        if (!::app.isInitialized) return
        if (!hasNotificationAccess()) {
            if (_state.value.hasPermission || controller != null) {
                setController(null)
            }
            if (YtLounge.track() != null || TvLink.followedState() != null) { publish(); return }
            _state.value = PlayerState(hasPermission = false)
            return
        }
        val msm = app.getSystemService(MediaSessionManager::class.java) ?: return
        val comp = ComponentName(app, MediaListenerService::class.java)
        try {
            if (!listenerRegistered) {
                msm.addOnActiveSessionsChangedListener(sessionsListener, comp, main)
                listenerRegistered = true
            }
            onSessions(msm.getActiveSessions(comp))
        } catch (e: SecurityException) {
            listenerRegistered = false
            _state.value = PlayerState(hasPermission = false)
        }
    }

    /** One line per music app the system shows to Vinyla right now - for the "Erkannte Musik-Apps" check on the TV. */
    fun sessionsReport(): List<String> {
        if (!::app.isInitialized || !hasNotificationAccess()) return listOf("Kein Benachrichtigungszugriff – Vinyla sieht keine Musik-Apps.")
        val msm = app.getSystemService(MediaSessionManager::class.java) ?: return emptyList()
        val list = try { msm.getActiveSessions(ComponentName(app, MediaListenerService::class.java)) } catch (_: SecurityException) { return listOf("Zugriff verweigert") }
        if (list.isEmpty() && seen.isEmpty()) return listOf("Keine Musik-App meldet sich gerade.")
        val current = list.map { c ->
            val st = stateName(c)
            val title = c.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: c.metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: "–"
            val mark = if (c.sessionToken == controller?.sessionToken) "▶ " else "   "
            "$mark${appLabel(c.packageName)} (${c.packageName}): $st · $title"
        }
        val t = SystemClock.elapsedRealtime()
        val earlier = seen.entries.sortedByDescending { it.value.first }.map { (pkg, v) ->
            "${appLabel(pkg)} ($pkg): ${v.second} · ${v.third} – vor ${(t - v.first) / 1000} s"
        }
        return current + (if (earlier.isEmpty()) emptyList() else listOf("", "In der letzten Stunde gesehen:") + earlier)
    }

    private fun MediaController.isPlayingNow(): Boolean {
        val s = playbackState?.state
        return s == PlaybackState.STATE_PLAYING || s == PlaybackState.STATE_BUFFERING
    }

    private fun onSessions(list: List<MediaController>) {
        val best = list.firstOrNull { it.isPlayingNow() } ?: list.firstOrNull()
        val cur = controller
        val curAlive = cur != null && list.any { it.sessionToken == cur.sessionToken }
        if (curAlive && (cur!!.isPlayingNow() || best?.isPlayingNow() != true)) {
            publish()
            return
        }
        setController(best)
    }

    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onSessionDestroyed() {
            setController(null)
            refresh()
        }
    }

    private fun setController(c: MediaController?) {
        controller?.unregisterCallback(callback)
        controller = c
        c?.registerCallback(callback, main)
        publish()
    }

    /** True while the song shown comes from the YouTube app on the TV (not from an Android media session). */
    @Volatile var fromYoutubeLink = false
        private set
    private var sessionPlayedAt = 0L
    private var linkPlayedAt = 0L

    private fun youtubeState(): PlayerState? {
        val t = YtLounge.track() ?: return null
        return PlayerState(
            // behind Vinyla's own screen YouTube is frozen (silent) even if it still says "playing"
            track = t, isPlaying = YtLounge.isPlaying && !(TvOverlay.youtubeFrozen(app) && SystemClock.elapsedRealtime() - TvOverlay.appFrontSince > 2_500),
            positionMs = YtLounge.positionMs(), updateTime = YtLounge.updateTime(),
            packageName = TvOverlay.youtubePackage(app) ?: TvOverlay.YT_TV,
            appLabel = TvOverlay.appName(TvOverlay.youtubePackage(app) ?: TvOverlay.YT_TV),
            hasPermission = true, canSeek = true,
        )
    }

    /** True while the song shown comes from another Vinyla in the Wi-Fi ("Musik überall"). */
    @Volatile var fromDevice = false
        private set

    /** The followed device sent news (main thread). */
    fun remoteChanged() { if (::app.isInitialized) publish() }

    /** Commands go to the followed device - unless they came from another device themselves (no ping-pong). */
    private fun toDevice(c: String, by: Long = 0): Boolean {
        if (!fromDevice || TvLink.inbound) return false
        TvLink.command(c, by); return true
    }

    private fun publish() {
        TvLink.followedState()?.let { rs ->
            fromDevice = true; fromYoutubeLink = false
            if (rs.isPlaying) lastPlayingAt = SystemClock.elapsedRealtime()
            _state.value = rs
            onChanged()
            return
        }
        fromDevice = false
        val now = SystemClock.elapsedRealtime()
        if (controller?.isPlayingNow() == true) sessionPlayedAt = now
        val yt = youtubeState()
        if (yt != null && yt.isPlaying) linkPlayedAt = now
        if (yt != null && (yt.isPlaying || (controller?.isPlayingNow() != true && linkPlayedAt >= sessionPlayedAt))) {
            if (yt.isPlaying || (_state.value.isPlaying && fromYoutubeLink)) { lastPlayingAt = now; lastPlayingPackage = yt.packageName }
            fromYoutubeLink = true
            _state.value = yt
            onChanged()
            TvOverlay.onYoutubeChanged(app)
            return
        }
        fromYoutubeLink = false
        val c = controller
        if (c == null) {
            _state.value = PlayerState(hasPermission = hasNotificationAccess())
            onChanged()
            return
        }
        val ps = c.playbackState
        val track = c.metadata?.let { buildTrack(it) }
        // playing now, or was playing until this very moment (just paused): remember the time
        if (c.isPlayingNow() || (_state.value.isPlaying && _state.value.packageName == c.packageName)) {
            lastPlayingAt = SystemClock.elapsedRealtime(); lastPlayingPackage = c.packageName
        }
        _state.value = PlayerState(
            track = track,
            isPlaying = c.isPlayingNow(),
            positionMs = ps?.position ?: 0,
            updateTime = ps?.lastPositionUpdateTime?.takeIf { it > 0 } ?: SystemClock.elapsedRealtime(),
            speed = ps?.playbackSpeed?.takeIf { it > 0f } ?: 1f,
            packageName = c.packageName,
            appLabel = appLabel(c.packageName),
            hasPermission = true,
            canSeek = (ps?.actions ?: 0L) and PlaybackState.ACTION_SEEK_TO != 0L,
        )
        onChanged()
        if (c.isPlayingNow()) TvOverlay.onSessionPlaying(app, c.packageName, track?.title)
    }

    /** When music was last seen playing, and in which app (the TV uses it to notice "it stopped because Vinyla came to the front"). */
    @Volatile var lastPlayingAt = 0L
        private set
    @Volatile var lastPlayingPackage: String? = null
        private set

    private var lyricIdx = -2
    private var lastPlaying: Boolean? = null

    private fun onChanged() {
        val st = _state.value
        val key = st.track?.key
        if (key != statKey) {
            statKey = key
            statPlayedMs = 0
            statCounted = false
            // the lyrics widget and the notification show the sung line even when the app is closed
            val t = st.track
            if (t != null && (WidgetUpdater.hasLyricsWidget(app) || Prefs.settings.value.nowPlayingNotif)) {
                runCatching { LyricsRepo.request(t.title, t.artist, t.album, t.durationMs) }
            }
        }
        WidgetUpdater.requestUpdate(app)
        NowPlayingNote.update(app)
        if (lastPlaying != st.isPlaying || key != tileKey) {
            lastPlaying = st.isPlaying; tileKey = key
            VynlTile.poke(app)
        }
    }
    private var tileKey: String? = null

    /** Refreshes lyric widgets and the notification when the sung line changes. */
    private fun followLyrics() {
        val i = WidgetUpdater.lyricIndex(_state.value)
        if (i != lyricIdx) {
            lyricIdx = i
            if (WidgetUpdater.hasLyricsWidget(app)) WidgetUpdater.requestUpdate(app)
            NowPlayingNote.update(app)
        }
    }

    private fun buildTrack(md: MediaMetadata): Track? {
        val title = md.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: ""
        val artist = md.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE) ?: ""
        val album = md.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: ""
        if (title.isBlank() && artist.isBlank()) return null
        val duration = md.getLong(MediaMetadata.METADATA_KEY_DURATION)

        val rawArt = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val uri = md.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
            ?: md.getString(MediaMetadata.METADATA_KEY_ART_URI)
            ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI)
        val key = "$title|$artist|$album|${rawArt?.generationId}|${rawArt?.width}|$uri"
        if (key != artKey) {
            artKey = key
            artCache = (rawArt ?: uri?.let { loadUri(it) })?.let { scale(it) }
            CoverCache.save(title, artist, artCache)
        }
        return Track(title, artist, album, duration, artCache)
    }

    private fun loadUri(s: String): Bitmap? = runCatching {
        val uri = Uri.parse(s)
        if (uri.scheme !in setOf("content", "file", "android.resource")) return null
        app.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
    }.getOrNull()

    private fun scale(b: Bitmap): Bitmap? = runCatching {
        if (b.isRecycled) return null
        val max = 640
        val src = if (b.config == Bitmap.Config.HARDWARE) b.copy(Bitmap.Config.ARGB_8888, false) else b
        if (src.width <= max && src.height <= max) src.copy(Bitmap.Config.ARGB_8888, false)
        else {
            val f = max.toFloat() / maxOf(src.width, src.height)
            Bitmap.createScaledBitmap(src, (src.width * f).toInt().coerceAtLeast(1), (src.height * f).toInt().coerceAtLeast(1), true)
        }
    }.getOrNull()

    private fun appLabel(pkg: String): String = runCatching {
        val pm = app.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    private fun tick(n: Int) {
        val s = _state.value
        val t = s.track
        if (s.isPlaying && t != null) {
            StatsStore.addListening(t.title, t.artist, 1000)
            statPlayedMs += 1000
            val threshold = if (t.durationMs > 0) minOf(30_000L, t.durationMs / 2) else 30_000L
            if (!statCounted && statPlayedMs >= threshold) {
                statCounted = true
                val before = StatsStore.stats.value.songs[StatsStore.songKey(t.title, t.artist)]?.plays ?: 0
                StatsStore.countPlay(t.title, t.artist)
                // a new award for this song: tell it like a little ceremony
                Award.reached(before, before + 1)?.let { aw ->
                    val icon = when (aw) { Award.GOLD -> "🏆"; Award.PLATIN -> "💿"; else -> "💎" }
                    android.widget.Toast.makeText(app, "$icon „${t.title}“ ist jetzt eine ${aw.label}! (${before + 1}× gehört)", android.widget.Toast.LENGTH_LONG).show()
                }
            }
            if (Prefs.settings.value.animateWidgets && n % 2 == 0) {
                widgetAngle = (widgetAngle + 24f) % 360f
                WidgetUpdater.requestUpdate(app)
            } else if (n % 10 == 0) {
                WidgetUpdater.requestUpdate(app) // keep widget progress bars fresh
            }
        }
        followLyrics()
        SongQueue.onTick(app, _state.value)
        if (n % 5 == 0 && (!s.isPlaying || controller == null)) refresh()
        if (n % 3 == 0) remember()
    }

    /** Of these apps, the one whose music was seen last (null if none of them was seen in the last hour). */
    fun lastSeenOf(pkgs: Collection<String>): String? =
        seen.entries.filter { it.key in pkgs }.maxByOrNull { it.value.first }?.key

    /** Every music app seen in the last hour: package -> (last seen, state, title). Also while another app is in front. */
    private val seen = java.util.concurrent.ConcurrentHashMap<String, Triple<Long, String, String>>()

    private fun remember() {
        if (!::app.isInitialized || !hasNotificationAccess()) return
        val msm = app.getSystemService(MediaSessionManager::class.java) ?: return
        val list = try { msm.getActiveSessions(ComponentName(app, MediaListenerService::class.java)) } catch (_: Exception) { return }
        val now = SystemClock.elapsedRealtime()
        list.forEach { c ->
            val title = c.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "–"
            val old = seen[c.packageName]
            // keep "spielt" for a while: that's the interesting part
            if (c.isPlayingNow() || old == null || old.second != "spielt" || now - old.first > 60_000)
                seen[c.packageName] = Triple(now, stateName(c), title)
        }
        seen.entries.removeIf { now - it.value.first > 3_600_000 }
    }

    private fun stateName(c: MediaController) = when (c.playbackState?.state) {
        PlaybackState.STATE_PLAYING -> "spielt"
        PlaybackState.STATE_BUFFERING -> "lädt"
        PlaybackState.STATE_PAUSED -> "Pause"
        PlaybackState.STATE_STOPPED -> "gestoppt"
        null -> "kein Status"
        else -> "Status ${c.playbackState?.state}"
    }

    // ---- Controls ----
    fun playPause() {
        if (toDevice("playPause")) return
        if (fromYoutubeLink) { if (_state.value.isPlaying) YtLounge.pause() else play(); return }
        val c = controller ?: run { refresh(); controller } ?: return
        if (c.isPlayingNow()) c.transportControls.pause() else c.transportControls.play()
    }

    /** YouTube on a TV is frozen behind Vinyla: bring it back first, then send the command. */
    private fun yt(cmd: () -> Unit) {
        if (TvOverlay.youtubeFrozen(app)) TvOverlay.bringBackYoutube(app, cmd) else cmd()
    }

    fun play() { if (toDevice("play")) return; if (fromYoutubeLink) { yt { YtLounge.play() }; return }; (controller ?: run { refresh(); controller })?.transportControls?.play() }
    fun pause() { if (toDevice("pause")) return; if (fromYoutubeLink) { YtLounge.pause(); return }; controller?.transportControls?.pause() }

    fun next() { if (toDevice("next")) return; if (fromYoutubeLink) { yt { YtLounge.next() }; return }; (controller ?: run { refresh(); controller })?.transportControls?.skipToNext() }
    fun previous() { if (toDevice("previous")) return; if (fromYoutubeLink) { yt { YtLounge.previous() }; return }; (controller ?: run { refresh(); controller })?.transportControls?.skipToPrevious() }
    fun seekTo(ms: Long) {
        if (fromDevice && !TvLink.inbound) { TvLink.seekTo(ms); return }
        if (fromYoutubeLink) { yt { YtLounge.seekTo(ms) }; return }; controller?.transportControls?.seekTo(ms) }

    const val YT_MUSIC = "com.google.android.apps.youtube.music"
    const val SPOTIFY = "com.spotify.music"

    /**
     * Start a song by name in the music app. If the running app's session supports it, it starts quietly in
     * the background (Vinyla stays in front); otherwise the app is asked via Android's "play from search".
     * Returns a short German message for the user.
     */
    fun playFromSearch(context: Context, query: String, title: String? = null, artist: String? = null): String {
        val q = query.trim()
        if (q.isEmpty()) return ""
        val ctx = context.applicationContext
        val c = controller
        val pm = ctx.packageManager
        val target = listOfNotNull(c?.packageName, YT_MUSIC, SPOTIFY).firstOrNull { pkg ->
            runCatching { pm.getPackageInfo(pkg, 0); true }.getOrDefault(false)
        }
        val name = target?.let { appLabel(it) } ?: "deiner Musik-App"
        // Several ways, one after the other - each time checking whether the song really plays now.
        // Many apps accept a request and then silently do nothing, so "sent" is not "playing".
        val steps = buildList<() -> Boolean> {
            val actions = c?.playbackState?.actions ?: 0L
            if (c != null && actions and android.media.session.PlaybackState.ACTION_PLAY_FROM_SEARCH != 0L) add {
                runCatching { c.transportControls.playFromSearch(q, android.os.Bundle()); true }.getOrDefault(false)
            }
            add { startSearchIntent(ctx, q, title, artist, target, focusAudio = true) }
            add { startSearchIntent(ctx, q, title, artist, target, focusAudio = false) }
        }
        playJob?.cancel()
        playJob = scope.launch {
            for (step in steps) {
                if (!step()) continue
                if (waitFor(title ?: q)) return@launch
            }
            // last way: open the search in the app - one tap on the song there
            openSearch(ctx, q, target)
            android.widget.Toast.makeText(ctx, "In $name einmal auf den Song tippen ▸", android.widget.Toast.LENGTH_LONG).show()
        }
        return "Wird in $name gestartet ▸"
    }

    private var playJob: kotlinx.coroutines.Job? = null

    private fun norm(s: String) = s.lowercase().replace(Regex("\\(.*?\\)|\\[.*?]|feat\\..*|ft\\..*"), "").replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

    /** True when [wanted] is playing within a few seconds. */
    private suspend fun waitFor(wanted: String): Boolean {
        val w = norm(wanted)
        repeat(16) {
            kotlinx.coroutines.delay(300)
            if (it % 3 == 2) refresh()
            val s = _state.value
            val t = s.track
            if (t != null && s.isPlaying) {
                val now = norm(t.title)
                if (now.isNotEmpty() && w.isNotEmpty() && (now.contains(w) || w.contains(now))) return true
            }
        }
        return false
    }

    private fun startSearchIntent(ctx: Context, q: String, title: String?, artist: String?, target: String?, focusAudio: Boolean): Boolean {
        val i = Intent(android.provider.MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
            .putExtra(android.app.SearchManager.QUERY, q)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (focusAudio && title != null) {
            i.putExtra(android.provider.MediaStore.EXTRA_MEDIA_FOCUS, android.provider.MediaStore.Audio.Media.ENTRY_CONTENT_TYPE)
            i.putExtra(android.provider.MediaStore.EXTRA_MEDIA_TITLE, title)
            if (!artist.isNullOrBlank()) i.putExtra(android.provider.MediaStore.EXTRA_MEDIA_ARTIST, artist)
        } else {
            i.putExtra(android.provider.MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
        }
        if (target != null) i.setPackage(target)
        return runCatching { ctx.startActivity(i); true }.getOrDefault(false)
    }

    private fun openSearch(ctx: Context, q: String, target: String?) {
        val uri = when (target) {
            SPOTIFY -> android.net.Uri.parse("spotify:search:" + android.net.Uri.encode(q))
            else -> android.net.Uri.parse("https://music.youtube.com/search?q=" + android.net.Uri.encode(q))
        }
        val i = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (target == YT_MUSIC || target == SPOTIFY) i.setPackage(target)
        runCatching { ctx.startActivity(i) }.onFailure { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    }

    fun openPlayer(context: Context) {
        if (fromYoutubeLink && Tv.isTv(context)) { TvOverlay.bringBackYoutube(context); return }
        val c = controller
        runCatching {
            val pi = c?.sessionActivity
            if (pi != null) { pi.send(); return }
            val pkg = c?.packageName ?: return
            context.packageManager.getLaunchIntentForPackage(pkg)?.let {
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(it)
            }
        }
    }
}

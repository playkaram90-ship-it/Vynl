package app.vynl.ui

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import app.vynl.data.Prefs
import app.vynl.music.MediaHub
import app.vynl.music.YtLounge
import kotlinx.coroutines.launch

/**
 * "Über YouTube legen" for the TV.
 *
 * The YouTube app on a TV stops the music as soon as another app comes to the front. So instead Vinyla brings
 * the music app back to the front (it keeps playing there) and lays itself over it as a full-screen window.
 * You see the record, YouTube plays underneath.
 *
 * Remote while it lies on top: OK = play/pause, left/right = song back/ahead (twice quickly = 5 s), down/up = more/less lyrics,
 * Back = take Vinyla away (YouTube is visible again).
 */
object TvOverlay {
    private val main = Handler(Looper.getMainLooper())
    private var root: FrameLayout? = null
    private var owner: Owner? = null

    /** Apps that stop when they are not in front - only for these Vinyla jumps back and lays itself on top. */
    private val stopsInBackground = setOf(
        "com.google.android.youtube.tv",
        "com.google.android.youtube.tvmusic",
        "com.google.android.youtube.tvkids",
        "com.google.android.youtube.tvunplugged",
        "com.google.android.youtube",
        // not "com.google.android.apps.youtube.music": the phone app of YouTube Music plays on in the background (Premium)
    )

    val isShowing get() = root != null

    /** YouTube apps for the TV, the first one installed is opened by "YouTube mit Vinyla starten". */
    const val YT_MUSIC_TV = "com.google.android.youtube.tvmusic"
    const val YT_TV = "com.google.android.youtube.tv"
    private val youtubeApps = listOf(YT_MUSIC_TV, YT_TV, "com.google.android.youtube")

    fun youtubeInstalled(context: Context) = youtubeApps.any { launchFor(context, it) != null }

    /** The YouTube apps on this TV, for the choice in the settings. */
    fun installedYoutubeApps(context: Context) = youtubeApps.filter { launchFor(context, it) != null }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("tv_overlay", Context.MODE_PRIVATE)

    /**
     * The app the music really plays in - Vinyla brings exactly this one back to the front.
     * Chosen in the settings; without a choice YouTube Music if it is installed.
     */
    fun youtubePackage(context: Context): String? {
        val chosen = prefs(context).getString("ytApp", null)
        if (chosen != null && launchFor(context, chosen) != null) return chosen
        // the YouTube app whose music the TV last reported
        MediaHub.lastSeenOf(youtubeApps)?.takeIf { launchFor(context, it) != null }?.let { return it }
        return youtubeApps.firstOrNull { launchFor(context, it) != null }
    }

    fun chooseYoutubeApp(context: Context, pkg: String) { prefs(context).edit().putString("ytApp", pkg).apply() }

    fun appName(pkg: String) = when (pkg) { YT_MUSIC_TV -> "YouTube Music"; YT_TV -> "YouTube"; else -> "YouTube (Handy-Version)" }

    // ---- what Vinyla did last (shown in the settings, so a photo tells what went wrong) ----
    private val _log = kotlinx.coroutines.flow.MutableStateFlow<List<String>>(emptyList())
    val log: kotlinx.coroutines.flow.StateFlow<List<String>> = _log
    private var logPrefs: android.content.SharedPreferences? = null

    /** Kept on disk, so it survives the TV ending Vinyla in the background (that itself is worth seeing). */
    fun initLog(context: Context) {
        logPrefs = context.applicationContext.getSharedPreferences("tv_log", Context.MODE_PRIVATE)
        _log.value = logPrefs?.getString("log", null)?.split("\n")?.filter { it.isNotBlank() } ?: emptyList()
    }

    fun note(text: String) {
        val t = java.text.SimpleDateFormat("dd.MM. HH:mm:ss", java.util.Locale.ROOT).format(java.util.Date())
        _log.value = (listOf("$t  $text") + _log.value).take(14)
        logPrefs?.edit()?.putString("log", _log.value.joinToString("\n"))?.apply()
    }

    /** Vinyla's own screen is in front (then no window on top is needed - but YouTube is frozen behind it). */
    @Volatile var appInFront = false
        set(v) { if (v && !field) appFrontSince = SystemClock.elapsedRealtime(); field = v }
    @Volatile var appFrontSince = 0L
        private set

    /**
     * YouTube on a TV freezes (no sound, no reaction to commands) as soon as it is not in front.
     * True while Vinyla's own screen hides it - then a play / next / seek must first bring YouTube back.
     */
    fun youtubeFrozen(context: Context) = appInFront && Tv.isTv(context)

    /**
     * Bring YouTube back to the front so it plays again, and lie on top of it (if allowed).
     * YouTube lost its player when it was left (it starts anew), so it is opened straight on the song and second
     * where it stopped. [then] is the command to send once YouTube is awake (default: nothing more).
     */
    fun bringBackYoutube(context: Context, then: (() -> Unit)? = null): Boolean {
        val app = context.applicationContext
        val pkg = youtubePackage(app) ?: run { note("Keine YouTube-App gefunden (Android zeigt sie Vinyla nicht)"); return false }
        val overlay = Prefs.settings.value.tvOverlay && canShow(app)
        val id = YtLounge.videoId
        val posMs = YtLounge.positionAt(if (appInFront) appFrontSince else SystemClock.elapsedRealtime())
        val intent = (if (id != null) Intent(Intent.ACTION_VIEW, Uri.parse(YtLounge.watchUrl(id, posMs))).setPackage(pkg) else launchFor(app, pkg))
            ?: return false
        if (overlay) show(app)
        else android.widget.Toast.makeText(app,
            "Damit Vinyla über YouTube liegen kann: Einstellungen → Fernseher → „Über anderen Apps einblenden“ erlauben.",
            android.widget.Toast.LENGTH_LONG).show()
        try {
            app.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            // no song link possible: just open the app
            val l = launchFor(app, pkg)
            try { app.startActivity(l!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {
                note("${appName(pkg)} ließ sich nicht öffnen: ${e.javaClass.simpleName}"); hide(); return false
            }
        }
        note("${appName(pkg)} mit dem Lied bei ${posMs / 1000} s geöffnet" + (if (overlay) ", Vinyla darüber" else " (ohne Vinyla darüber – Erlaubnis fehlt)"))
        val since = SystemClock.elapsedRealtime()
        fun playsNow() = YtLounge.isPlaying && YtLounge.updateTime() > since
        if (then != null) main.postDelayed({ note("Befehl an YouTube"); then() }, 3_000)
        // still standing: press play over the link
        main.postDelayed({ if (!playsNow() && lastKeyAt < since) YtLounge.play() }, 6_000)
        main.postDelayed({
            if (playsNow()) note("YouTube spielt ✓")
            else if (isShowing && lastKeyAt < since) {
                note("${appName(pkg)} meldet kein Abspielen – Vinyla geht zur Seite")
                hide()
            }
        }, 14_000)
        return true
    }

    /** Songs Vinyla was sent away from with Back (by link id and by app+title - both ways of noticing must agree). */
    private val dismissed = java.util.Collections.synchronizedSet(LinkedHashSet<String>())
    private fun sessionKey(): String? = MediaHub.state.value.let { st -> st.packageName?.let { "$it|${st.track?.title ?: ""}" } }
    @Volatile private var pendingFor: String? = null

    /**
     * Called on every change from the YouTube link. The heart of the TV mode: YouTube may never be left (it stops),
     * so Vinyla comes to YouTube - as soon as a song has played for 2 s, Vinyla lies on top of it by itself.
     * Back takes it away for this song; with the next song it comes again. Switch: "Von selbst über YouTube legen".
     */
    fun onYoutubeChanged(context: Context) {
        val id = YtLounge.videoId ?: return
        if (YtLounge.isPlaying) autoShow(context, id, "YouTube-Verbindung") { YtLounge.isPlaying && YtLounge.videoId == id }
    }

    /**
     * Second way to notice it, without the link: the YouTube app itself reports a playing song to the system
     * (many TVs do this while YouTube is in front).
     */
    fun onSessionPlaying(context: Context, pkg: String, title: String?) {
        if (pkg !in stopsInBackground) return
        val key = "$pkg|${title ?: ""}"
        autoShow(context, key, appName(pkg)) { MediaHub.state.value.isPlaying && MediaHub.state.value.packageName == pkg }
    }

    private var lastSkipNote = ""

    private fun autoShow(context: Context, key: String, via: String, stillPlaying: () -> Boolean) {
        if (isShowing || key in dismissed || key == pendingFor) return
        val why = when {
            appInFront -> null // Vinyla itself is in front: nothing to do
            !Tv.isTv(context) -> null
            !Prefs.settings.value.tvOverlay -> "Schalter „Von selbst über YouTube legen“ ist aus"
            !canShow(context) -> "Erlaubnis „Über anderen Apps einblenden“ fehlt"
            else -> ""
        } ?: return
        if (why.isNotEmpty()) {
            if (lastSkipNote != key + why) { lastSkipNote = key + why; note("Lied erkannt ($via), aber: $why") }
            return
        }
        pendingFor = key
        note("Lied erkannt ($via) – Vinyla kommt in 2 s")
        main.postDelayed({
            pendingFor = null
            if (isShowing || appInFront || key in dismissed) return@postDelayed
            if (!stillPlaying()) { note("Lied spielt nicht mehr – Vinyla bleibt weg"); return@postDelayed }
            show(context)
            note(if (isShowing) "Vinyla liegt über YouTube ✓" else "Vinyla konnte sich nicht darüberlegen (Fenster abgelehnt)")
            if (!isShowing) return@postDelayed
            currentKey = key
            // some TVs pause YouTube when a window lies on top - then simply press play again over the link
            val since = SystemClock.elapsedRealtime()
            for (d in listOf(1_500L, 4_000L)) main.postDelayed({
                if (isShowing && !stillPlaying() && lastKeyAt < since) {
                    note("YouTube hielt unter Vinyla an – Play gesendet")
                    if (YtLounge.status.value.connected) YtLounge.play() else MediaHub.play()
                }
            }, d)
        }, 2_000)
    }

    @Volatile private var currentKey: String? = null

    private fun dismissCurrent() {
        if (dismissed.size > 30) dismissed.clear()
        listOfNotNull(currentKey, YtLounge.videoId, sessionKey()).forEach { dismissed.add(it) }
    }

    /** Settings → "Probe": lies on top of whatever is in front after 10 s - shows whether the TV allows it and whether YouTube keeps playing. */
    fun probe(context: Context) {
        val app = context.applicationContext
        note("Probe: in 10 s legt sich Vinyla über die App, die dann vorne ist")
        android.widget.Toast.makeText(app, "Jetzt schnell zu YouTube wechseln und ein Lied starten – in 10 Sekunden kommt Vinyla", android.widget.Toast.LENGTH_LONG).show()
        main.postDelayed({
            if (appInFront) { note("Probe: Vinyla war selbst vorne – nichts gemacht"); return@postDelayed }
            show(app)
            note(if (isShowing) "Probe: Vinyla liegt darüber ✓ – läuft der Ton weiter?" else "Probe: Fenster wurde vom Fernseher abgelehnt")
        }, 10_000)
    }

    /** From the phone: Vinyla on top of YouTube now (also after Back), or away again. */
    fun showFromRemote(context: Context, on: Boolean) {
        if (!on) { dismissCurrent(); hide(); return }
        dismissed.clear()
        if (!isShowing && !appInFront && canShow(context)) show(context)
    }

    private fun launchFor(context: Context, pkg: String) =
        context.packageManager.getLeanbackLaunchIntentForPackage(pkg) ?: context.packageManager.getLaunchIntentForPackage(pkg)

    private var armedUntil = 0L
    private var armJob: kotlinx.coroutines.Job? = null

    /**
     * "YouTube mit Vinyla starten": opens YouTube; as soon as a song plays there (within 15 minutes),
     * Vinyla lies on top by itself - YouTube never has to be left, so it never stops.
     */
    fun startYoutube(context: Context): Boolean {
        val app = context.applicationContext
        val launch = youtubePackage(app)?.let { launchFor(app, it) } ?: return false
        armedUntil = SystemClock.elapsedRealtime() + 15 * 60_000
        armJob?.cancel()
        val startedAt = SystemClock.elapsedRealtime()
        armJob = kotlinx.coroutines.MainScope().launch {
            // poll a little: the music session of YouTube is checked every second
            while (SystemClock.elapsedRealtime() < armedUntil) {
                MediaHub.refresh()
                val st = MediaHub.state.value
                val pkg = st.packageName
                if (st.isPlaying && pkg != null && pkg != app.packageName && MediaHub.lastPlayingAt > startedAt + 1_000 && canShow(app)) {
                    kotlinx.coroutines.delay(2_500) // let YouTube settle on the song first
                    if (MediaHub.state.value.isPlaying) { show(app); break }
                }
                kotlinx.coroutines.delay(1_000)
            }
            armedUntil = 0L
        }
        app.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return true
    }

    /** True while Vinyla waits for a YouTube song to start. */
    val waitingForYoutube get() = SystemClock.elapsedRealtime() < armedUntil

    /** Only for tests. */
    internal val viewForTest: android.view.View? get() = root

    fun canShow(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun permissionCommand(context: Context) = "adb shell appops set ${context.packageName} SYSTEM_ALERT_WINDOW allow"

    /** Opens the "Über anderen Apps einblenden" page for Vinyla. False if the TV has no such page. */
    fun openPermission(context: Context): Boolean {
        val i = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + context.packageName))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (i.resolveActivity(context.packageManager) == null) return false
        return try { context.startActivity(i); true } catch (_: Exception) { false }
    }

    /**
     * Called a moment after Vinyla came to the front on a TV. If the music app stopped just now because of that
     * (YouTube does), bring it back, let it play on and lie on top of it. Returns true if it did.
     */
    fun takeOverIfMusicStopped(context: Context, cameToFrontAt: Long): Boolean {
        if (!Tv.isTv(context) || isShowing || SystemClock.elapsedRealtime() < noTakeoverUntil) return false
        // YouTube over the link: it played until Vinyla came to the front (it may still say "playing" - it is frozen now)
        if (YtLounge.videoId != null && (MediaHub.fromYoutubeLink || YtLounge.wasPlayingSince(cameToFrontAt - 60_000))) {
            if (YtLounge.wasPlayingSince(cameToFrontAt - 15_000)) {
                android.widget.Toast.makeText(context.applicationContext,
                    "Tipp: Einfach in YouTube bleiben – Vinyla kommt von selbst darüber. Beim Verlassen hält YouTube an.",
                    android.widget.Toast.LENGTH_LONG).show()
                return bringBackYoutube(context)
            }
            note("Vinyla geöffnet – YouTube spielte vorher nicht (nichts zu tun)")
            return false
        }
        if (!Prefs.settings.value.tvOverlay || !canShow(context)) return false
        val st = MediaHub.state.value
        val pkg = MediaHub.lastPlayingPackage ?: return false
        if (st.isPlaying || pkg == context.packageName || st.packageName != pkg) return false
        // stopped at about the moment Vinyla came to the front (not paused by hand minutes ago)
        val stoppedAt = MediaHub.lastPlayingAt
        val known = pkg in stopsInBackground
        if (stoppedAt < cameToFrontAt - (if (known) 15_000 else 2_500) || stoppedAt > cameToFrontAt + 6_000) return false

        val app = context.applicationContext
        val launch = app.packageManager.getLeanbackLaunchIntentForPackage(pkg) ?: app.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        show(app)
        // the music app back to the front - Android brings back its open screen (the playing song)
        try {
            app.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED))
        } catch (_: Exception) { hide(); return false }
        // and play on, if it doesn't by itself
        main.postDelayed({ if (!MediaHub.state.value.isPlaying) MediaHub.play() }, 1_500)
        main.postDelayed({ if (!MediaHub.state.value.isPlaying) MediaHub.play() }, 4_000)
        return true
    }

    fun show(context: Context) {
        if (root != null) return
        val app = context.applicationContext
        val wm = app.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val o = Owner().also { owner = it }
        val compose = ComposeView(app).apply {
            setViewTreeLifecycleOwner(o)
            setViewTreeSavedStateRegistryOwner(o)
            setContent { VynlTheme { ShowcaseScreen(interactive = false) } }
        }
        val frame = object : FrameLayout(app) {
            private var longOk = false
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                val ok = event.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || event.keyCode == KeyEvent.KEYCODE_ENTER || event.keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
                if (ok) {
                    // OK short = pause/play, OK held = open Vinyla itself (settings, styles ...)
                    if (event.action == KeyEvent.ACTION_DOWN) {
                        if (event.repeatCount == 0) longOk = false
                        else if (!longOk) { longOk = true; openVinyla(context) }
                    } else if (event.action == KeyEvent.ACTION_UP && !longOk) onKey(event.keyCode)
                    return true
                }
                if (event.action != KeyEvent.ACTION_DOWN) return true
                return onKey(event.keyCode) || super.dispatchKeyEvent(event)
            }
        }
        frame.addView(compose)
        frame.isFocusable = true
        frame.isFocusableInTouchMode = true
        frame.keepScreenOn = true
        @Suppress("DEPRECATION")
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_FULLSCREEN or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.OPAQUE,
        ).apply { title = "Vinyla" }
        try { wm.addView(frame, params) } catch (e: Exception) { owner = null; note("Fenster abgelehnt: ${e.javaClass.simpleName}"); return }
        root = frame
        o.start()
        frame.requestFocus()
        MediaHub.refresh()
        watch()
    }

    fun hide() {
        val r = root ?: return
        root = null
        main.removeCallbacks(watcher)
        owner?.stop(); owner = null
        try { (r.context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(r) } catch (_: Exception) {}
    }

    @Volatile private var lastKeyAt = 0L
    @Volatile private var noTakeoverUntil = 0L

    /** OK held on top of YouTube: pause YouTube and open Vinyla's own screen (without jumping straight back to YouTube). */
    private fun openVinyla(context: Context) {
        noTakeoverUntil = SystemClock.elapsedRealtime() + 60_000
        if (MediaHub.state.value.isPlaying) MediaHub.pause()
        hide()
        context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
            context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
        }
    }

    private fun onKey(code: Int): Boolean {
        lastKeyAt = SystemClock.elapsedRealtime()
        val s = Prefs.settings.value
        when (code) {
            KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> { dismissCurrent(); hide() }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_HEADSETHOOK -> MediaHub.playPause()
            KeyEvent.KEYCODE_MEDIA_PLAY -> MediaHub.play()
            KeyEvent.KEYCODE_MEDIA_PAUSE -> MediaHub.pause()
            KeyEvent.KEYCODE_DPAD_LEFT -> RemoteSeek.press(-1)
            KeyEvent.KEYCODE_DPAD_RIGHT -> RemoteSeek.press(1)
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> MediaHub.previous()
            KeyEvent.KEYCODE_MEDIA_NEXT -> MediaHub.next()
            KeyEvent.KEYCODE_DPAD_DOWN ->
                if (!s.showLyrics) Prefs.update { it.copy(showLyrics = true, lyricsOnly = false) } else Prefs.update { it.copy(lyricsOnly = true) }
            KeyEvent.KEYCODE_DPAD_UP ->
                if (s.showLyrics && s.lyricsOnly) Prefs.update { it.copy(lyricsOnly = false) } else if (s.showLyrics) Prefs.update { it.copy(showLyrics = false) }
            else -> return false // volume and the rest: to the TV as usual
        }
        return true
    }

    // the music app is gone (closed) or nothing played for 10 minutes: take the window away again
    private val watcher = object : Runnable {
        override fun run() {
            if (root == null) return
            val st = MediaHub.state.value
            val idle = !st.isPlaying && SystemClock.elapsedRealtime() - MediaHub.lastPlayingAt > 10 * 60_000
            if (st.track == null && SystemClock.elapsedRealtime() - MediaHub.lastPlayingAt > 30_000 || idle) { hide(); return }
            main.postDelayed(this, 5_000)
        }
    }
    private fun watch() { main.removeCallbacks(watcher); main.postDelayed(watcher, 5_000) }

    private class Owner : LifecycleOwner, SavedStateRegistryOwner {
        private val registry = LifecycleRegistry(this)
        private val saved = SavedStateRegistryController.create(this)
        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry
        init { saved.performRestore(null); registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE) }
        fun start() { registry.handleLifecycleEvent(Lifecycle.Event.ON_START); registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME) }
        fun stop() { registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY) }
    }
}

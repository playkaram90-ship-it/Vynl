package app.vynl.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.widget.Toast
import app.vynl.music.MediaHub
import app.vynl.music.PlayerState
import app.vynl.music.Track
import app.vynl.ui.Tv
import app.vynl.ui.TvOverlay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID

/**
 * "Geräte verbinden": every Vinyla in the same Wi-Fi - phone, tablet, TV and the Windows PC - finds the others
 * and can control them. No Google account, no internet.
 *
 * Each device opens a small door in the home network and calls itself "Vinyla – <name>" (NSD `_vinyla._tcp`,
 * with its kind and a fixed id as extra info). Any device can then
 *  - send its style (record, colours, lyrics, clock, background ...) - once, or live on every change,
 *  - press pause / next / back / seek there,
 *  - see what plays there (title, artist, cover, position) - and even show that song as its own ("Musik überall").
 * One message = one short connection with one line of JSON, the answer is one line of JSON.
 * Older Vinyla versions (TV only server, phone only search) speak the same language and keep working.
 */
object TvLink {
    private const val TYPE = "_vinyla._tcp."
    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var app: Context
    private val prefs by lazy { app.getSharedPreferences("tv_link", Context.MODE_PRIVATE) }

    /** What kind of device another Vinyla is. */
    enum class Kind(val wire: String, val label: String) {
        PHONE("phone", "Handy"), TABLET("tablet", "Tablet"), TV("tv", "Fernseher"), PC("pc", "PC");
        companion object { fun of(s: String?) = entries.firstOrNull { it.wire == s } }
    }

    /** Another Vinyla in the Wi-Fi. [name] is its full service name ("Vinyla – Wohnzimmer"). */
    data class Screen(val name: String, val host: String, val port: Int, val kind: Kind = Kind.TV, val id: String? = null) {
        val label get() = name.removePrefix("Vinyla – ").removePrefix("Vinyla - ")
    }

    /** What we know about a device we talked to. */
    data class TvState(
        val playing: Boolean = false, val title: String? = null, val artist: String? = null, val app: String? = null,
        val positionMs: Long = 0, val durationMs: Long = 0, val at: Long = 0, val artKey: String? = null,
        val art: Bitmap? = null, val kind: Kind? = null, val name: String? = null,
    ) {
        fun position(now: Long = SystemClock.elapsedRealtime()): Long {
            val p = if (playing) positionMs + (now - at) else positionMs
            return if (durationMs > 0) p.coerceIn(0, durationMs) else p.coerceAtLeast(0)
        }
    }

    private val _screens = MutableStateFlow<List<Screen>>(emptyList())
    val screens: StateFlow<List<Screen>> = _screens.asStateFlow()

    private val _tvState = MutableStateFlow<TvState?>(null)
    /** The chosen device's last state (song, cover, position). */
    val tvState: StateFlow<TvState?> = _tvState.asStateFlow()

    private val _live = MutableStateFlow(false)
    /** Send every style change to the chosen device at once. */
    val live: StateFlow<Boolean> = _live.asStateFlow()

    private val _follow = MutableStateFlow(false)
    /** "Musik überall": this device shows (and controls) the chosen device's song as its own. */
    val follow: StateFlow<Boolean> = _follow.asStateFlow()

    /** Someone just connected to this device - shown as a short glow. */
    data class Greet(val name: String, val kind: Kind?, val at: Long)
    private val _greet = MutableStateFlow<Greet?>(null)
    val greet: StateFlow<Greet?> = _greet.asStateFlow()

    private val _chosen = MutableStateFlow<String?>(null)
    val chosenFlow: StateFlow<String?> = _chosen.asStateFlow()
    /** The device this one talks to (its service name; the address is looked up again each time). */
    val chosen get() = _chosen.value

    fun init(context: Context) {
        app = context.applicationContext
        _chosen.value = prefs.getString("tv", null)
        if (Build.FINGERPRINT.contains("robolectric")) return
        _live.value = prefs.getBoolean("live", false)
        _follow.value = prefs.getBoolean("follow", false)
        startServer()
        watchStyle()
        if (_follow.value) startFollow()
    }

    // ------------------------------------------------------------------ who am I

    /** A fixed id per install, so a device does not list itself. */
    val myId: String by lazy {
        prefs.getString("id", null) ?: UUID.randomUUID().toString().take(12).also { prefs.edit().putString("id", it).apply() }
    }

    fun myKind(context: Context = app): Kind = when {
        Tv.isTv(context) -> Kind.TV
        context.resources.configuration.smallestScreenWidthDp >= 600 -> Kind.TABLET
        else -> Kind.PHONE
    }

    fun myName(): String =
        runCatching { android.provider.Settings.Global.getString(app.contentResolver, "device_name") }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: Build.MODEL

    private fun myService() = "Vinyla – " + myName()

    // ------------------------------------------------------------------ the door every device opens

    private var server: ServerSocket? = null
    private var registered: NsdManager.RegistrationListener? = null

    private fun startServer() {
        if (server != null) return
        val s = runCatching { ServerSocket(0) }.getOrNull() ?: return
        server = s
        scope.launch {
            while (!s.isClosed) {
                val c = runCatching { s.accept() }.getOrNull() ?: break
                launch { runCatching { c.use { serve(it) } } }
            }
        }
        val info = NsdServiceInfo().apply {
            serviceName = myService(); serviceType = TYPE; port = s.localPort
            runCatching { setAttribute("kind", myKind().wire); setAttribute("id", myId); setAttribute("v", "2") }
        }
        val l = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(i: NsdServiceInfo) {}
            override fun onRegistrationFailed(i: NsdServiceInfo, e: Int) {}
            override fun onServiceUnregistered(i: NsdServiceInfo) {}
            override fun onUnregistrationFailed(i: NsdServiceInfo, e: Int) {}
        }
        registered = l
        runCatching { (app.getSystemService(Context.NSD_SERVICE) as NsdManager).registerService(info, NsdManager.PROTOCOL_DNS_SD, l) }
    }

    private fun serve(c: Socket) {
        c.soTimeout = 15_000
        val line = c.getInputStream().bufferedReader().readLine() ?: return
        val answer = handle(JSONObject(line))
        c.getOutputStream().write((answer.toString() + "\n").toByteArray())
        c.getOutputStream().flush()
    }

    /** True while a command from another device runs: it must not be passed on again ("Musik überall" both ways). */
    @Volatile var inbound = false
        private set

    private fun fromName(m: JSONObject) = m.optString("from").ifBlank { null }

    /** What this device does with a message (also used by the tests). */
    internal fun handle(m: JSONObject): JSONObject {
        when (m.optString("type")) {
            "look" -> {
                val look = Looks.decode(m.optString("code")) ?: return JSONObject().put("ok", false)
                // the record pictures come only when they changed - otherwise keep the ones this device already has
                val d = look.designOrNull()
                val have = d?.let { x -> DesignStore.designs.value.firstOrNull { it.id == x.id } }
                val fixed = if (!m.optBoolean("pics") && d != null && have != null)
                    look.copy(design = d.copy(image = have.image, drawing = have.drawing).toJson()) else look
                // the sender's own background photo: the picture only when it is new (or this device lost it)
                val photoKey = m.optString("photoKey").ifBlank { null }
                val photoB64 = m.optString("photo").ifBlank { null }
                if (photoKey != null && (photoB64 != null || PhotoBg.phoneKey() == photoKey)) main.post {
                    PhotoBg.fromPhone(photoB64?.let { android.util.Base64.decode(it, android.util.Base64.NO_WRAP) }, photoKey,
                        m.optDouble("pz", 1.0).toFloat(), m.optDouble("px", 0.0).toFloat(), m.optDouble("py", 0.0).toFloat())
                }
                main.post {
                    Looks.apply(app, fixed)
                    if (m.optBoolean("toast")) Toast.makeText(app, "Stil " + (fromName(m)?.let { "von $it" } ?: "vom Handy") + " übernommen", Toast.LENGTH_SHORT).show()
                }
            }
            "cmd" -> main.post {
                inbound = true
                try {
                    when (m.optString("c")) {
                        "playPause" -> MediaHub.playPause()
                        "play" -> MediaHub.play()
                        "pause" -> MediaHub.pause()
                        "next" -> MediaHub.next()
                        "previous" -> MediaHub.previous()
                        "seek" -> {
                            val st = MediaHub.state.value
                            MediaHub.seekTo((st.currentPosition(SystemClock.elapsedRealtime()) + m.optLong("by")).coerceAtLeast(0))
                        }
                        "seekTo" -> MediaHub.seekTo(m.optLong("ms").coerceAtLeast(0))
                        "lyrics" -> Prefs.update { it.copy(showLyrics = !it.showLyrics, lyricsOnly = false) }
                        "show" -> TvOverlay.showFromRemote(app, true)
                        "hide" -> TvOverlay.showFromRemote(app, false)
                    }
                } finally { inbound = false }
            }
            "hello" -> if (m.optBoolean("glow")) fromName(m)?.let { n ->
                _greet.value = Greet(n, Kind.of(m.optString("kind")), SystemClock.elapsedRealtime())
            }
        }
        return stateAnswer(m)
    }

    /** The answer to every message: what plays here. The cover only when asked and the asker does not have it yet. */
    internal fun stateAnswer(m: JSONObject = JSONObject()): JSONObject {
        val st = MediaHub.state.value
        val t = st.track
        val key = t?.key
        val a = JSONObject().put("ok", true).put("photoKey", PhotoBg.phoneKey()).put("playing", st.isPlaying)
            .put("title", t?.title).put("artist", t?.artist).put("app", st.appLabel)
            .put("pos", st.currentPosition(SystemClock.elapsedRealtime())).put("dur", t?.durationMs ?: 0)
            .put("artKey", key).put("kind", myKind().wire).put("name", myName()).put("id", myId)
        if (m.optBoolean("art") && key != null && key != m.optString("artKey")) t.art?.let { bmp ->
            runCatching { a.put("art", android.util.Base64.encodeToString(smallJpeg(bmp), android.util.Base64.NO_WRAP)) }
        }
        return a
    }

    private fun smallJpeg(b: Bitmap): ByteArray {
        val f = 320f / maxOf(b.width, b.height)
        val s = if (f < 1f) Bitmap.createScaledBitmap(b, (b.width * f).toInt().coerceAtLeast(1), (b.height * f).toInt().coerceAtLeast(1), true) else b
        return java.io.ByteArrayOutputStream().also { s.compress(Bitmap.CompressFormat.JPEG, 82, it) }.toByteArray()
    }

    // ------------------------------------------------------------------ finding the others

    private var discovery: NsdManager.DiscoveryListener? = null
    private var searchers = 0

    /** Look for other Vinyla while a screen that shows them is open (or "Musik überall" is on). */
    fun startSearch() {
        if (!::app.isInitialized) return
        searchers++
        if (discovery != null || Build.FINGERPRINT.contains("robolectric")) return
        val nsd = app.getSystemService(Context.NSD_SERVICE) as NsdManager
        val l = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(t: String) {}
            override fun onDiscoveryStopped(t: String) {}
            override fun onStartDiscoveryFailed(t: String, e: Int) { discovery = null }
            override fun onStopDiscoveryFailed(t: String, e: Int) {}
            override fun onServiceFound(i: NsdServiceInfo) { if (i.serviceName != myService()) resolve(nsd, i) }
            override fun onServiceLost(i: NsdServiceInfo) { _screens.value = _screens.value.filterNot { it.name == i.serviceName } }
        }
        discovery = l
        runCatching { nsd.discoverServices(TYPE, NsdManager.PROTOCOL_DNS_SD, l) }.onFailure { discovery = null }
    }

    fun stopSearch() {
        searchers = (searchers - 1).coerceAtLeast(0)
        if (searchers > 0 || _follow.value) return
        val l = discovery ?: return
        discovery = null
        runCatching { (app.getSystemService(Context.NSD_SERVICE) as NsdManager).stopServiceDiscovery(l) }
    }

    @Suppress("DEPRECATION")
    private fun resolve(nsd: NsdManager, i: NsdServiceInfo) {
        runCatching {
            nsd.resolveService(i, object : NsdManager.ResolveListener {
                override fun onResolveFailed(i: NsdServiceInfo, e: Int) {}
                override fun onServiceResolved(r: NsdServiceInfo) {
                    val host = r.host?.hostAddress ?: return
                    val attrs = runCatching { r.attributes }.getOrNull().orEmpty()
                    fun attr(k: String) = attrs[k]?.let { String(it) }
                    found(r.serviceName, host, r.port, attr("kind"), attr("id"))
                }
            })
        }
    }

    /** A device was found (also used by the tests). Older versions say nothing about themselves: those are TVs. */
    internal fun found(name: String, host: String, port: Int, kind: String?, id: String?) {
        if (id != null && id == myId) return
        val s = Screen(name, host, port, Kind.of(kind) ?: Kind.TV, id)
        _screens.value = (_screens.value.filterNot { it.name == s.name } + s).sortedWith(compareBy({ it.kind.ordinal }, { it.label }))
        // first time: take a TV by itself, like before
        if (chosen == null && s.kind == Kind.TV) choose(s.name)
    }

    fun choose(name: String) {
        if (::app.isInitialized) prefs.edit().putString("tv", name).apply()
        if (_chosen.value != name) _tvState.value = null
        _chosen.value = name
    }

    /** Connect: choose the device and say hello, so it glows for a moment. */
    fun connect(s: Screen) {
        choose(s.name)
        scope.launch { send(JSONObject().put("type", "hello").put("glow", true).put("art", true)) }
    }

    fun setLive(on: Boolean) {
        prefs.edit().putBoolean("live", on).apply(); _live.value = on
        if (on) sendStyle(toast = true)
    }

    internal fun target(): Screen? = _screens.value.firstOrNull { it.name == chosen } ?: _screens.value.firstOrNull { it.kind == Kind.TV }

    /** Sends one message to the chosen device; null if it could not be reached. */
    suspend fun send(m: JSONObject): JSONObject? = withContext(Dispatchers.IO) {
        val t = target() ?: return@withContext null
        if (::app.isInitialized) m.put("from", myName()).put("kind", myKind().wire).put("fromId", myId)
        val known = _tvState.value
        if (m.optBoolean("art") && known?.artKey != null && known.art != null) m.put("artKey", known.artKey)
        try {
            Socket().use { s ->
                s.connect(InetSocketAddress(t.host, t.port), 4_000)
                s.soTimeout = 8_000
                s.getOutputStream().write((m.toString() + "\n").toByteArray()); s.getOutputStream().flush()
                val a = s.getInputStream().bufferedReader().readLine()?.let { JSONObject(it) }
                a?.let { take(it) }
                a
            }
        } catch (_: Exception) { null }
    }

    /** Takes in a device's answer (also used by the tests). */
    internal fun take(a: JSONObject) {
        val old = _tvState.value
        val key = a.optString("artKey").ifBlank { null }
        val art = a.optString("art").ifBlank { null }?.let { b ->
            runCatching { android.util.Base64.decode(b, android.util.Base64.NO_WRAP).let { BitmapFactory.decodeByteArray(it, 0, it.size) } }.getOrNull()
        } ?: old?.art?.takeIf { old.artKey == key }
        _tvState.value = TvState(
            a.optBoolean("playing"), a.optString("title").ifBlank { null }, a.optString("artist").ifBlank { null }, a.optString("app").ifBlank { null },
            a.optLong("pos"), a.optLong("dur"), SystemClock.elapsedRealtime(), key, art, Kind.of(a.optString("kind")), a.optString("name").ifBlank { null },
        )
        if (_follow.value) main.post { MediaHub.remoteChanged() }
    }

    fun command(c: String, by: Long = 0) { scope.launch { send(JSONObject().put("type", "cmd").put("c", c).put("by", by).put("art", true)) } }

    fun seekTo(ms: Long) { scope.launch { send(JSONObject().put("type", "cmd").put("c", "seekTo").put("ms", ms).put("art", true)) } }

    /** Ask the chosen device what it plays (with its cover). */
    fun poll() { scope.launch { send(JSONObject().put("type", "hello").put("art", true)) } }

    private var lastDesign: String? = null
    private var lastPhoto: String? = null

    /** This device's style to the chosen one. The record's pictures only when another record was chosen. */
    fun sendStyle(toast: Boolean = false, done: ((Boolean) -> Unit)? = null) {
        scope.launch {
            val look = Looks.snapshot(app, "Von " + myName(), freezeLive = false)
            val designId = look.designOrNull()?.let { "${it.id}|${it.image}|${it.drawing}" }
            val pics = designId != null && designId != lastDesign
            val m = JSONObject().put("type", "look").put("code", Looks.encode(look, withPictures = pics)).put("pics", pics).put("toast", toast)
            // own gallery photo as background: goes along (the picture itself only when it changed)
            val photoKey = if (Prefs.settings.value.bgMode == BgMode.PHOTO && PhotoBg.has()) {
                val f = PhotoBg.fileFor(PhotoBg.current)
                "${PhotoBg.current}|${f.length()}|${f.lastModified()}".also { k ->
                    m.put("photoKey", k).put("pz", PhotoBg.zoom().toDouble()).put("px", PhotoBg.offX().toDouble()).put("py", PhotoBg.offY().toDouble())
                    if (k != lastPhoto) runCatching { m.put("photo", android.util.Base64.encodeToString(f.readBytes(), android.util.Base64.NO_WRAP)) }
                }
            } else null
            var answer = send(m)
            // the other device does not have this photo (yet / any more): send it once with the picture
            if (answer != null && photoKey != null && !m.has("photo") && answer.optString("photoKey") != photoKey) {
                runCatching { m.put("photo", android.util.Base64.encodeToString(PhotoBg.fileFor(PhotoBg.current).readBytes(), android.util.Base64.NO_WRAP)) }
                answer = send(m)
            }
            val ok = answer != null
            if (ok) { lastDesign = designId; if (photoKey != null) lastPhoto = photoKey }
            done?.let { f -> main.post { f(ok) } }
        }
    }

    private var styleJob: Job? = null

    @OptIn(FlowPreview::class)
    private fun watchStyle() {
        styleJob = scope.launch {
            kotlinx.coroutines.flow.merge(Prefs.settings.drop(1), PhotoBg.version.drop(1)).debounce(700).collect { if (_live.value) sendStyle() }
        }
    }

    // ------------------------------------------------------------------ "Musik überall"

    private var followJob: Job? = null

    fun setFollow(on: Boolean) {
        if (::app.isInitialized) prefs.edit().putBoolean("follow", on).apply()
        _follow.value = on
        if (on) startFollow() else { followJob?.cancel(); followJob = null; stopSearch() }
        main.post { MediaHub.remoteChanged() }
    }

    private fun startFollow() {
        if (followJob != null) return
        startSearch()
        followJob = scope.launch {
            while (isActive) {
                if (target() != null) send(JSONObject().put("type", "hello").put("art", true))
                delay(1_500)
            }
        }
    }

    /** While following: the chosen device's song as this device's player state (null = use the own music). */
    fun followedState(): PlayerState? {
        if (!_follow.value) return null
        val t = _tvState.value ?: return null
        val title = t.title ?: return null
        if (SystemClock.elapsedRealtime() - t.at > 10_000) return null // device gone
        return PlayerState(
            track = Track(title, t.artist.orEmpty(), "", t.durationMs, t.art),
            isPlaying = t.playing, positionMs = t.positionMs, updateTime = t.at,
            packageName = "vinyla.device", appLabel = (t.name ?: target()?.label ?: "Gerät") + (t.app?.let { " · $it" } ?: ""),
            hasPermission = true, canSeek = t.durationMs > 0,
        )
    }

    /** For tests. */
    internal fun resetForTest() {
        _screens.value = emptyList(); _tvState.value = null; _follow.value = false; _greet.value = null; _chosen.value = null
    }
}

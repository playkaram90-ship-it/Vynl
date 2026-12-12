package app.vynl.data

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import app.vynl.music.MediaHub
import app.vynl.ui.Tv
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket

/**
 * Phone ↔ TV in the same Wi-Fi, without Google account and without internet.
 *
 * The TV opens a small door in the home network and calls itself "Vinyla – <TV name>".
 * The phone finds it by itself and can then
 *  - send its style (record, colours, lyrics, clock, background ...) - once, or live on every change,
 *  - press pause / next / back / seek for the TV,
 *  - see what the TV plays.
 * One message = one short connection with one line of JSON, the answer is one line of JSON.
 */
object TvLink {
    private const val TYPE = "_vinyla._tcp."
    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var app: Context
    private val prefs by lazy { app.getSharedPreferences("tv_link", Context.MODE_PRIVATE) }

    data class Screen(val name: String, val host: String, val port: Int)

    /** What the phone knows about a TV it talked to. */
    data class TvState(val playing: Boolean = false, val title: String? = null, val artist: String? = null, val app: String? = null)

    private val _screens = MutableStateFlow<List<Screen>>(emptyList())
    val screens: StateFlow<List<Screen>> = _screens.asStateFlow()

    private val _tvState = MutableStateFlow<TvState?>(null)
    val tvState: StateFlow<TvState?> = _tvState.asStateFlow()

    private val _live = MutableStateFlow(false)
    /** Phone: send every style change to the chosen TV at once. */
    val live: StateFlow<Boolean> = _live.asStateFlow()

    /** Phone: the TV it talks to (its name; the address is looked up again each time). */
    val chosen get() = prefs.getString("tv", null)

    fun init(context: Context) {
        app = context.applicationContext
        if (Build.FINGERPRINT.contains("robolectric")) return
        _live.value = prefs.getBoolean("live", false)
        if (Tv.isTv(app)) startServer() else watchStyle()
    }

    // ------------------------------------------------------------------ TV side

    private var server: ServerSocket? = null
    private var registered: NsdManager.RegistrationListener? = null

    private fun tvName(): String =
        runCatching { android.provider.Settings.Global.getString(app.contentResolver, "device_name") }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: Build.MODEL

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
        val info = NsdServiceInfo().apply { serviceName = "Vinyla – " + tvName(); serviceType = TYPE; port = s.localPort }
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

    /** What the TV does with a message (also used by the tests). */
    internal fun handle(m: JSONObject): JSONObject {
        when (m.optString("type")) {
            "look" -> {
                val look = Looks.decode(m.optString("code")) ?: return JSONObject().put("ok", false)
                // the record pictures come only when they changed - otherwise keep the ones the TV already has
                val d = look.designOrNull()
                val have = d?.let { x -> DesignStore.designs.value.firstOrNull { it.id == x.id } }
                val fixed = if (!m.optBoolean("pics") && d != null && have != null)
                    look.copy(design = d.copy(image = have.image, drawing = have.drawing).toJson()) else look
                main.post {
                    Looks.apply(app, fixed)
                    if (m.optBoolean("toast")) Toast.makeText(app, "Stil vom Handy übernommen", Toast.LENGTH_SHORT).show()
                }
            }
            "cmd" -> main.post {
                when (m.optString("c")) {
                    "playPause" -> MediaHub.playPause()
                    "next" -> MediaHub.next()
                    "previous" -> MediaHub.previous()
                    "seek" -> {
                        val st = MediaHub.state.value
                        MediaHub.seekTo((st.currentPosition(android.os.SystemClock.elapsedRealtime()) + m.optLong("by")).coerceAtLeast(0))
                    }
                    "lyrics" -> Prefs.update { it.copy(showLyrics = !it.showLyrics, lyricsOnly = false) }
                }
            }
        }
        val st = MediaHub.state.value
        return JSONObject().put("ok", true).put("playing", st.isPlaying)
            .put("title", st.track?.title).put("artist", st.track?.artist).put("app", st.appLabel)
    }

    // ------------------------------------------------------------------ phone side

    private var discovery: NsdManager.DiscoveryListener? = null

    /** Look for TVs while the screen that shows them is open. */
    fun startSearch() {
        if (!::app.isInitialized || discovery != null || Tv.isTv(app)) return
        val nsd = app.getSystemService(Context.NSD_SERVICE) as NsdManager
        val l = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(t: String) {}
            override fun onDiscoveryStopped(t: String) {}
            override fun onStartDiscoveryFailed(t: String, e: Int) { discovery = null }
            override fun onStopDiscoveryFailed(t: String, e: Int) {}
            override fun onServiceFound(i: NsdServiceInfo) { resolve(nsd, i) }
            override fun onServiceLost(i: NsdServiceInfo) { _screens.value = _screens.value.filterNot { it.name == i.serviceName } }
        }
        discovery = l
        runCatching { nsd.discoverServices(TYPE, NsdManager.PROTOCOL_DNS_SD, l) }.onFailure { discovery = null }
    }

    fun stopSearch() {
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
                    val s = Screen(r.serviceName, host, r.port)
                    _screens.value = _screens.value.filterNot { it.name == s.name } + s
                    if (chosen == null) choose(s.name)
                }
            })
        }
    }

    fun choose(name: String) { prefs.edit().putString("tv", name).apply(); _tvState.value = null }

    fun setLive(on: Boolean) {
        prefs.edit().putBoolean("live", on).apply(); _live.value = on
        if (on) sendStyle(toast = true)
    }

    private fun target(): Screen? = _screens.value.firstOrNull { it.name == chosen } ?: _screens.value.firstOrNull()

    /** Sends one message to the TV; null if it could not be reached. */
    suspend fun send(m: JSONObject): JSONObject? = withContext(Dispatchers.IO) {
        val t = target() ?: return@withContext null
        try {
            Socket().use { s ->
                s.connect(InetSocketAddress(t.host, t.port), 4_000)
                s.soTimeout = 8_000
                s.getOutputStream().write((m.toString() + "\n").toByteArray()); s.getOutputStream().flush()
                val a = s.getInputStream().bufferedReader().readLine()?.let { JSONObject(it) }
                a?.let { _tvState.value = TvState(it.optBoolean("playing"), it.optString("title").ifBlank { null }, it.optString("artist").ifBlank { null }, it.optString("app").ifBlank { null }) }
                a
            }
        } catch (_: Exception) { null }
    }

    fun command(c: String, by: Long = 0) { scope.launch { send(JSONObject().put("type", "cmd").put("c", c).put("by", by)) } }

    private var lastDesign: String? = null

    /** The phone's style to the TV. The record's pictures only when another record was chosen. */
    fun sendStyle(toast: Boolean = false, done: ((Boolean) -> Unit)? = null) {
        scope.launch {
            val look = Looks.snapshot(app, "Vom Handy", freezeLive = false)
            val designId = look.designOrNull()?.let { "${it.id}|${it.image}|${it.drawing}" }
            val pics = designId != null && designId != lastDesign
            val ok = send(JSONObject().put("type", "look").put("code", Looks.encode(look, withPictures = pics)).put("pics", pics).put("toast", toast)) != null
            if (ok) lastDesign = designId
            done?.let { f -> main.post { f(ok) } }
        }
    }

    private var styleJob: Job? = null

    @OptIn(FlowPreview::class)
    private fun watchStyle() {
        styleJob = scope.launch {
            Prefs.settings.drop(1).debounce(700).collect { if (_live.value) sendStyle() }
        }
    }
}

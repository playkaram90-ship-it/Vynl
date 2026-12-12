package app.vynl.music

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import app.vynl.lyrics.Names
import app.vynl.ui.TvOverlay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

/**
 * The YouTube app on a TV does not tell Android what it plays (unlike Spotify), so Vinyla can't read it the
 * usual way. But YouTube has its own remote control link - the one the phone uses for "cast to TV" and
 * "Mit TV-Code verknüpfen". Vinyla joins it like a phone remote and gets: which video plays, where in the song,
 * playing or paused - and can send play / pause / next / previous / seek. YouTube itself plays (with the
 * user's account and Premium), Vinyla only shows it.
 *
 * Protocol as used by the open-source library pyytlounge (MIT) and iSponsorBlockTV.
 */
object YtLounge {
    private const val API = "https://www.youtube.com/api/lounge"
    private const val NAME = "Vinyla"

    private lateinit var app: Context
    private val prefs by lazy { app.getSharedPreferences("yt_lounge", Context.MODE_PRIVATE) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    data class Status(
        val linked: Boolean = false,
        val connected: Boolean = false,
        val screen: String? = null,
        val message: String? = null,
    )
    private val _status = MutableStateFlow(Status())
    val status: StateFlow<Status> = _status.asStateFlow()

    // connection
    @Volatile private var token: String? = null
    @Volatile private var sid: String? = null
    @Volatile private var gsession: String? = null
    @Volatile private var aid: Long = 0
    @Volatile private var ofs = 1

    // what plays
    @Volatile var videoId: String? = null
        private set
    @Volatile private var ytState = -1
    @Volatile private var curTime = 0.0
    @Volatile private var duration = 0.0
    @Volatile private var at = 0L
    @Volatile private var metaFor: String? = null
    @Volatile private var meta: Track? = null

    /** Called whenever something changed (new song, play/pause, position). */
    var onChange: (() -> Unit)? = null

    private val screenId get() = prefs.getString("screenId", null)
    private val deviceId: String
        get() = prefs.getString("deviceId", null) ?: UUID.randomUUID().toString().also { prefs.edit().putString("deviceId", it).apply() }

    fun init(context: Context) {
        app = context.applicationContext
        _status.value = Status(linked = screenId != null, screen = prefs.getString("screenName", null))
        if (screenId != null) start()
    }

    val isPlaying get() = ytState == 1 || ytState == 3

    /** The song as Vinyla shows it, or null if YouTube plays nothing. */
    fun track(): Track? {
        val id = videoId ?: return null
        val m = meta?.takeIf { metaFor == id } ?: return null
        return m.copy(durationMs = (duration * 1000).toLong().takeIf { it > 0 } ?: m.durationMs)
    }

    fun positionMs(): Long = (curTime * 1000).toLong()

    /** Where the song was at moment [t] (elapsedRealtime), counting on from the last message while it played. */
    fun positionAt(t: Long): Long = positionMs() + if (isPlaying) (t - at).coerceAtLeast(0) else 0

    /** The playlist the song came from, if YouTube said so. */
    @Volatile var listId: String? = null
        private set

    /** Link that opens YouTube straight on this song at this second (and in its playlist). */
    fun watchUrl(id: String, ms: Long): String =
        "https://www.youtube.com/watch?v=$id&t=${(ms / 1000).coerceAtLeast(0)}s" + (listId?.let { "&list=$it" } ?: "")
    fun updateTime(): Long = at

    // ------------------------------------------------------------------ linking

    /**
     * Link with the code from YouTube: Einstellungen → "Mit TV-Code verknüpfen" (12 digits).
     * Returns null if it worked, otherwise what went wrong (in German, for the screen).
     */
    suspend fun linkWithCode(code: String): String? = withContext(Dispatchers.IO) {
        val digits = code.filter { it.isDigit() }
        if (digits.length < 8) return@withContext "Bitte den ganzen Code eingeben (12 Ziffern)."
        try {
            val r = post("$API/pairing/get_screen", mapOf("pairing_code" to digits))
            if (r.first != 200) return@withContext "YouTube kennt diesen Code nicht (Fehler ${r.first}). Code abgelaufen? Neuen holen."
            val screen = JSONObject(r.second).getJSONObject("screen")
            save(screen.getString("screenId"), screen.optString("name", "Fernseher"))
            token = screen.optString("loungeToken").ifBlank { null }
            start(); null
        } catch (e: Exception) { "Keine Verbindung zu YouTube: ${e.message}" }
    }

    /** Try without a code: the TV's own cast service tells the YouTube screen id (works on many TVs). */
    suspend fun linkAutomatically(): String? = withContext(Dispatchers.IO) {
        for (url in listOf("http://127.0.0.1:8008/apps/YouTube", "http://localhost:8008/apps/YouTube")) {
            try {
                val c = (URL(url).openConnection() as HttpURLConnection).apply { connectTimeout = 2500; readTimeout = 2500 }
                val text = c.inputStream.bufferedReader().use { it.readText() }
                val id = Regex("<screenId>([^<]+)</screenId>").find(text)?.groupValues?.get(1)
                if (id != null) {
                    save(id, "Dieser Fernseher")
                    token = null
                    if (refreshToken()) { start(); return@withContext null }
                }
            } catch (_: Exception) {}
        }
        "Automatisch ging es nicht – bitte mit dem TV-Code verbinden."
    }

    fun unlink() {
        job?.cancel(); job = null
        prefs.edit().remove("screenId").remove("screenName").apply()
        token = null; sid = null; gsession = null; videoId = null; ytState = -1
        _status.value = Status()
        onChange?.invoke()
    }

    private fun save(id: String, name: String) {
        prefs.edit().putString("screenId", id).putString("screenName", name).apply()
        _status.value = Status(linked = true, screen = name)
    }

    // ------------------------------------------------------------------ remote control

    fun play() = command("play")
    fun pause() = command("pause")
    fun next() = command("next")
    fun previous() = command("previous")
    /** Start this video again at this second (last resort when YouTube came back without its player). */
    fun playVideo(id: String, atMs: Long) =
        command("setPlaylist", mapOf("videoId" to id, "currentTime" to String.format(java.util.Locale.ROOT, "%.1f", atMs / 1000.0)))

    /** Last moment YouTube was playing (now, if it plays). */
    @Volatile var lastPlayingAt = 0L
        private set

    fun wasPlayingSince(t: Long) = isPlaying || lastPlayingAt >= t

    fun seekTo(ms: Long) {
        // show the jump at once, YouTube confirms a moment later
        curTime = ms / 1000.0; at = SystemClock.elapsedRealtime(); onChange?.invoke()
        command("seekTo", mapOf("newTime" to String.format(java.util.Locale.ROOT, "%.1f", ms / 1000.0)))
    }

    private fun command(sc: String, params: Map<String, String> = emptyMap()) {
        if (sid == null) {
            // not connected right now: send it as soon as the link is back
            synchronized(pending) { pending.addLast(Triple(sc, params, SystemClock.elapsedRealtime())) }
            if (screenId != null) { start(); wake.trySend(Unit) }
            return
        }
        scope.launch {
            try {
                val o = ofs++
                val body = linkedMapOf("count" to "1", "ofs" to o.toString(), "req0__sc" to sc)
                params.forEach { (k, v) -> body["req0_$k"] = v }
                val q = common() + ("RID" to (o + 1).toString())
                val r = post("$API/bc/bind?" + form(q), body)
                if (r.first == 400 || r.first == 410 || r.first == 401) {
                    sid = null
                    if (r.first == 401) token = null
                    synchronized(pending) { pending.addLast(Triple(sc, params, SystemClock.elapsedRealtime())) }
                    wake.trySend(Unit)
                }
            } catch (_: Exception) {}
        }
    }

    // ------------------------------------------------------------------ connection loop

    private fun start() {
        if (job?.isActive == true) return
        job = scope.launch {
            var wait = 3_000L
            while (isActive && screenId != null) {
                try {
                    if (token == null && !refreshToken()) {
                        msg("YouTube antwortet nicht – nächster Versuch gleich"); nap(wait); wait = (wait * 2).coerceAtMost(60_000); continue
                    }
                    if (!connect()) { nap(wait); wait = (wait * 2).coerceAtMost(60_000); continue }
                    wait = 3_000L
                    if (!_status.value.connected) TvOverlay.note("Mit YouTube verbunden")
                    _status.value = _status.value.copy(connected = true, message = null)
                    command("getNowPlaying")
                    flushPending()
                    // each listen ends after a few minutes - then just listen again (no new "connected" message on the TV)
                    while (isActive && subscribe()) {}
                } catch (e: Exception) {
                    msg("Verbindung unterbrochen – verbinde neu")
                }
                sid = null; gsession = null
                if (_status.value.connected) TvOverlay.note("YouTube-Verbindung kurz weg – verbinde neu")
                _status.value = _status.value.copy(connected = false)
                nap(wait); wait = (wait * 2).coerceAtMost(60_000)
            }
        }
    }

    /** Waits, but wakes at once when a command is waiting (YouTube just came back to the front). */
    private val wake = Channel<Unit>(Channel.CONFLATED)
    private suspend fun nap(ms: Long) { withTimeoutOrNull(ms) { wake.receive() } }

    private val pending = ArrayDeque<Triple<String, Map<String, String>, Long>>()

    private fun flushPending() {
        val now = SystemClock.elapsedRealtime()
        val list = synchronized(pending) { pending.toList().also { pending.clear() } }
        list.filter { now - it.third < 20_000 }.forEach { command(it.first, it.second) }
    }

    private fun msg(m: String) { _status.value = _status.value.copy(message = m) }

    private fun refreshToken(): Boolean {
        val id = screenId ?: return false
        return try {
            val r = post("$API/pairing/get_lounge_token_batch", mapOf("screen_ids" to id))
            if (r.first != 200) return false
            val s = JSONObject(r.second).getJSONArray("screens").getJSONObject(0)
            token = s.getString("loungeToken"); true
        } catch (_: Exception) { false }
    }

    private fun connect(): Boolean {
        val t = token ?: return false
        val body = linkedMapOf(
            "app" to "web", "mdx-version" to "3", "name" to NAME, "id" to deviceId, "device" to "REMOTE_CONTROL",
            "capabilities" to "que,dsdtr,atp,vsp", "magnaKey" to "cloudPairedDevice", "ui" to "false",
            "deviceContext" to "user_agent=dunno&window_width_points=&window_height_points=&os_name=android&ms=",
            "theme" to "cl", "loungeIdToken" to t,
        )
        val r = post("$API/bc/bind?RID=1&VER=8&CVER=1&auth_failure_option=send_error", body)
        if (r.first == 401) { token = null; return false }
        if (r.first != 200) { msg("YouTube-Verbindung abgelehnt (${r.first})"); return false }
        aid = 0
        parseChunks(r.second.lineSequence().iterator())
        ofs = 1
        return sid != null && gsession != null
    }

    /** Listens until YouTube ends it. true = all fine, listen again; false = connect anew. */
    private fun subscribe(): Boolean {
        val q = common() + listOf("RID" to "rpc", "CI" to "0", "TYPE" to "xmlhttp")
        val c = (URL("$API/bc/bind?" + form(q)).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 5 * 60_000 // YouTube sends a "noop" now and then
        }
        try {
            when (c.responseCode) {
                200 -> {}
                401 -> { token = null; return false }
                else -> return false
            }
            BufferedReader(InputStreamReader(c.inputStream, Charsets.UTF_8)).use { r ->
                parseChunks(generateSequence { r.readLine() }.iterator())
            }
            return sid != null
        } catch (_: java.net.SocketTimeoutException) {
            return sid != null
        } finally { c.disconnect() }
    }

    private fun common(): List<Pair<String, String>> = listOf(
        "name" to NAME, "loungeIdToken" to (token ?: ""), "SID" to (sid ?: ""), "AID" to aid.toString(),
        "gsessionid" to (gsession ?: ""), "device" to "REMOTE_CONTROL", "app" to "youtube-desktop", "VER" to "8", "v" to "2",
    )

    /** The answer comes in pieces: a line with the length, then the JSON. */
    internal fun parseChunks(lines: Iterator<String>) {
        var inChunk = false
        var remaining = 0
        val cur = StringBuilder()
        while (lines.hasNext()) {
            val line = lines.next()
            val n = line.trim().toIntOrNull()
            // a bare number starts a piece (also if the last piece was never complete)
            if (n != null && (!inChunk || remaining <= 0)) { inChunk = true; remaining = n; cur.setLength(0); continue }
            if (!inChunk) continue
            cur.append(line).append('\n')
            remaining -= line.length + 1
            // the length can be off by a few letters (emoji in titles) - so also try whenever a line closes the list
            if (remaining <= 0 || line.trimEnd().endsWith("]")) {
                val list = try { JSONArray(cur.toString()) } catch (_: Exception) { null }
                if (list != null) { inChunk = false; events(list) }
                else if (cur.length > 1_000_000) inChunk = false
            }
        }
    }

    internal fun events(list: JSONArray) {
        var changed = false
        for (i in 0 until list.length()) {
            val e = list.getJSONArray(i)
            aid = e.optLong(0, aid)
            val body = e.getJSONArray(1)
            val type = body.optString(0)
            val arg = body.optJSONObject(1)
            when (type) {
                "c" -> sid = body.optString(1)
                "S" -> gsession = body.optString(1)
                "nowPlaying" -> {
                    val id = arg?.optString("videoId")?.ifBlank { null }
                    if (id != videoId) { videoId = id; if (id != null) { loadMeta(id); TvOverlay.note("YouTube: neues Lied ($id)") } }
                    arg?.let { playback(it) }
                    listId = arg?.optString("listId")?.ifBlank { null }
                    if (id == null) ytState = -1
                    changed = true
                }
                "onStateChange" -> { arg?.let { playback(it) }; changed = true }
                "loungeScreenDisconnected" -> { sid = null }
            }
        }
        if (changed) onChange?.invoke()
    }

    private fun playback(o: JSONObject) {
        val was = isPlaying
        o.optString("state").toIntOrNull()?.let { ytState = it }
        if (was || isPlaying) lastPlayingAt = SystemClock.elapsedRealtime()
        o.optString("currentTime").toDoubleOrNull()?.let { curTime = it }
        o.optString("duration").toDoubleOrNull()?.let { if (it > 0) duration = it }
        at = SystemClock.elapsedRealtime()
    }

    // ------------------------------------------------------------------ song name and cover

    private fun loadMeta(id: String) {
        scope.launch {
            val t = fetchMeta(id) ?: return@launch
            if (videoId == id) { meta = t; metaFor = id; onChange?.invoke() }
        }
    }

    private fun fetchMeta(id: String): Track? = try {
        val watch = URLEncoder.encode("https://www.youtube.com/watch?v=$id", "UTF-8")
        val r = get("https://www.youtube.com/oembed?url=$watch&format=json")
        val o = if (r.first == 200) JSONObject(r.second) else JSONObject()
        val (title, artist) = splitTitle(o.optString("title", ""), o.optString("author_name", ""))
        Track(title.ifBlank { "YouTube" }, artist, "", 0, cover(id))
    } catch (_: Exception) { null }

    /** "Amr Diab - Topic" → artist Amr Diab; "Fairuz - Kifak Inta (Official Video)" → Fairuz / Kifak Inta. */
    internal fun splitTitle(rawTitle: String, author: String): Pair<String, String> {
        val channel = author.removeSuffix(" - Topic").removeSuffix("VEVO").removeSuffix(" Official").trim()
        val dash = Regex("^(.+?)\\s[-–—]\\s(.+)$").find(rawTitle)
        val (t, a) = if (!author.endsWith(" - Topic") && dash != null) dash.groupValues[2] to dash.groupValues[1] else rawTitle to channel
        return Names.clean(t, a)
    }

    /** YouTube's picture of the video, cut to a square (for music it is the album cover). */
    private fun cover(id: String): Bitmap? {
        for (name in listOf("maxresdefault", "sddefault", "hqdefault")) {
            val b = try {
                val c = (URL("https://i.ytimg.com/vi/$id/$name.jpg").openConnection() as HttpURLConnection).apply { connectTimeout = 8000; readTimeout = 8000 }
                if (c.responseCode != 200) { c.disconnect(); null } else c.inputStream.use { BitmapFactory.decodeStream(it) }
            } catch (_: Exception) { null } ?: continue
            // sd/hq pictures are 4:3 with black bars above and below a 16:9 picture
            val contentH = if (name == "maxresdefault") b.height else (b.width * 9 / 16).coerceAtMost(b.height)
            val side = minOf(b.width, contentH)
            val sq = Bitmap.createBitmap(b, (b.width - side) / 2, (b.height - side) / 2, side, side)
            return Bitmap.createScaledBitmap(sq, minOf(side, 640), minOf(side, 640), true)
        }
        return null
    }

    // ------------------------------------------------------------------ http

    private fun form(p: Iterable<Pair<String, String>>) = p.joinToString("&") { (k, v) -> URLEncoder.encode(k, "UTF-8") + "=" + URLEncoder.encode(v, "UTF-8") }

    private fun post(url: String, body: Map<String, String>): Pair<Int, String> {
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true; connectTimeout = 15_000; readTimeout = 20_000
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        }
        try {
            c.outputStream.use { it.write(form(body.entries.map { it.key to it.value }).toByteArray()) }
            val code = c.responseCode
            val text = (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            return code to text
        } finally { c.disconnect() }
    }

    private fun get(url: String): Pair<Int, String> {
        val c = (URL(url).openConnection() as HttpURLConnection).apply { connectTimeout = 10_000; readTimeout = 10_000 }
        try {
            val code = c.responseCode
            val text = (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            return code to text
        } finally { c.disconnect() }
    }
}

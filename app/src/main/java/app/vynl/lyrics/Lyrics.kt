package app.vynl.lyrics

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs

data class LyricLine(val timeMs: Long, val text: String)

sealed interface LyricsState {
    data object Idle : LyricsState
    data object Loading : LyricsState
    data object NotFound : LyricsState
    data object Instrumental : LyricsState
    data object Offline : LyricsState
    /** Time-synced lines (karaoke). */
    data class Synced(val lines: List<LyricLine>) : LyricsState
    /** Only plain text available. */
    data class Plain(val lines: List<String>) : LyricsState
}

/** Loads lyrics from LRCLIB (free, open lyrics database) and caches them on the device. */
object LyricsRepo {
    private lateinit var cacheDir: File
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow<LyricsState>(LyricsState.Idle)
    val state: StateFlow<LyricsState> = _state.asStateFlow()
    private var currentKey: String? = null
    private var job: Job? = null

    fun init(context: Context) {
        cacheDir = File(context.cacheDir, "lyrics").apply { mkdirs() }
    }

    /** Only for screenshot tests. */
    fun setForTest(key: String, s: LyricsState) { currentKey = key; _state.value = s }

    fun request(title: String?, artist: String?, album: String?, durationMs: Long) {
        if (title.isNullOrBlank()) { currentKey = null; _state.value = LyricsState.Idle; return }
        val key = "${artist.orEmpty().lowercase()}|${title.lowercase()}"
        if (key == currentKey && _state.value !is LyricsState.Offline) return
        currentKey = key
        job?.cancel()
        _state.value = LyricsState.Loading
        job = scope.launch {
            val result = withContext(Dispatchers.IO) { load(key, title, artist.orEmpty(), album.orEmpty(), durationMs) }
            if (currentKey == key) _state.value = result
        }
    }

    private fun load(key: String, title: String, artist: String, album: String, durationMs: Long): LyricsState {
        val file = File(cacheDir, "${key.hashCode()}.json")
        if (file.exists()) runCatching { return parse(JSONObject(file.readText())) }
        return try {
            val obj = find(title, artist, album, durationMs)
            if (obj == null) LyricsState.NotFound else {
                runCatching { file.writeText(obj.toString()) }
                parse(obj)
            }
        } catch (e: java.io.IOException) {
            LyricsState.Offline
        }
    }

    /**
     * Tries several ways to find the song. Players like YouTube Music often report titles such as
     * "Song (Official Video)" or artists such as "Artist VEVO" / "Artist - Topic", which a lyrics
     * database does not know - so names are cleaned and a free-text search is used as fallback.
     */
    private fun find(rawTitle: String, rawArtist: String, album: String, durationMs: Long): JSONObject? {
        val (title, artist) = Names.clean(rawTitle, rawArtist)
        fetchExact(title, artist, album, durationMs)?.let { if (hasLyrics(it)) return it }
        val candidates = LinkedHashMap<Long, JSONObject>()
        fun add(url: String) {
            val (code, body) = http(url)
            if (code != 200) return
            val arr = JSONArray(body)
            for (k in 0 until arr.length()) arr.getJSONObject(k).let { candidates.putIfAbsent(it.optLong("id"), it) }
        }
        if (artist.isNotBlank()) add("https://lrclib.net/api/search?track_name=${enc(title)}&artist_name=${enc(artist)}")
        if (candidates.values.none { good(it, title, durationMs) }) add("https://lrclib.net/api/search?q=${enc("$artist $title".trim())}")
        if (candidates.values.none { good(it, title, durationMs) }) add("https://lrclib.net/api/search?q=${enc(title)}")
        return candidates.values.filter { hasLyrics(it) }
            .maxByOrNull { score(it, title, artist, durationMs) }
            ?.takeIf { score(it, title, artist, durationMs) > 0.9 }
    }

    private fun hasLyrics(o: JSONObject) = o.optBoolean("instrumental") ||
        (!o.isNull("syncedLyrics") && o.optString("syncedLyrics").isNotBlank()) ||
        (!o.isNull("plainLyrics") && o.optString("plainLyrics").isNotBlank())

    private fun good(o: JSONObject, title: String, durationMs: Long) =
        hasLyrics(o) && Names.similarity(o.optString("trackName"), title) > 0.6 &&
            (durationMs <= 0 || abs(o.optDouble("duration", 0.0) * 1000 - durationMs) < 6000)

    private fun score(o: JSONObject, title: String, artist: String, durationMs: Long): Double {
        var sc = Names.similarity(o.optString("trackName"), title) * 2.0
        sc += Names.similarity(o.optString("artistName"), artist)
        if (!o.isNull("syncedLyrics") && o.optString("syncedLyrics").isNotBlank()) sc += 0.6
        if (durationMs > 0) {
            val diff = abs(o.optDouble("duration", 0.0) * 1000 - durationMs) / 1000.0
            sc += when { diff < 3 -> 1.0; diff < 8 -> 0.5; diff < 20 -> 0.0; else -> -1.0 }
        }
        return sc
    }

    private fun fetchExact(title: String, artist: String, album: String, durationMs: Long): JSONObject? {
        if (artist.isBlank()) return null
        val q = buildString {
            append("track_name=").append(enc(title))
            append("&artist_name=").append(enc(artist))
            if (album.isNotBlank()) append("&album_name=").append(enc(album))
            if (durationMs > 0) append("&duration=").append(durationMs / 1000)
        }
        val (code, body) = http("https://lrclib.net/api/get?$q")
        return if (code == 200) JSONObject(body) else null
    }

    // ---- manual search (when the automatic match is wrong or missing) ----

    data class Candidate(val json: JSONObject) {
        val title: String get() = json.optString("trackName")
        val artist: String get() = json.optString("artistName")
        val durationSec: Int get() = json.optDouble("duration", 0.0).toInt()
        val synced: Boolean get() = !json.isNull("syncedLyrics") && json.optString("syncedLyrics").isNotBlank()
    }

    /** Default text for the search field. */
    fun suggestQuery(title: String?, artist: String?): String {
        val (t, a) = Names.clean(title.orEmpty(), artist.orEmpty())
        return "$a $t".trim()
    }

    suspend fun search(query: String): List<Candidate> = withContext(Dispatchers.IO) {
        runCatching {
            val (code, body) = http("https://lrclib.net/api/search?q=${enc(query)}")
            if (code != 200) emptyList() else {
                val arr = JSONArray(body)
                (0 until arr.length()).map { Candidate(arr.getJSONObject(it)) }.filter { hasLyrics(it.json) }
                    .sortedByDescending { it.synced }
            }
        }.getOrDefault(emptyList())
    }

    /** Uses the chosen result for the current song and remembers it. */
    fun choose(c: Candidate) {
        val key = currentKey ?: return
        runCatching { File(cacheDir, "${key.hashCode()}.json").writeText(c.json.toString()) }
        _state.value = parse(c.json)
    }

    private fun http(url: String): Pair<Int, String> {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 8000
        c.readTimeout = 10000
        c.setRequestProperty("User-Agent", "Vynl/1.3 (Android lyrics display)")
        return try {
            val code = c.responseCode
            code to (if (code == 200) c.inputStream.bufferedReader().readText() else "")
        } finally { c.disconnect() }
    }

    fun parse(o: JSONObject): LyricsState {
        if (o.optBoolean("instrumental")) return LyricsState.Instrumental
        val synced = if (o.isNull("syncedLyrics")) "" else o.optString("syncedLyrics")
        val lines = parseLrc(synced)
        if (lines.isNotEmpty()) return LyricsState.Synced(lines)
        val plain = if (o.isNull("plainLyrics")) "" else o.optString("plainLyrics")
        val pl = plain.lines().map { it.trim() }
        return if (pl.any { it.isNotEmpty() }) LyricsState.Plain(pl) else LyricsState.NotFound
    }

    private val tag = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")

    fun parseLrc(lrc: String): List<LyricLine> {
        val out = mutableListOf<LyricLine>()
        lrc.lineSequence().forEach { raw ->
            val tags = tag.findAll(raw).toList()
            if (tags.isEmpty()) return@forEach
            val text = raw.substring(tags.last().range.last + 1).trim()
            tags.forEach { m ->
                val min = m.groupValues[1].toLong()
                val sec = m.groupValues[2].toLong()
                val frac = m.groupValues[3]
                val ms = when (frac.length) { 0 -> 0L; 1 -> frac.toLong() * 100; 2 -> frac.toLong() * 10; else -> frac.take(3).toLong() }
                out += LyricLine(min * 60_000 + sec * 1000 + ms, text)
            }
        }
        return out.sortedBy { it.timeMs }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
}

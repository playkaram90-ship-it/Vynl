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
            val obj = fetchExact(title, artist, album, durationMs) ?: search(title, artist, durationMs)
            if (obj == null) LyricsState.NotFound else {
                runCatching { file.writeText(obj.toString()) }
                parse(obj)
            }
        } catch (e: java.io.IOException) {
            LyricsState.Offline
        }
    }

    private fun fetchExact(title: String, artist: String, album: String, durationMs: Long): JSONObject? {
        val q = buildString {
            append("track_name=").append(enc(cleanTitle(title)))
            append("&artist_name=").append(enc(artist))
            if (album.isNotBlank()) append("&album_name=").append(enc(album))
            if (durationMs > 0) append("&duration=").append(durationMs / 1000)
        }
        val (code, body) = http("https://lrclib.net/api/get?$q")
        return if (code == 200) JSONObject(body) else null
    }

    private fun search(title: String, artist: String, durationMs: Long): JSONObject? {
        val (code, body) = http("https://lrclib.net/api/search?track_name=${enc(cleanTitle(title))}&artist_name=${enc(artist)}")
        if (code != 200) return null
        val arr = JSONArray(body)
        if (arr.length() == 0) return null
        val all = (0 until arr.length()).map { arr.getJSONObject(it) }
        // prefer synced lyrics with the closest duration
        return all.sortedWith(
            compareBy<JSONObject>({ if (it.optString("syncedLyrics").isNullOrBlank() || it.isNull("syncedLyrics")) 1 else 0 },
                { if (durationMs > 0) kotlin.math.abs(it.optDouble("duration", 0.0) * 1000 - durationMs) else 0.0 }),
        ).first()
    }

    private fun http(url: String): Pair<Int, String> {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 8000
        c.readTimeout = 10000
        c.setRequestProperty("User-Agent", "Vynl/1.2 (Android lyrics display)")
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

    /** "Song (Remastered 2011) - Live" -> "Song" for better matches. */
    private fun cleanTitle(t: String) = t.replace(Regex("""\s*[(\[].*?(remaster|live|version|edit|mix|feat).*?[)\]]""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\s+-\s+.*(remaster|live|version|edit|mix).*$""", RegexOption.IGNORE_CASE), "").trim().ifEmpty { t }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
}

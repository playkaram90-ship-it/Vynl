package app.vynl.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

data class DayStat(val plays: Int = 0, val ms: Long = 0)
data class SongStat(val title: String, val artist: String, val plays: Int = 0, val ms: Long = 0, val last: Long = 0)

data class StatsSnapshot(
    val days: Map<String, DayStat> = emptyMap(),
    val songs: Map<String, SongStat> = emptyMap(),
    val artists: Map<String, Int> = emptyMap(),
) {
    val totalPlays get() = days.values.sumOf { it.plays }
    val totalMs get() = days.values.sumOf { it.ms }
    fun day(date: LocalDate) = days[date.toString()] ?: DayStat()
    fun topSongs(n: Int) = songs.values.sortedWith(compareByDescending<SongStat> { it.plays }.thenByDescending { it.ms }).take(n)
    /** Songs for the record crate: most recently heard first. */
    fun recentSongs(n: Int) = songs.values.sortedWith(compareByDescending<SongStat> { it.last }.thenByDescending { it.plays }).take(n)
    fun topArtists(n: Int) = artists.entries.sortedByDescending { it.value }.take(n).map { it.key to it.value }
}

object StatsStore {
    private lateinit var file: File
    private val _stats = MutableStateFlow(StatsSnapshot())
    val stats: StateFlow<StatsSnapshot> = _stats.asStateFlow()
    private var dirtyTicks = 0

    fun init(context: Context) {
        file = File(context.filesDir, "stats.json")
        _stats.value = runCatching { parse(JSONObject(file.readText())) }.getOrDefault(StatsSnapshot())
    }

    fun dataFile(): File? = if (::file.isInitialized) file else null

    /** Takes in stats from another device: per day and per song the bigger number wins (never counted twice). */
    fun mergeJson(text: String) {
        val o = runCatching { parse(JSONObject(text)) }.getOrNull() ?: return
        val s = _stats.value
        val days = s.days.toMutableMap()
        o.days.forEach { (k, v) -> val m = days[k]; days[k] = if (m == null) v else DayStat(maxOf(m.plays, v.plays), maxOf(m.ms, v.ms)) }
        val songs = s.songs.toMutableMap()
        o.songs.forEach { (k, v) -> val m = songs[k]; songs[k] = if (m == null) v else m.copy(plays = maxOf(m.plays, v.plays), ms = maxOf(m.ms, v.ms), last = maxOf(m.last, v.last)) }
        val artists = s.artists.toMutableMap()
        o.artists.forEach { (k, v) -> artists[k] = maxOf(artists[k] ?: 0, v) }
        _stats.value = StatsSnapshot(days, songs, artists)
        persist()
    }

    private fun today() = LocalDate.now().toString()

    fun addListening(title: String, artist: String, ms: Long) {
        val s = _stats.value
        val key = songKey(title, artist)
        val d = s.days[today()] ?: DayStat()
        val song = s.songs[key] ?: SongStat(title, artist)
        _stats.value = s.copy(
            days = s.days + (today() to d.copy(ms = d.ms + ms)),
            songs = s.songs + (key to song.copy(ms = song.ms + ms, last = System.currentTimeMillis())),
        )
        if (++dirtyTicks >= 30) persist()
    }

    fun countPlay(title: String, artist: String) {
        val s = _stats.value
        val key = songKey(title, artist)
        val d = s.days[today()] ?: DayStat()
        val song = s.songs[key] ?: SongStat(title, artist)
        val artistName = artist.ifBlank { "Unbekannt" }
        _stats.value = s.copy(
            days = s.days + (today() to d.copy(plays = d.plays + 1)),
            songs = s.songs + (key to song.copy(plays = song.plays + 1)),
            artists = s.artists + (artistName to (s.artists[artistName] ?: 0) + 1),
        )
        persist()
    }

    fun reset() {
        _stats.value = StatsSnapshot()
        persist()
    }

    fun persist() {
        dirtyTicks = 0
        val s = _stats.value
        val o = JSONObject()
        o.put("days", JSONObject().also { j -> s.days.forEach { (k, v) -> j.put(k, JSONObject().put("p", v.plays).put("ms", v.ms)) } })
        o.put("songs", JSONObject().also { j ->
            s.songs.forEach { (k, v) -> j.put(k, JSONObject().put("t", v.title).put("a", v.artist).put("p", v.plays).put("ms", v.ms).put("l", v.last)) }
        })
        o.put("artists", JSONObject().also { j -> s.artists.forEach { (k, v) -> j.put(k, v) } })
        runCatching { file.writeText(o.toString()) }
    }

    private fun parse(o: JSONObject): StatsSnapshot {
        val days = mutableMapOf<String, DayStat>()
        o.optJSONObject("days")?.let { j -> j.keys().forEach { k -> val v = j.getJSONObject(k); days[k] = DayStat(v.optInt("p"), v.optLong("ms")) } }
        val songs = mutableMapOf<String, SongStat>()
        o.optJSONObject("songs")?.let { j ->
            j.keys().forEach { k -> val v = j.getJSONObject(k); songs[k] = SongStat(v.optString("t"), v.optString("a"), v.optInt("p"), v.optLong("ms"), v.optLong("l")) }
        }
        val artists = mutableMapOf<String, Int>()
        o.optJSONObject("artists")?.let { j -> j.keys().forEach { k -> artists[k] = j.optInt(k) } }
        return StatsSnapshot(days, songs, artists)
    }

    fun songKey(title: String, artist: String) = "${artist.trim().lowercase()}|${title.trim().lowercase()}"
}

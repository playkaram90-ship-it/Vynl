package app.vynl.music

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Vinyla's own "Warteliste": music apps don't let other apps add to their queue, so Vinyla keeps the list
 * itself and starts the next song when the current one is about to end.
 */
object SongQueue {
    data class Item(val title: String, val artist: String) {
        val key get() = "${artist.lowercase()}|${title.lowercase()}"
    }

    private val _items = MutableStateFlow<List<Item>>(emptyList())
    val items: StateFlow<List<Item>> = _items.asStateFlow()
    private var firedFor: String? = null

    fun add(title: String, artist: String): Boolean {
        val i = Item(title, artist)
        if (_items.value.any { it.key == i.key }) return false
        _items.value = _items.value + i
        return true
    }

    fun remove(i: Item) { _items.value = _items.value.filterNot { it.key == i.key } }
    fun clear() { _items.value = emptyList() }

    /** Called every second: near the end of a song, the first one in the list starts. */
    fun onTick(context: Context, s: PlayerState) {
        val t = s.track ?: return
        val next = _items.value.firstOrNull() ?: return
        if (!s.isPlaying || t.durationMs < 20_000) return
        val left = t.durationMs - s.currentPosition()
        if (left > 2_500 || firedFor == t.key) return
        firedFor = t.key
        _items.value = _items.value.drop(1)
        MediaHub.playFromSearch(context, "${next.artist} ${next.title}".trim(), next.title, next.artist)
    }
}

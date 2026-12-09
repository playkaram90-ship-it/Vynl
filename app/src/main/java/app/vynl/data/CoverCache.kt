package app.vynl.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.security.MessageDigest

/** Remembers the cover of every song you hear, so the record crate can show real sleeves. */
object CoverCache {
    private var dir: File? = null
    private val memory = LruCache<String, Bitmap>(40)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val saved = mutableSetOf<String>()
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    fun init(context: Context) {
        dir = File(context.filesDir, "covers").apply { mkdirs() }
    }

    private fun file(title: String, artist: String): File? {
        val d = dir ?: return null
        val key = StatsStore.songKey(title, artist)
        val hash = MessageDigest.getInstance("SHA-1").digest(key.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(d, "$hash.jpg")
    }

    fun save(title: String, artist: String, art: Bitmap?) {
        if (art == null || art.isRecycled) return
        val f = file(title, artist) ?: return
        if (!saved.add(f.name)) return
        val key = StatsStore.songKey(title, artist)
        memory.put(key, art)
        scope.launch {
            runCatching {
                val max = 420
                val s = if (art.width > max || art.height > max) {
                    val k = max.toFloat() / maxOf(art.width, art.height)
                    Bitmap.createScaledBitmap(art, (art.width * k).toInt().coerceAtLeast(1), (art.height * k).toInt().coerceAtLeast(1), true)
                } else art
                val tmp = File(f.parentFile, f.name + ".tmp")
                tmp.outputStream().use { s.compress(Bitmap.CompressFormat.JPEG, 88, it) }
                tmp.renameTo(f)
                _version.value++
            }
        }
    }

    /** Blocking load – call from a background dispatcher. */
    fun load(title: String, artist: String): Bitmap? {
        val key = StatsStore.songKey(title, artist)
        memory.get(key)?.let { return it }
        val f = file(title, artist) ?: return null
        if (!f.exists()) return null
        return runCatching { BitmapFactory.decodeFile(f.path) }.getOrNull()?.also { memory.put(key, it) }
    }
}

package app.vynl.data

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The user's own moving background: one video or one GIF from the gallery, copied into the app.
 * The video can be trimmed to a part (start / end); it always plays muted.
 * Videos are big - they stay on this device and are not sent to the cloud or the TV.
 */
object VideoBg {
    /** Bigger files are refused (they would fill the phone). */
    const val MAX_BYTES = 300L * 1024 * 1024

    private var dir: File? = null
    private var sp: android.content.SharedPreferences? = null
    private val _version = MutableStateFlow(0)
    /** Changes when a video was chosen, removed or trimmed. */
    val version: StateFlow<Int> = _version.asStateFlow()

    fun init(context: Context) {
        dir = context.filesDir
        sp = context.getSharedPreferences("videobg", Context.MODE_PRIVATE)
        _version.value = if (has()) 1 else 0
    }

    private val videoFile get() = dir?.let { File(it, "bg_video.mp4") }
    private val gifFile get() = dir?.let { File(it, "bg_anim.gif") }

    fun has(): Boolean = file() != null
    /** The GIF or video file, null when there is none. */
    fun file(): File? = gifFile?.takeIf { it.exists() } ?: videoFile?.takeIf { it.exists() }
    val isGif: Boolean get() = gifFile?.exists() == true

    /** Length of the whole video in ms (0 for GIFs / unknown). */
    val durationMs: Long get() = sp?.getLong("dur", 0L) ?: 0L
    val startMs: Long get() = sp?.getLong("start", 0L) ?: 0L
    /** 0 = to the end. */
    val endMs: Long get() = sp?.getLong("end", 0L) ?: 0L

    fun setTrim(start: Long, end: Long) {
        val d = durationMs
        val s = start.coerceIn(0L, (d - 1000).coerceAtLeast(0L))
        val e = if (end <= 0L || (d > 0 && end >= d)) 0L else end.coerceAtLeast(s + 1000)
        sp?.edit()?.putLong("start", s)?.putLong("end", e)?.apply()
        bump()
    }

    fun remove() {
        videoFile?.delete(); gifFile?.delete()
        sp?.edit()?.clear()?.apply()
        bump()
    }

    private fun bump() { _version.value = _version.value + 1 }

    /** Result of an import, in plain words for a toast. */
    sealed class Result { data object Ok : Result(); data class Failed(val why: String) : Result() }

    /** Copies the picked video / GIF into the app (replaces the old one). */
    suspend fun import(context: Context, uri: Uri): Result = withContext(Dispatchers.IO) {
        val d = dir ?: return@withContext Result.Failed("Vinyla ist noch nicht bereit")
        val type = context.contentResolver.getType(uri) ?: ""
        val gif = type == "image/gif" || uri.toString().endsWith(".gif", true)
        if (!gif && !type.startsWith("video/") && type.isNotEmpty()) return@withContext Result.Failed("Das ist kein Video und kein GIF")
        val size = runCatching { context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } }.getOrNull() ?: -1L
        if (size > MAX_BYTES) return@withContext Result.Failed("Das Video ist zu groß (höchstens 300 MB) – nimm ein kürzeres")
        val tmp = File(d, "bg_import.tmp")
        val ok = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input -> tmp.outputStream().use { input.copyTo(it) } } != null
        }.getOrDefault(false)
        if (!ok || tmp.length() == 0L) { tmp.delete(); return@withContext Result.Failed("Konnte die Datei nicht lesen") }
        videoFile?.delete(); gifFile?.delete()
        val target = if (gif) gifFile!! else videoFile!!
        if (!tmp.renameTo(target)) { tmp.copyTo(target, overwrite = true); tmp.delete() }
        val dur = if (gif) 0L else runCatching {
            MediaMetadataRetriever().run {
                try { setDataSource(target.path); extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L } finally { release() }
            }
        }.getOrDefault(0L)
        sp?.edit()?.clear()?.putLong("dur", dur)?.apply()
        bump()
        Result.Ok
    }

    /** One picture from the video (or the GIF's first frame) for previews and the background colour. */
    fun still(maxSide: Int = 320): Bitmap? {
        val f = file() ?: return null
        val b = if (isGif) runCatching { android.graphics.BitmapFactory.decodeFile(f.path) }.getOrNull()
        else runCatching {
            MediaMetadataRetriever().run {
                try { setDataSource(f.path); getFrameAtTime(startMs * 1000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) } finally { release() }
            }
        }.getOrNull()
        b ?: return null
        val k = maxSide.toFloat() / maxOf(b.width, b.height)
        return if (k >= 1f) b else Bitmap.createScaledBitmap(b, (b.width * k).toInt().coerceAtLeast(1), (b.height * k).toInt().coerceAtLeast(1), true)
    }
}

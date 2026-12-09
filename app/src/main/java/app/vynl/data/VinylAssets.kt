package app.vynl.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/** Pictures and drawings for own records, kept inside the app (each change gets a new file name). */
object VinylAssets {
    private var dir: File? = null
    private val cache = HashMap<String, Bitmap>()

    fun init(context: Context) {
        dir = File(context.filesDir, "vinyl").apply { mkdirs() }
    }

    fun dir(): File? = dir

    fun load(name: String?): Bitmap? {
        if (name == null) return null
        cache[name]?.let { return it }
        val f = File(dir ?: return null, name)
        if (!f.exists()) return null
        return runCatching { BitmapFactory.decodeFile(f.absolutePath) }.getOrNull()?.also { cache[name] = it }
    }

    /** Stores a bitmap and returns its new name. */
    fun store(bmp: Bitmap, png: Boolean): String {
        val name = "${UUID.randomUUID()}.${if (png) "png" else "jpg"}"
        cache[name] = bmp
        dir?.let { d -> runCatching { File(d, name).outputStream().use { bmp.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 92, it) } } }
        return name
    }

    /** Copies a gallery picture (square-ish, max 1400 px) and returns its name. */
    fun importImage(context: Context, uri: Uri): String? = runCatching {
        val maxSide = 1400
        val bmp: Bitmap = if (Build.VERSION.SDK_INT >= 28) {
            val src = android.graphics.ImageDecoder.createSource(context.contentResolver, uri)
            android.graphics.ImageDecoder.decodeBitmap(src) { dec, info, _ ->
                val s = info.size
                val f = maxSide.toFloat() / max(s.width, s.height)
                if (f < 1f) dec.setTargetSize((s.width * f).roundToInt().coerceAtLeast(1), (s.height * f).roundToInt().coerceAtLeast(1))
                dec.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            context.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 2 }) }!!
        }
        store(bmp, png = false)
    }.getOrNull()
}

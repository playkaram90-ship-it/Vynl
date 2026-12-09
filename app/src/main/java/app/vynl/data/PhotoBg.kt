package app.vynl.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The user's own background photo (from the gallery). A copy is kept inside the app, so it still works
 * if the original is deleted. Can be blurred and darkened.
 */
object PhotoBg {
    private var file: File? = null
    private var cached: Bitmap? = null
    private val _version = MutableStateFlow(0)
    /** Changes whenever a new photo was chosen. */
    val version: StateFlow<Int> = _version.asStateFlow()

    fun init(context: Context) {
        file = File(context.filesDir, "background.jpg")
        _version.value = if (file?.exists() == true) 1 else 0
    }

    fun has(): Boolean = file?.exists() == true

    /** Copies the chosen picture (scaled down, upright) into the app. */
    fun save(context: Context, uri: Uri): Boolean = runCatching {
        val maxSide = 1920
        val bmp: Bitmap = if (Build.VERSION.SDK_INT >= 28) {
            val src = android.graphics.ImageDecoder.createSource(context.contentResolver, uri)
            android.graphics.ImageDecoder.decodeBitmap(src) { dec, info, _ ->
                val s = info.size
                val f = maxSide.toFloat() / max(s.width, s.height)
                if (f < 1f) dec.setTargetSize((s.width * f).roundToInt().coerceAtLeast(1), (s.height * f).roundToInt().coerceAtLeast(1))
                dec.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
            var sample = 1
            while (max(o.outWidth, o.outHeight) / (sample * 2) >= maxSide) sample *= 2
            context.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }!!
        }
        set(bmp)
        true
    }.getOrDefault(false)

    /** Use this bitmap as the photo (also for tests). */
    fun set(bmp: Bitmap) {
        file?.outputStream()?.use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        cached = bmp
        _version.value = _version.value + 1
    }

    private fun bitmap(): Bitmap? {
        cached?.let { return it }
        val f = file ?: return null
        if (!f.exists()) return null
        return runCatching { BitmapFactory.decodeFile(f.absolutePath) }.getOrNull()?.also { cached = it }
    }

    /** The photo's main colours, most prominent first. */
    fun palette(n: Int = 5): List<Int> = app.vynl.render.ColorUtil.palette(bitmap(), n)

    /** Average colour, for text contrast. */
    fun tone(): Int {
        val b = bitmap() ?: return 0xFF333333.toInt()
        val one = Bitmap.createScaledBitmap(b, 1, 1, true).getPixel(0, 0)
        val dim = Prefs.settings.value.photoDim
        return android.graphics.Color.rgb(
            (android.graphics.Color.red(one) * (1 - dim)).toInt(),
            (android.graphics.Color.green(one) * (1 - dim)).toInt(),
            (android.graphics.Color.blue(one) * (1 - dim)).toInt(),
        )
    }

    /** The photo filling [w]×[h] (cropped in the middle), blurred by [blur] 0..1 and darkened by [dim] 0..1. */
    fun render(w: Int, h: Int, blur: Float, dim: Float): Bitmap? {
        val src = bitmap() ?: return null
        if (w <= 0 || h <= 0) return null
        // the blurrier, the smaller we can work (much faster, and smoother)
        val work = if (blur < 0.02f) 1f else (1f - blur * 0.8f).coerceIn(0.2f, 1f)
        val ww = (w * work).roundToInt().coerceAtLeast(1)
        val wh = (h * work).roundToInt().coerceAtLeast(1)
        val out = Bitmap.createBitmap(ww, wh, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val scale = max(ww.toFloat() / src.width, wh.toFloat() / src.height)
        val sw = (ww / scale).roundToInt(); val sh = (wh / scale).roundToInt()
        val sx = (src.width - sw) / 2; val sy = (src.height - sh) / 2
        c.drawBitmap(src, Rect(sx, sy, sx + sw, sy + sh), Rect(0, 0, ww, wh), Paint(Paint.FILTER_BITMAP_FLAG))
        if (blur >= 0.02f) {
            val radius = (blur * max(ww, wh) / 45f).roundToInt().coerceAtLeast(1)
            boxBlur(out, radius)
        }
        if (dim > 0.01f) c.drawColor(android.graphics.Color.argb((dim * 255).roundToInt().coerceIn(0, 255), 0, 0, 0))
        return if (ww == w && wh == h) out else Bitmap.createScaledBitmap(out, w, h, true)
    }

    /** Three box blurs in a row look like a soft gaussian blur. */
    private fun boxBlur(b: Bitmap, r: Int) {
        val w = b.width; val h = b.height
        val px = IntArray(w * h); b.getPixels(px, 0, w, 0, 0, w, h)
        val tmp = IntArray(w * h)
        repeat(3) {
            pass(px, tmp, w, h, r, true)
            pass(tmp, px, w, h, r, false)
        }
        b.setPixels(px, 0, w, 0, 0, w, h)
    }

    private fun pass(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
        val len = if (horizontal) w else h
        val lines = if (horizontal) h else w
        val div = 2 * r + 1
        for (l in 0 until lines) {
            var rs = 0; var gs = 0; var bs = 0
            fun at(i: Int): Int { val k = i.coerceIn(0, len - 1); return if (horizontal) src[l * w + k] else src[k * w + l] }
            for (i in -r..r) { val p = at(i); rs += (p shr 16) and 0xFF; gs += (p shr 8) and 0xFF; bs += p and 0xFF }
            for (i in 0 until len) {
                val o = if (horizontal) l * w + i else i * w + l
                dst[o] = (0xFF shl 24) or ((rs / div) shl 16) or ((gs / div) shl 8) or (bs / div)
                val add = at(i + r + 1); val rem = at(i - r)
                rs += ((add shr 16) and 0xFF) - ((rem shr 16) and 0xFF)
                gs += ((add shr 8) and 0xFF) - ((rem shr 8) and 0xFF)
                bs += (add and 0xFF) - (rem and 0xFF)
            }
        }
    }
}

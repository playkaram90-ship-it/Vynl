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
 * The user's own background photos (up to 30, from the gallery). Copies are kept inside the app, so they still
 * work if the originals are deleted. One is shown at a time - blurred, darkened, zoomed and moved as you like.
 */
object PhotoBg {
    const val MAX = 30
    private var dir: File? = null
    private var sp: android.content.SharedPreferences? = null
    private val cache = HashMap<Int, Bitmap>()
    private val mem = HashMap<String, Float>() // frames when not initialised (tests)
    private var currentSlot = 0
    private val _version = MutableStateFlow(0)
    /** Changes whenever photos were added, removed, chosen or moved. */
    val version: StateFlow<Int> = _version.asStateFlow()

    fun init(context: Context) {
        dir = context.filesDir
        sp = context.getSharedPreferences("photobg", Context.MODE_PRIVATE)
        currentSlot = sp?.getInt("current", 0) ?: 0
        if (!fileOf(currentSlot).exists()) currentSlot = slots().firstOrNull() ?: 0
        _version.value = if (has()) 1 else 0
    }

    private fun fileOf(i: Int) = File(dir ?: File(System.getProperty("java.io.tmpdir") ?: "/tmp"), if (i == 0) "background.jpg" else "background_$i.jpg")

    /** Slots that hold a photo. */
    fun slots(): List<Int> = (0 until MAX).filter { cache.containsKey(it) || fileOf(it).exists() }
    fun count() = slots().size
    fun has(): Boolean = slots().isNotEmpty()
    val current: Int get() = currentSlot

    fun select(i: Int) {
        if (i !in slots()) return
        currentSlot = i; sp?.edit()?.putInt("current", i)?.apply(); trim(); bump()
    }

    /** Another of your photos than the current one (for a new song or "Überrasch mich"). */
    fun selectRandom(r: kotlin.random.Random = kotlin.random.Random) {
        val others = slots().filter { it != currentSlot }
        if (others.isNotEmpty()) select(others[r.nextInt(others.size)])
    }

    fun remove(i: Int) {
        cache.remove(i); small.remove(i); fileOf(i).delete()
        sp?.edit()?.remove("z$i")?.remove("x$i")?.remove("y$i")?.apply()
        if (i == currentSlot) currentSlot = slots().firstOrNull() ?: 0
        sp?.edit()?.putInt("current", currentSlot)?.apply()
        bump()
    }

    private fun bump() { _version.value = _version.value + 1 }

    /** File name of each filled slot (used by the cloud sync). */
    fun files(): Map<Int, File> = slots().associateWith { fileOf(it) }
    fun fileFor(i: Int): File = fileOf(i)
    fun prefs(): android.content.SharedPreferences? = sp

    /** Forget everything held in memory and read the photos again (after the sync replaced the files). */
    fun reloadFromDisk() {
        cache.clear(); small.clear()
        currentSlot = sp?.getInt("current", 0) ?: 0
        if (!fileOf(currentSlot).exists()) currentSlot = slots().firstOrNull() ?: 0
        bump()
    }

    // zoom (1..4) and position (-1..1 each way) of a photo
    private fun getF(k: String, d: Float) = sp?.getFloat(k, d) ?: mem[k] ?: d
    fun zoom(i: Int = currentSlot) = getF("z$i", 1f)
    fun offX(i: Int = currentSlot) = getF("x$i", 0f)
    fun offY(i: Int = currentSlot) = getF("y$i", 0f)
    fun setFrame(zoom: Float, x: Float, y: Float, i: Int = currentSlot) {
        val z = zoom.coerceIn(1f, 4f); val xx = x.coerceIn(-1f, 1f); val yy = y.coerceIn(-1f, 1f)
        sp?.edit()?.putFloat("z$i", z)?.putFloat("x$i", xx)?.putFloat("y$i", yy)?.apply()
        if (sp == null) { mem["z$i"] = z; mem["x$i"] = xx; mem["y$i"] = yy }
        bump()
    }

    /** Copies the chosen picture (scaled down, upright) into a free place (or over the current one when all 6 are full). */
    /** Adds one picture from the gallery (blocking - prefer [importAll]). */
    fun save(context: Context, uri: Uri): Boolean = decode(context, uri)?.let { add(it); true } ?: false

    /**
     * Adds several pictures from the gallery at once. Reading and saving happens in the background, so the
     * screen never freezes; each picture is first copied, then decoded (with a second way to decode if the
     * first one fails). Returns how many were added.
     */
    suspend fun importAll(context: Context, uris: List<Uri>): Int {
        var n = 0
        for (u in uris) {
            if (count() >= MAX) break
            val bmp = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { decode(context, u) } ?: continue
            val i = (0 until MAX).firstOrNull { it !in slots() } ?: break
            val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { fileOf(i).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) } }.isSuccess
            }
            if (!ok) continue
            register(i, bmp)
            n++
        }
        return n
    }

    private fun decode(context: Context, uri: Uri): Bitmap? {
        val maxSide = 1920
        val tmp = File(context.cacheDir, "import_${System.nanoTime()}.tmp")
        try {
            // copy first: some gallery apps hand out a stream that can only be read once
            val copied = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input -> tmp.outputStream().use { input.copyTo(it) } } != null
            }.getOrDefault(false)
            if (!copied || tmp.length() == 0L) return null
            if (Build.VERSION.SDK_INT >= 28) {
                runCatching {
                    android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(tmp)) { dec, info, _ ->
                        val sz = info.size
                        val f = maxSide.toFloat() / max(sz.width, sz.height)
                        if (f < 1f) dec.setTargetSize((sz.width * f).roundToInt().coerceAtLeast(1), (sz.height * f).roundToInt().coerceAtLeast(1))
                        dec.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
                    }
                }.getOrNull()?.let { return it }
            }
            // second way: sampled BitmapFactory + turning the photo as the camera stored it
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(tmp.absolutePath, o)
            if (o.outWidth <= 0) return null
            var sample = 1
            while (max(o.outWidth, o.outHeight) / (sample * 2) >= maxSide) sample *= 2
            val raw = runCatching { BitmapFactory.decodeFile(tmp.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample }) }.getOrNull() ?: return null
            val deg = runCatching {
                when (android.media.ExifInterface(tmp.absolutePath).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) {
                    android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            }.getOrDefault(0f)
            if (deg == 0f) return raw
            val m = android.graphics.Matrix().apply { postRotate(deg) }
            return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
        } finally {
            tmp.delete()
        }
    }

    /** Adds this bitmap as a new photo and shows it (also for tests). */
    fun add(bmp: Bitmap) {
        val i = (0 until MAX).firstOrNull { it !in slots() } ?: currentSlot
        runCatching { fileOf(i).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) } }
        register(i, bmp)
    }

    /** TV: the place for the photo that comes from the phone (the last of the 30). */
    const val PHONE_SLOT = MAX - 1

    /** Key of the phone photo the TV holds (to ask for it only when it is new). */
    fun phoneKey(): String? = sp?.getString("phoneKey", null)

    /** TV: shows the phone's background photo - [jpeg] only when it is new, otherwise the one kept from last time. */
    fun fromPhone(jpeg: ByteArray?, key: String, zoom: Float, x: Float, y: Float) {
        if (jpeg != null) {
            val bmp = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size) ?: return
            runCatching { fileOf(PHONE_SLOT).writeBytes(jpeg) }
            register(PHONE_SLOT, bmp)
            sp?.edit()?.putString("phoneKey", key)?.apply()
        } else if (PHONE_SLOT in slots()) select(PHONE_SLOT)
        else return
        setFrame(zoom, x, y, PHONE_SLOT)
    }

    /** A saved picture becomes the shown one. */
    private fun register(i: Int, bmp: Bitmap) {
        small.remove(i)
        currentSlot = i
        cache[i] = bmp
        trim()
        sp?.edit()?.remove("z$i")?.remove("x$i")?.remove("y$i")?.apply()
        mem.remove("z$i"); mem.remove("x$i"); mem.remove("y$i")
        currentSlot = i; sp?.edit()?.putInt("current", i)?.apply()
        bump()
    }

    /** Replaces the current photo (tests). */
    fun set(bmp: Bitmap) {
        runCatching { fileOf(currentSlot).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) } }
        cache[currentSlot] = bmp
        small.remove(currentSlot)
        bump()
    }

    private fun bitmap(i: Int = currentSlot): Bitmap? {
        cache[i]?.let { return it }
        val f = fileOf(i)
        if (!f.exists()) return null
        val b = runCatching { BitmapFactory.decodeFile(f.absolutePath) }.getOrNull() ?: return null
        // with up to 30 photos only the one on screen stays in memory at full size
        if (i == currentSlot) { cache[i] = b; trim() }
        return b
    }

    private fun trim() { cache.keys.filter { it != currentSlot }.forEach { cache.remove(it) } }

    private val small = HashMap<Int, Bitmap>()

    /** A small copy of a photo for previews and colours (cheap, kept for all photos). */
    private fun smallOf(i: Int): Bitmap? {
        small[i]?.let { return it }
        val full = cache[i]
        val b = if (full != null) {
            val f = 360f / max(full.width, full.height)
            if (f >= 1f) full else Bitmap.createScaledBitmap(full, (full.width * f).roundToInt().coerceAtLeast(1), (full.height * f).roundToInt().coerceAtLeast(1), true)
        } else {
            val file = fileOf(i)
            if (!file.exists()) return null
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, o)
            var sample = 1
            while (max(o.outWidth, o.outHeight) / (sample * 2) >= 360) sample *= 2
            runCatching { BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample }) }.getOrNull() ?: return null
        }
        small[i] = b
        return b
    }

    /** Small preview of one photo. */
    fun thumb(i: Int, w: Int, h: Int): Bitmap? = render(w, h, 0f, 0f, i, smallOf(i))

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

    /** The photo filling [w]×[h] (zoomed and moved as set), blurred by [blur] 0..1 and darkened by [dim] 0..1. */
    fun render(w: Int, h: Int, blur: Float, dim: Float, slot: Int = currentSlot, from: Bitmap? = null): Bitmap? {
        val src = from ?: bitmap(slot) ?: return null
        if (w <= 0 || h <= 0) return null
        // the blurrier, the smaller we can work (much faster, and smoother)
        val work = if (blur < 0.02f) 1f else (1f - blur * 0.8f).coerceIn(0.2f, 1f)
        val ww = (w * work).roundToInt().coerceAtLeast(1)
        val wh = (h * work).roundToInt().coerceAtLeast(1)
        val out = Bitmap.createBitmap(ww, wh, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val z = zoom(slot)
        val scale = max(ww.toFloat() / src.width, wh.toFloat() / src.height) * z
        val sw = (ww / scale).roundToInt().coerceIn(1, src.width); val sh = (wh / scale).roundToInt().coerceIn(1, src.height)
        val sx = ((src.width - sw) / 2f * (1f + offX(slot))).roundToInt().coerceIn(0, src.width - sw)
        val sy = ((src.height - sh) / 2f * (1f + offY(slot))).roundToInt().coerceIn(0, src.height - sh)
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

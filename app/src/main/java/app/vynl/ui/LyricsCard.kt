package app.vynl.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import app.vynl.R
import app.vynl.data.LyricsFont
import app.vynl.data.VinylDesign
import app.vynl.render.ColorUtil
import app.vynl.render.VinylRenderer
import java.io.File
import android.graphics.Color as AColor

/**
 * Lyrics as a picture to send to friends (like the lyrics cards of Spotify / YouTube Music):
 * 1 to 7 chosen lines in a 9:16 story format, with the song's cover colours, a font and a look.
 * Drawn with plain Android canvas, so the preview in the editor is exactly the shared picture.
 */
object LyricsCard {
    const val MAX_LINES = 7

    enum class Look(val label: String) { CARD("Karte"), POSTER("Poster"), RECORD("Platte") }
    enum class Backdrop(val label: String) { COVER("Cover"), GRADIENT("Verlauf"), BLUR("Unscharf"), DARK("Dunkel"), LIGHT("Hell"), CUSTOM("Farbe") }
    enum class Ink(val label: String) { AUTO("Auto"), WHITE("Weiß"), BLACK("Schwarz"), COVER("Cover"), CUSTOM("Farbe") }

    data class Spec(
        val lines: List<String>,
        val title: String,
        val artist: String,
        val look: Look = Look.CARD,
        val bg: Backdrop = Backdrop.COVER,
        val bgColor: Int = 0xFF3B2A5C.toInt(),
        val ink: Ink = Ink.AUTO,
        val inkColor: Int = 0xFFFFD36E.toInt(),
        val font: LyricsFont = LyricsFont.MODERN,
        val center: Boolean = false,
        val size: Float = 1f,
        val showSong: Boolean = true,
    )

    /** Background colours offered next to the cover colours. */
    val SWATCHES = listOf(0xFF3B2A5C, 0xFF0F3D3E, 0xFF7A1F2B, 0xFF1D3557, 0xFFE76F51, 0xFFF4D35E, 0xFF2A9D8F, 0xFFEADCF8).map { it.toInt() }
    val INKS = listOf(0xFFFFD36E, 0xFFFF8FAB, 0xFF8BE9FD, 0xFFB9F18C, 0xFFFFFFFF, 0xFF141414).map { it.toInt() }

    /** Colours taken from the cover once per song: the card colour, a second one for the gradient, a bright one. */
    data class Colors(val main: Int, val second: Int, val bright: Int)

    fun colorsOf(art: Bitmap?): Colors {
        val pal = ColorUtil.palette(art, 5)
        val vivid = pal.filter { ColorUtil.saturation(it) > 0.2f }
        val base = vivid.firstOrNull() ?: ColorUtil.dominant(art, 0xFF3B2A5C.toInt())
        val other = vivid.drop(1).firstOrNull { hueGap(it, base) > 25f } ?: shiftHue(base, 38f)
        return Colors(cardTone(base), cardTone(other, 0.36f), ColorUtil.brightest(art))
    }

    /** Spotify-like card colour: clearly coloured, dark enough for white text. */
    private fun cardTone(c: Int, v: Float = 0.46f): Int {
        val h = FloatArray(3); AColor.colorToHSV(c, h)
        if (h[1] < 0.12f) { h[2] = 0.24f; return AColor.HSVToColor(h) }
        h[1] = h[1].coerceIn(0.45f, 0.8f); h[2] = v
        return AColor.HSVToColor(h)
    }

    private fun hueGap(a: Int, b: Int): Float {
        val x = FloatArray(3).also { AColor.colorToHSV(a, it) }[0]
        val y = FloatArray(3).also { AColor.colorToHSV(b, it) }[0]
        val d = kotlin.math.abs(x - y); return minOf(d, 360f - d)
    }

    // ---------------------------------------------------------------- fonts

    private class Faces(val latin: Typeface, val arabic: Typeface, val latinScale: Float, val arabicScale: Float)

    private fun res(context: Context, id: Int, fallback: Typeface): Typeface =
        runCatching { ResourcesCompat.getFont(context, id) }.getOrNull() ?: fallback

    private fun faces(context: Context, f: LyricsFont): Faces {
        val serif = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        val sans = Typeface.create("sans-serif-black", Typeface.NORMAL)
        val sansB = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        return when (f) {
            LyricsFont.CLASSIC -> Faces(serif, serif, 1f, 1.08f)
            LyricsFont.MODERN -> Faces(sans, sansB, 1f, 1.08f)
            LyricsFont.POSTER -> Faces(res(context, R.font.anton, sans), res(context, R.font.lalezar, sansB), 1.12f, 1.12f)
            LyricsFont.ELEGANT -> Faces(res(context, R.font.dm_serif_display, serif), res(context, R.font.amiri_bold, serif), 1.06f, 1.1f)
            LyricsFont.HAND -> Faces(res(context, R.font.pacifico, serif), res(context, R.font.aref_ruqaa_bold, serif), 0.92f, 1.15f)
            LyricsFont.MARKER -> Faces(res(context, R.font.permanent_marker, sans), res(context, R.font.rakkas, sansB), 1f, 1.08f)
        }
    }

    // ---------------------------------------------------------------- drawing

    /** Draws the card [w] pixels wide (9:16). 1080 for sharing, smaller for the live preview. */
    fun render(context: Context, spec: Spec, art: Bitmap?, design: VinylDesign?, w: Int, colors: Colors = colorsOf(art)): Bitmap {
        val h = w * 16 / 9
        val s = w / 1080f
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val faces = faces(context, spec.font)
        val full = RectF(0f, 0f, w.toFloat(), h.toFloat())

        when (spec.look) {
            Look.CARD -> {
                // blurred cover behind, the card itself carries the chosen background
                if (art != null) drawBlur(c, art, full, 0.5f) else c.drawColor(ColorUtil.darkTint(colors.main, 0.16f))
                val glassCard = spec.bg == Backdrop.BLUR
                val light = !glassCard && isLightBg(spec, colors, art)
                val ink = inkColor(spec, light, colors)
                val padX = 70 * s
                val cardW = w - 2 * 84 * s
                val textW = (cardW - 2 * padX).toInt()
                val headH = if (spec.showSong) 128 * s + 52 * s else 0f
                val footH = 40 * s + 34 * s
                var size = 64 * s * spec.size
                var blocks = lyricBlocks(spec, faces, size, textW, ink)
                while (blocks.sumOf { it.height }.toFloat() + gaps(blocks, size) + headH + footH + 2 * padX > h * 0.86f && size > 26 * s) {
                    size *= 0.92f; blocks = lyricBlocks(spec, faces, size, textW, ink)
                }
                val cardH = blocks.sumOf { it.height } + gaps(blocks, size) + headH + footH + 2 * padX
                val card = RectF((w - cardW) / 2f, (h - cardH) / 2f, (w + cardW) / 2f, (h + cardH) / 2f)
                val r = 52 * s
                p.color = 0x00000000; p.setShadowLayer(48 * s, 0f, 18 * s, 0x66000000)
                p.color = AColor.BLACK; c.drawRoundRect(card, r, r, p); p.clearShadowLayer()
                c.save(); val path = android.graphics.Path().apply { addRoundRect(card, r, r, android.graphics.Path.Direction.CW) }; c.clipPath(path)
                if (glassCard) {
                    if (art != null) drawBlur(c, art, full, 0.32f)
                    p.color = AColor.argb(46, 255, 255, 255); c.drawRect(card, p)
                } else paintBg(c, card, spec, colors, art)
                c.restore()
                if (glassCard) { p.style = Paint.Style.STROKE; p.strokeWidth = 2 * s; p.color = AColor.argb(80, 255, 255, 255); c.drawRoundRect(card, r, r, p); p.style = Paint.Style.FILL }
                var y = card.top + padX
                if (spec.showSong) { songRow(c, art, spec, card.left + padX, y, card.width() - 2 * padX, 128 * s, ink, s, false); y += headH }
                y = drawBlocks(c, blocks, card.left + padX, y, size)
                mark(c, if (spec.center) card.centerX() else card.left + padX, card.bottom - padX + 4 * s, 30 * s, ink, if (spec.center) Paint.Align.CENTER else Paint.Align.LEFT)
            }
            Look.POSTER -> {
                paintBg(c, full, spec, colors, art)
                val light = isLightBg(spec, colors, art)
                val ink = inkColor(spec, light, colors)
                mark(c, w / 2f, 150 * s, 30 * s, ink, Paint.Align.CENTER)
                val textW = (w - 2 * 96 * s).toInt()
                val top = 250 * s
                val bottom = if (spec.showSong) h - 330 * s else h - 200 * s
                var size = 86 * s * spec.size
                var blocks = lyricBlocks(spec, faces, size, textW, ink)
                while (blocks.sumOf { it.height } + gaps(blocks, size) > bottom - top && size > 28 * s) {
                    size *= 0.92f; blocks = lyricBlocks(spec, faces, size, textW, ink)
                }
                val total = blocks.sumOf { it.height } + gaps(blocks, size)
                drawBlocks(c, blocks, 96 * s, top + (bottom - top - total) / 2f, size)
                if (spec.showSong) songRow(c, art, spec, 96 * s, h - 250 * s, w - 192 * s, 132 * s, ink, s, spec.center)
            }
            Look.RECORD -> {
                paintBg(c, full, spec, colors, art)
                val light = isLightBg(spec, colors, art)
                val ink = inkColor(spec, light, colors)
                val r = 470 * s
                val cx = w / 2f; val cy = 400 * s
                if (design != null) {
                    val disc = runCatching { VinylRenderer.renderDisc((2 * r).toInt().coerceAtLeast(64), design, art, spec.title, spec.artist) }.getOrNull()
                    if (disc != null) {
                        p.setShadowLayer(40 * s, 0f, 20 * s, 0x77000000); p.color = AColor.BLACK
                        c.drawCircle(cx, cy, r * 0.985f, p); p.clearShadowLayer()
                        c.drawBitmap(disc, null, RectF(cx - r, cy - r, cx + r, cy + r), p)
                    }
                } else if (art != null) {
                    p.shader = BitmapShader(art, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                        setLocalMatrix(Matrix().apply { setRectToRect(RectF(0f, 0f, art.width.toFloat(), art.height.toFloat()), RectF(cx - r, cy - r, cx + r, cy + r), Matrix.ScaleToFit.CENTER) })
                    }
                    c.drawCircle(cx, cy, r, p); p.shader = null
                }
                val textW = (w - 2 * 96 * s).toInt()
                val top = cy + r + 70 * s
                val bottom = if (spec.showSong) h - 250 * s else h - 150 * s
                var size = 66 * s * spec.size
                var blocks = lyricBlocks(spec, faces, size, textW, ink)
                while (blocks.sumOf { it.height } + gaps(blocks, size) > bottom - top && size > 24 * s) {
                    size *= 0.92f; blocks = lyricBlocks(spec, faces, size, textW, ink)
                }
                val total = blocks.sumOf { it.height } + gaps(blocks, size)
                drawBlocks(c, blocks, 96 * s, top + (bottom - top - total) / 2f, size)
                if (spec.showSong) {
                    val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textSize = 40 * s; textAlign = Paint.Align.CENTER }
                    c.drawText(fit(spec.title, tp, w - 200 * s), w / 2f, h - 170 * s, tp)
                    tp.typeface = Typeface.DEFAULT; tp.textSize = 33 * s; tp.color = withAlpha(ink, 0.72f)
                    c.drawText(fit(spec.artist, tp, w - 200 * s), w / 2f, h - 120 * s, tp)
                }
                mark(c, w / 2f, h - 50 * s, 26 * s, ink, Paint.Align.CENTER)
            }
        }
        return bmp
    }

    private fun gaps(blocks: List<StaticLayout>, size: Float) = (blocks.size - 1).coerceAtLeast(0) * size * 0.22f

    private fun lyricBlocks(spec: Spec, f: Faces, size: Float, width: Int, ink: Int): List<StaticLayout> =
        spec.lines.map { raw ->
            val text = raw.ifBlank { "♪" }
            val rtl = isRtl(text)
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink
                typeface = if (rtl) f.arabic else f.latin
                textSize = size * (if (rtl) f.arabicScale else f.latinScale)
            }
            StaticLayout.Builder.obtain(text, 0, text.length, tp, width.coerceAtLeast(10))
                .setAlignment(if (spec.center) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_LTR)
                .setLineSpacing(0f, 1.06f)
                .setIncludePad(true)
                .build()
        }

    private fun drawBlocks(c: Canvas, blocks: List<StaticLayout>, x: Float, y0: Float, size: Float): Float {
        var y = y0
        blocks.forEach { b ->
            c.save(); c.translate(x, y); b.draw(c); c.restore()
            y += b.height + size * 0.22f
        }
        return y
    }

    /** Small cover + title and artist. */
    private fun songRow(c: Canvas, art: Bitmap?, spec: Spec, x: Float, y: Float, width: Float, cover: Float, ink: Int, s: Float, center: Boolean) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textSize = 40 * s }
        val ap = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(ink, 0.72f); typeface = Typeface.DEFAULT; textSize = 33 * s }
        val coverX = if (center) x + (width - cover) / 2f else x
        val box = RectF(coverX, y, coverX + cover, y + cover)
        if (art != null) {
            c.save()
            c.clipPath(android.graphics.Path().apply { addRoundRect(box, 18 * s, 18 * s, android.graphics.Path.Direction.CW) })
            c.drawBitmap(art, null, box, p)
            c.restore()
        } else {
            p.color = withAlpha(ink, 0.16f); c.drawRoundRect(box, 18 * s, 18 * s, p)
            p.color = withAlpha(ink, 0.6f); c.drawCircle(box.centerX(), box.centerY(), cover * 0.3f, p)
        }
        if (center) {
            tp.textAlign = Paint.Align.CENTER; ap.textAlign = Paint.Align.CENTER
            c.drawText(fit(spec.title, tp, width), x + width / 2f, y + cover + 58 * s, tp)
            c.drawText(fit(spec.artist, ap, width), x + width / 2f, y + cover + 104 * s, ap)
        } else {
            val tx = x + cover + 34 * s
            val room = width - cover - 34 * s
            c.drawText(fit(spec.title, tp, room), tx, y + cover / 2f - 6 * s, tp)
            c.drawText(fit(spec.artist, ap, room), tx, y + cover / 2f + 40 * s, ap)
        }
    }

    /** The little Vinyla sign: a tiny record and the name. */
    private fun mark(c: Canvas, x: Float, baseline: Float, size: Float, ink: Int, align: Paint.Align) {
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(ink, 0.62f); typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = size; letterSpacing = 0.18f
        }
        val label = "VINYLA"
        val tw = tp.measureText(label)
        val d = size * 0.95f
        val total = d + size * 0.4f + tw
        val left = when (align) { Paint.Align.CENTER -> x - total / 2f; Paint.Align.RIGHT -> x - total; else -> x }
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(ink, 0.62f) }
        val cy = baseline - size * 0.36f
        c.drawCircle(left + d / 2f, cy, d / 2f, p)
        p.color = withAlpha(ink, 0.25f); c.drawCircle(left + d / 2f, cy, d * 0.18f, p)
        tp.textAlign = Paint.Align.LEFT
        c.drawText(label, left + d + size * 0.4f, baseline, tp)
    }

    private fun paintBg(c: Canvas, r: RectF, spec: Spec, colors: Colors, art: Bitmap?) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        when (spec.bg) {
            Backdrop.COVER -> { p.color = colors.main; c.drawRect(r, p) }
            Backdrop.GRADIENT -> {
                p.shader = LinearGradient(r.left, r.top, r.right, r.bottom, colors.main, colors.second, Shader.TileMode.CLAMP)
                c.drawRect(r, p)
            }
            Backdrop.BLUR -> if (art != null) drawBlur(c, art, r, 0.42f) else { p.color = ColorUtil.darkTint(colors.main, 0.2f); c.drawRect(r, p) }
            Backdrop.DARK -> { p.color = 0xFF121216.toInt(); c.drawRect(r, p) }
            Backdrop.LIGHT -> { p.color = 0xFFF5F1EA.toInt(); c.drawRect(r, p) }
            Backdrop.CUSTOM -> { p.color = spec.bgColor; c.drawRect(r, p) }
        }
    }

    private fun isLightBg(spec: Spec, colors: Colors, art: Bitmap?): Boolean = when (spec.bg) {
        Backdrop.COVER -> ColorUtil.isLight(colors.main)
        Backdrop.GRADIENT -> ColorUtil.isLight(colors.main) && ColorUtil.isLight(colors.second)
        Backdrop.BLUR, Backdrop.DARK -> false
        Backdrop.LIGHT -> true
        Backdrop.CUSTOM -> ColorUtil.isLight(spec.bgColor)
    }

    private fun inkColor(spec: Spec, lightBg: Boolean, colors: Colors): Int = when (spec.ink) {
        Ink.AUTO -> if (lightBg) 0xFF161616.toInt() else AColor.WHITE
        Ink.WHITE -> AColor.WHITE
        Ink.BLACK -> 0xFF161616.toInt()
        Ink.COVER -> if (lightBg) ColorUtil.darkTint(colors.bright, 0.32f) else colors.bright
        Ink.CUSTOM -> spec.inkColor
    }

    /** The cover, very blurred and darkened, filling [r] (cropped to fit). */
    private fun drawBlur(c: Canvas, art: Bitmap, r: RectF, dim: Float) {
        val sw = 18
        val sh = (sw * r.height() / r.width()).toInt().coerceIn(8, 64)
        val small = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888)
        val aspect = r.width() / r.height()
        val src = if (art.width.toFloat() / art.height > aspect) {
            val cw = (art.height * aspect).toInt(); Rect((art.width - cw) / 2, 0, (art.width + cw) / 2, art.height)
        } else {
            val ch = (art.width / aspect).toInt(); Rect(0, (art.height - ch) / 2, art.width, (art.height + ch) / 2)
        }
        Canvas(small).drawBitmap(art, src, Rect(0, 0, sw, sh), Paint(Paint.FILTER_BITMAP_FLAG))
        boxBlur(small, 2); boxBlur(small, 2)
        c.drawBitmap(small, null, r, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        c.drawRect(r, Paint().apply { color = AColor.argb((dim * 255).toInt(), 0, 0, 0) })
    }

    private fun boxBlur(b: Bitmap, rad: Int) {
        val w = b.width; val h = b.height
        val px = IntArray(w * h); b.getPixels(px, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            var r = 0; var g = 0; var bl = 0; var n = 0
            for (dy in -rad..rad) for (dx in -rad..rad) {
                val xx = (x + dx).coerceIn(0, w - 1); val yy = (y + dy).coerceIn(0, h - 1)
                val c = px[yy * w + xx]; r += AColor.red(c); g += AColor.green(c); bl += AColor.blue(c); n++
            }
            out[y * w + x] = AColor.rgb(r / n, g / n, bl / n)
        }
        b.setPixels(out, 0, w, 0, 0, w, h)
    }

    private fun withAlpha(c: Int, a: Float) = AColor.argb((a * 255).toInt(), AColor.red(c), AColor.green(c), AColor.blue(c))

    private fun fit(text: String, p: Paint, max: Float): String {
        if (p.measureText(text) <= max) return text
        var t = text
        while (t.isNotEmpty() && p.measureText("$t…") > max) t = t.dropLast(1)
        return "$t…"
    }

    // ---------------------------------------------------------------- sending

    private fun file(context: Context, bmp: Bitmap): File {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        return File(dir, "vinyla_lyrics.png").also { f -> f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }

    /** Opens the share sheet (WhatsApp, Instagram, …) with the finished 1080 x 1920 picture. */
    suspend fun share(context: Context, spec: Spec, art: Bitmap?, design: VinylDesign?) {
        val f = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { file(context, render(context, spec, art, design, 1080)) }
        val uri = FileProvider.getUriForFile(context, context.packageName + ".share", f)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "${spec.title} – ${spec.artist}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Lyrics teilen"))
    }

    /** Saves the picture into the gallery (folder Pictures/Vinyla). Android 10 and newer need no permission for that. */
    fun saveToGallery(context: Context, spec: Spec, art: Bitmap?, design: VinylDesign?): Boolean {
        if (Build.VERSION.SDK_INT < 29) return false
        val bmp = render(context, spec, art, design, 1080)
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "Vinyla-Lyrics-${System.currentTimeMillis()}.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Vinyla")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val r = context.contentResolver
            val uri = r.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            r.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            values.clear(); values.put(MediaStore.Images.Media.IS_PENDING, 0)
            r.update(uri, values, null, null)
            true
        }.getOrDefault(false)
    }

    // ---------------------------------------------------------------- remembered style

    private const val PREFS = "lyricscard"

    /** The last used look, so the next card starts the same way. */
    fun lastStyle(context: Context, base: Spec): Spec {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        fun <E : Enum<E>> pick(values: Array<E>, key: String, def: E) = values.firstOrNull { it.name == sp.getString(key, null) } ?: def
        return base.copy(
            look = pick(Look.values(), "look", base.look),
            bg = pick(Backdrop.values(), "bg", base.bg),
            bgColor = sp.getInt("bgColor", base.bgColor),
            ink = pick(Ink.values(), "ink", base.ink),
            inkColor = sp.getInt("inkColor", base.inkColor),
            font = pick(LyricsFont.values(), "font", base.font),
            center = sp.getBoolean("center", base.center),
            size = sp.getFloat("size", base.size),
            showSong = sp.getBoolean("song", base.showSong),
        )
    }

    fun rememberStyle(context: Context, s: Spec) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("look", s.look.name).putString("bg", s.bg.name).putInt("bgColor", s.bgColor)
            .putString("ink", s.ink.name).putInt("inkColor", s.inkColor).putString("font", s.font.name)
            .putBoolean("center", s.center).putFloat("size", s.size).putBoolean("song", s.showSong).apply()
    }
}

package app.vynl.render

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import app.vynl.data.BgMode
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Painted backgrounds for the deco view. Everything is drawn in code (no stock images); the colourful ones
 * take their colours from the album cover, so every song gets its own backdrop.
 */
object Backdrops {

    /** Representative colour: used for text contrast, widgets and the share card. */
    fun tone(mode: BgMode, art: Bitmap?): Int {
        val pal = ColorUtil.palette(art, 3)
        val dom = pal.firstOrNull() ?: 0xFF8A8A8A.toInt()
        return when (mode) {
            BgMode.GRADIENT -> ColorUtil.darkTint(dom, 0.3f)
            BgMode.AURORA -> 0xFF0B0E1A.toInt()
            BgMode.SPOTLIGHT -> ColorUtil.darkTint(dom, 0.12f)
            BgMode.STARS -> 0xFF0A1024.toInt()
            BgMode.WOOD -> 0xFF5A3A22.toInt()
            BgMode.CONCRETE -> 0xFFB3B0AB.toInt()
            BgMode.LINEN -> 0xFFE9E2D6.toInt()
            BgMode.MARBLE -> 0xFFF1EFEC.toInt()
            else -> dom
        }
    }

    /** Renders a textured backdrop. [w] × [h] should be modest (it is scaled up smoothly). */
    fun render(mode: BgMode, w: Int, h: Int, art: Bitmap?): Bitmap? {
        if (!mode.textured || w <= 0 || h <= 0) return null
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val pal = ColorUtil.palette(art, 5).ifEmpty { listOf(0xFF6C5CE7.toInt(), 0xFF00B894.toInt(), 0xFFE17055.toInt()) }
        val vivid = pal.sortedByDescending { ColorUtil.saturation(it) }
        val fw = w.toFloat(); val fh = h.toFloat()
        val rnd = Random(pal.first())
        when (mode) {
            BgMode.GRADIENT -> {
                val a = ColorUtil.darkTint(vivid[0], 0.42f)
                val bb = ColorUtil.darkTint(vivid.getOrElse(1) { vivid[0] }, 0.18f)
                p.shader = LinearGradient(0f, 0f, fw, fh, a, bb, Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, fw, fh, p)
                p.shader = RadialGradient(fw * 0.25f, fh * 0.2f, max(fw, fh) * 0.7f, 0x33FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, fw, fh, p)
                vignette(c, p, fw, fh, 0x66)
            }
            BgMode.AURORA -> {
                c.drawColor(0xFF0B0E1A.toInt())
                repeat(6) { i ->
                    val col = vivid[i % vivid.size]
                    val x = fw * (0.1f + rnd.nextFloat() * 0.8f)
                    val y = fh * (0.1f + rnd.nextFloat() * 0.8f)
                    val r = max(fw, fh) * (0.3f + rnd.nextFloat() * 0.3f)
                    p.shader = RadialGradient(x, y, r, withAlpha(lift(col), 0.55f), withAlpha(col, 0f), Shader.TileMode.CLAMP)
                    c.drawCircle(x, y, r, p)
                }
                // soft ribbons of light
                p.shader = null
                p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND
                p.maskFilter = BlurMaskFilter(fh * 0.05f, BlurMaskFilter.Blur.NORMAL)
                repeat(3) { i ->
                    p.strokeWidth = fh * (0.05f + 0.04f * i)
                    p.color = withAlpha(lift(vivid[i % vivid.size]), 0.35f)
                    val path = Path()
                    val y0 = fh * (0.25f + 0.2f * i); val amp = fh * 0.12f; val ph = rnd.nextFloat() * 6f
                    var x = -fw * 0.1f
                    path.moveTo(x, y0)
                    while (x < fw * 1.1f) { x += fw / 40f; path.lineTo(x, y0 + sin(x / fw * 6f + ph) * amp) }
                    c.drawPath(path, p)
                }
                p.maskFilter = null; p.style = Paint.Style.FILL
                vignette(c, p, fw, fh, 0x88)
            }
            BgMode.SPOTLIGHT -> {
                c.drawColor(ColorUtil.darkTint(vivid[0], 0.08f))
                p.shader = RadialGradient(fw * 0.5f, -fh * 0.1f, fh * 1.1f, withAlpha(ColorUtil.pastel(vivid[0]), 0.45f), 0x00000000, Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, fw, fh, p)
                // light on the floor
                c.save(); c.scale(1f, 0.25f, fw / 2, fh * 0.9f)
                p.shader = RadialGradient(fw / 2, fh * 0.9f, fw * 0.45f, withAlpha(ColorUtil.pastel(vivid[0]), 0.35f), 0x00000000, Shader.TileMode.CLAMP)
                c.drawCircle(fw / 2, fh * 0.9f, fw * 0.45f, p)
                c.restore()
                vignette(c, p, fw, fh, 0xAA)
            }
            BgMode.STARS -> {
                p.shader = LinearGradient(0f, 0f, 0f, fh, 0xFF141B3A.toInt(), 0xFF04060E.toInt(), Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, fw, fh, p)
                // faint nebula in the cover colour
                p.shader = RadialGradient(fw * 0.7f, fh * 0.35f, fw * 0.5f, withAlpha(vivid[0], 0.22f), 0x00000000, Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, fw, fh, p)
                p.shader = null
                val sr = Random(42)
                repeat((w * h / 900).coerceIn(150, 1500)) {
                    val big = sr.nextFloat() < 0.04f
                    p.color = withAlpha(if (sr.nextFloat() < 0.2f) 0xFFCFE0FF.toInt() else Color.WHITE, 0.3f + sr.nextFloat() * 0.7f)
                    val x = sr.nextFloat() * fw; val y = sr.nextFloat() * fh
                    c.drawCircle(x, y, if (big) 1.6f + sr.nextFloat() * 1.4f else 0.4f + sr.nextFloat() * 0.8f, p)
                    if (big) {
                        p.shader = RadialGradient(x, y, 9f, 0x55FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
                        c.drawCircle(x, y, 9f, p); p.shader = null
                    }
                }
            }
            BgMode.WOOD -> {
                val planks = 6
                val ph = fh / planks
                val sr = Random(9)
                for (i in 0 until planks) {
                    val base = listOf(0xFF6B4428, 0xFF5E3B22, 0xFF73492B, 0xFF654025)[i % 4].toInt()
                    p.shader = LinearGradient(0f, i * ph, 0f, (i + 1) * ph, mixC(base, Color.WHITE, 0.06f), base, Shader.TileMode.CLAMP)
                    c.drawRect(0f, i * ph, fw, (i + 1) * ph, p)
                    p.shader = null
                    p.style = Paint.Style.STROKE
                    repeat(28) {
                        p.strokeWidth = 0.6f + sr.nextFloat() * 1.6f
                        p.color = if (sr.nextBoolean()) 0x22000000 else 0x14FFD9A8
                        val y0 = i * ph + sr.nextFloat() * ph
                        val amp = ph * 0.04f; val freq = 2f + sr.nextFloat() * 4f; val phase = sr.nextFloat() * 6f
                        val path = Path(); path.moveTo(0f, y0)
                        var x = 0f
                        while (x <= fw) { x += fw / 60f; path.lineTo(x, y0 + sin(x / fw * freq + phase) * amp) }
                        c.drawPath(path, p)
                    }
                    // a knot now and then
                    if (sr.nextFloat() < 0.6f) {
                        p.strokeWidth = 1.2f; p.color = 0x30000000
                        val kx = sr.nextFloat() * fw; val ky = i * ph + ph * (0.3f + sr.nextFloat() * 0.4f)
                        for (k in 1..4) c.drawOval(kx - k * 6f, ky - k * 2.5f, kx + k * 6f, ky + k * 2.5f, p)
                    }
                    p.style = Paint.Style.FILL
                    p.color = 0x66000000; c.drawRect(0f, (i + 1) * ph - 1.5f, fw, (i + 1) * ph + 0.5f, p)
                }
                vignette(c, p, fw, fh, 0x77)
            }
            BgMode.CONCRETE -> {
                c.drawColor(0xFFB3B0AB.toInt())
                noise(c, p, fw, fh, 0.9f, 0x22000000, 0x22FFFFFF)
                val sr = Random(3)
                p.maskFilter = BlurMaskFilter(fw * 0.06f, BlurMaskFilter.Blur.NORMAL)
                repeat(14) {
                    p.color = if (sr.nextBoolean()) 0x14000000 else 0x18FFFFFF
                    c.drawCircle(sr.nextFloat() * fw, sr.nextFloat() * fh, fw * (0.05f + sr.nextFloat() * 0.12f), p)
                }
                p.maskFilter = null
                vignette(c, p, fw, fh, 0x44)
            }
            BgMode.LINEN -> {
                c.drawColor(0xFFE9E2D6.toInt())
                val sr = Random(5)
                p.strokeWidth = 1f
                var y = 0f
                while (y < fh) { p.color = withAlpha(if (sr.nextBoolean()) 0xFF8C7A5E.toInt() else Color.WHITE, 0.05f + sr.nextFloat() * 0.08f); c.drawLine(0f, y, fw, y, p); y += 2f }
                var x = 0f
                while (x < fw) { p.color = withAlpha(if (sr.nextBoolean()) 0xFF8C7A5E.toInt() else Color.WHITE, 0.04f + sr.nextFloat() * 0.07f); c.drawLine(x, 0f, x, fh, p); x += 2f }
                noise(c, p, fw, fh, 0.25f, 0x14000000, 0x10FFFFFF)
                vignette(c, p, fw, fh, 0x30)
            }
            BgMode.MARBLE -> {
                c.drawColor(0xFFF2F0EC.toInt())
                val sr = Random(12)
                p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND
                repeat(9) { i ->
                    val path = Path()
                    var x = sr.nextFloat() * fw; var y = -fh * 0.05f
                    path.moveTo(x, y)
                    val dir = if (sr.nextBoolean()) 1f else -1f
                    while (y < fh * 1.05f) { x += (sr.nextFloat() - 0.5f + 0.35f * dir) * fw * 0.06f; y += fh * 0.04f; path.lineTo(x, y) }
                    val thick = i % 3 == 0
                    p.strokeWidth = if (thick) min(fw, fh) * 0.012f else 1.2f
                    p.color = if (thick) 0x26707070 else 0x40808080
                    p.maskFilter = BlurMaskFilter(if (thick) 6f else 1.2f, BlurMaskFilter.Blur.NORMAL)
                    c.drawPath(path, p)
                }
                // one thin golden vein
                p.maskFilter = null; p.strokeWidth = 1.4f; p.color = 0x66C9A45C
                val gp = Path(); var gx = fw * 0.2f; var gy = 0f; gp.moveTo(gx, gy)
                while (gy < fh) { gx += (sr.nextFloat() - 0.3f) * fw * 0.05f; gy += fh * 0.05f; gp.lineTo(gx, gy) }
                c.drawPath(gp, p)
                p.style = Paint.Style.FILL
                vignette(c, p, fw, fh, 0x22)
            }
            else -> {}
        }
        return b
    }

    private fun vignette(c: Canvas, p: Paint, w: Float, h: Float, alpha: Int) {
        p.shader = RadialGradient(w / 2, h / 2, max(w, h) * 0.75f, intArrayOf(0x00000000, 0x00000000, Color.argb(alpha, 0, 0, 0)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p)
        p.shader = null
    }

    private fun noise(c: Canvas, p: Paint, w: Float, h: Float, density: Float, dark: Int, light: Int) {
        val sr = Random(77)
        val n = (w * h / 6f * density).toInt().coerceAtMost(120_000)
        val pts = FloatArray(n * 2) { if (it % 2 == 0) sr.nextFloat() * w else sr.nextFloat() * h }
        p.strokeWidth = 1.2f
        p.color = dark; c.drawPoints(pts, 0, n, p)
        val pts2 = FloatArray(n) { if (it % 2 == 0) sr.nextFloat() * w else sr.nextFloat() * h }
        p.color = light; c.drawPoints(pts2, p)
    }

    private fun withAlpha(c: Int, a: Float) = Color.argb((a * 255).toInt().coerceIn(0, 255), Color.red(c), Color.green(c), Color.blue(c))

    /** Brighter, more saturated version for glowing light. */
    private fun lift(c: Int): Int {
        val hsv = FloatArray(3); Color.colorToHSV(c, hsv)
        hsv[1] = (hsv[1] * 1.1f).coerceIn(0.35f, 0.9f); hsv[2] = hsv[2].coerceAtLeast(0.85f)
        return Color.HSVToColor(hsv)
    }

    private fun mixC(a: Int, b: Int, t: Float) = Color.rgb(
        (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt(),
    )
}

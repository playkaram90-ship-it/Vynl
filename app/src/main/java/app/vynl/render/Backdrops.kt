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
            BgMode.VELVET -> ColorUtil.darkTint(dom, 0.22f)
            BgMode.NEON -> 0xFF0D0A14.toInt()
            BgMode.SUNSET -> 0xFF5A2A4A.toInt()
            BgMode.RAIN -> 0xFF1A2230.toInt()
            BgMode.WINTER -> 0xFF5D7088.toInt()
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
            BgMode.VELVET -> {
                val base = ColorUtil.darkTint(vivid[0], 0.26f)
                val n = 48
                val cols = IntArray(n) { i ->
                    val t = i / (n - 1f)
                    val f = (sin(t * 23f) * 0.5f + sin(t * 9f + 1.3f) * 0.35f + sin(t * 51f) * 0.15f + 1f) / 2f
                    mixC(ColorUtil.darkTint(vivid[0], 0.1f), lift(base).let { mixC(base, it, 0.35f) }, f.coerceIn(0f, 1f))
                }
                p.shader = LinearGradient(0f, 0f, fw, fh * 0.15f, cols, null, Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, fw, fh, p)
                // soft light from above, fine pile
                p.shader = LinearGradient(0f, 0f, 0f, fh, intArrayOf(0x30FFFFFF, 0x00FFFFFF, 0x40000000), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, fw, fh, p)
                p.shader = null
                noise(c, p, fw, fh, 0.5f, 0x12000000, 0x0CFFFFFF)
                vignette(c, p, fw, fh, 0x99)
            }
            BgMode.NEON -> {
                c.drawColor(0xFF0D0A14.toInt())
                // dark brick wall
                val bh = fh / 14f; val bw = bh * 2.6f
                p.style = Paint.Style.STROKE; p.strokeWidth = max(1f, bh * 0.08f); p.color = 0xFF050308.toInt()
                var row = 0; var y = 0f
                while (y < fh) {
                    c.drawLine(0f, y, fw, y, p)
                    var x = if (row % 2 == 0) 0f else bw / 2
                    while (x < fw) { c.drawLine(x, y, x, y + bh, p); x += bw }
                    y += bh; row++
                }
                p.style = Paint.Style.FILL
                noise(c, p, fw, fh, 0.4f, 0x18000000, 0x0AFFFFFF)
                val a = lift(vivid[0]); val b2 = lift(vivid.getOrElse(1) { 0xFF00E5FF.toInt() }).let { if (kotlin.math.abs(hue(it) - hue(a)) < 40f) 0xFF22E6FF.toInt() else it }
                fun tube(path: Path, col: Int, wdt: Float) {
                    p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND
                    p.maskFilter = BlurMaskFilter(wdt * 6f, BlurMaskFilter.Blur.NORMAL); p.strokeWidth = wdt * 5f; p.color = withAlpha(col, 0.45f); c.drawPath(path, p)
                    p.maskFilter = BlurMaskFilter(wdt * 1.6f, BlurMaskFilter.Blur.NORMAL); p.strokeWidth = wdt * 2f; p.color = withAlpha(col, 0.9f); c.drawPath(path, p)
                    p.maskFilter = null; p.strokeWidth = wdt * 0.7f; p.color = mixC(col, Color.WHITE, 0.7f); c.drawPath(path, p)
                    p.style = Paint.Style.FILL
                }
                val tw = min(fw, fh) * 0.012f
                // a big neon ring and a wave line
                tube(Path().apply { addCircle(fw * 0.8f, fh * 0.3f, min(fw, fh) * 0.16f, Path.Direction.CW) }, a, tw)
                tube(Path().apply {
                    moveTo(fw * 0.06f, fh * 0.84f)
                    var x = fw * 0.06f
                    while (x < fw * 0.5f) { x += fw / 80f; lineTo(x, fh * 0.84f + sin((x / fw) * 40f) * fh * 0.025f) }
                }, b2, tw)
                tube(Path().apply { moveTo(fw * 0.7f, fh * 0.9f); lineTo(fw * 0.92f, fh * 0.9f) }, b2, tw * 0.8f)
                // glow on the wall below
                p.shader = RadialGradient(fw * 0.8f, fh * 0.3f, min(fw, fh) * 0.5f, withAlpha(a, 0.22f), 0x00000000, Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, fw, fh, p); p.shader = null
                vignette(c, p, fw, fh, 0x99)
            }
            BgMode.SUNSET -> {
                val tint = vivid[0]
                val top = mixC(0xFF2B1F5C.toInt(), ColorUtil.darkTint(tint, 0.3f), 0.3f)
                val mid = mixC(0xFFE0457B.toInt(), lift(tint), 0.25f)
                val low = 0xFFFFA64D.toInt()
                val horizon = fh * 0.64f
                p.shader = LinearGradient(0f, 0f, 0f, horizon, intArrayOf(top, mid, low), floatArrayOf(0f, 0.65f, 1f), Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, fw, horizon, p)
                // sun with glow
                val sr0 = min(fw, fh) * 0.12f
                p.shader = RadialGradient(fw * 0.5f, horizon, sr0 * 4f, 0x88FFD27A.toInt(), 0x00FFD27A, Shader.TileMode.CLAMP)
                c.drawCircle(fw * 0.5f, horizon, sr0 * 4f, p)
                p.shader = LinearGradient(0f, horizon - sr0, 0f, horizon, 0xFFFFF1B8.toInt(), 0xFFFF9C4A.toInt(), Shader.TileMode.CLAMP)
                c.drawCircle(fw * 0.5f, horizon, sr0, p)
                // sea with sparkles
                p.shader = LinearGradient(0f, horizon, 0f, fh, intArrayOf(mixC(mid, 0xFF3A1D4A.toInt(), 0.5f), 0xFF1C1030.toInt()), null, Shader.TileMode.CLAMP)
                c.drawRect(0f, horizon, fw, fh, p); p.shader = null
                val sr = Random(21)
                repeat(70) {
                    val yy = horizon + (fh - horizon) * sr.nextFloat().let { it * it }
                    val spread = sr0 * (0.6f + (yy - horizon) / (fh - horizon) * 2.5f)
                    val x = fw * 0.5f + (sr.nextFloat() - 0.5f) * 2f * spread
                    p.color = withAlpha(0xFFFFD9A0.toInt(), 0.25f + sr.nextFloat() * 0.4f)
                    val lw = sr0 * (0.1f + sr.nextFloat() * 0.5f)
                    c.drawRect(x - lw, yy, x + lw, yy + max(1f, fh * 0.003f), p)
                }
                // a few soft clouds
                p.maskFilter = BlurMaskFilter(fh * 0.03f, BlurMaskFilter.Blur.NORMAL)
                repeat(5) {
                    p.color = withAlpha(mixC(mid, Color.WHITE, 0.2f), 0.25f)
                    val cy = fh * (0.12f + sr.nextFloat() * 0.35f); val cx = sr.nextFloat() * fw
                    c.drawOval(cx - fw * 0.18f, cy - fh * 0.02f, cx + fw * 0.18f, cy + fh * 0.02f, p)
                }
                p.maskFilter = null
                vignette(c, p, fw, fh, 0x55)
            }
            BgMode.RAIN -> {
                // a rainy night behind wet glass: city lights out of focus
                p.shader = LinearGradient(0f, 0f, 0f, fh, intArrayOf(0xFF1E2A3C.toInt(), 0xFF141B26.toInt(), 0xFF0C1016.toInt()), null, Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, fw, fh, p); p.shader = null
                val sr = Random(31)
                val lights = listOf(0xFFFFC46B.toInt(), 0xFFFF8A5C.toInt(), 0xFFFFE6A8.toInt(), lift(vivid[0]), lift(vivid.getOrElse(1) { vivid[0] }))
                repeat(46) {
                    val x = sr.nextFloat() * fw; val y = fh * (0.35f + sr.nextFloat() * 0.6f)
                    val r = min(fw, fh) * (0.02f + sr.nextFloat() * 0.06f)
                    val col = lights[sr.nextInt(lights.size)]
                    p.shader = RadialGradient(x, y, r, intArrayOf(withAlpha(col, 0.55f), withAlpha(col, 0.35f), withAlpha(col, 0f)), floatArrayOf(0f, 0.7f, 1f), Shader.TileMode.CLAMP)
                    c.drawCircle(x, y, r, p)
                }
                p.shader = null
                // misty glass
                p.color = 0x1AB0C4DE; c.drawRect(0f, 0f, fw, fh, p)
                beads(c, p, fw, fh, Random(8), (fw * fh / 900f).toInt().coerceIn(150, 1200), 0.9f)
                vignette(c, p, fw, fh, 0x88)
            }
            BgMode.WINTER -> {
                // snowy evening outside a frosted window
                p.shader = LinearGradient(0f, 0f, 0f, fh, intArrayOf(0xFF3E5574.toInt(), 0xFF7F95B0.toInt(), 0xFFC9D6E4.toInt()), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, fw, fh, p); p.shader = null
                val sr = Random(44)
                // blurry fir trees
                p.maskFilter = BlurMaskFilter(min(fw, fh) * 0.012f, BlurMaskFilter.Blur.NORMAL)
                repeat(16) {
                    val x = sr.nextFloat() * fw; val base = fh * (0.78f + sr.nextFloat() * 0.12f); val th = fh * (0.18f + sr.nextFloat() * 0.25f)
                    p.color = withAlpha(0xFF22344A.toInt(), 0.55f + sr.nextFloat() * 0.3f)
                    c.drawPath(Path().apply { moveTo(x, base - th); lineTo(x - th * 0.32f, base); lineTo(x + th * 0.32f, base); close() }, p)
                }
                // warm windows far away
                repeat(9) {
                    p.color = withAlpha(0xFFFFC978.toInt(), 0.5f)
                    val x = sr.nextFloat() * fw; val y = fh * (0.7f + sr.nextFloat() * 0.1f)
                    c.drawCircle(x, y, min(fw, fh) * 0.012f, p)
                }
                p.maskFilter = null
                // snow on the ground
                p.shader = LinearGradient(0f, fh * 0.86f, 0f, fh, 0xFFDCE6F0.toInt(), 0xFFF4F8FC.toInt(), Shader.TileMode.CLAMP)
                c.drawRect(0f, fh * 0.86f, fw, fh, p); p.shader = null
                // frost creeping in from the edges
                frost(c, p, fw, fh, Random(5))
                beads(c, p, fw, fh, Random(9), (fw * fh / 1600f).toInt().coerceIn(80, 600), 0.7f)
            }
            else -> {}
        }
        return b
    }

    /** Small water beads sitting on glass. */
    private fun beads(c: Canvas, p: Paint, w: Float, h: Float, r: Random, n: Int, strength: Float) {
        val unit = min(w, h) / 400f
        repeat(n) {
            val x = r.nextFloat() * w; val y = r.nextFloat() * h
            val rr = unit * (0.5f + r.nextFloat().let { it * it } * 2.6f)
            p.color = withAlpha(Color.BLACK, 0.22f * strength); c.drawCircle(x, y + rr * 0.15f, rr, p)
            p.color = withAlpha(Color.WHITE, 0.18f * strength); c.drawCircle(x, y, rr * 0.85f, p)
            p.color = withAlpha(Color.WHITE, 0.7f * strength); c.drawCircle(x - rr * 0.3f, y - rr * 0.35f, rr * 0.25f, p)
        }
    }

    /** Ice crystals growing from the corners and edges of a window pane. */
    private fun frost(c: Canvas, p: Paint, w: Float, h: Float, r: Random) {
        val m = min(w, h)
        listOf(0f to 0f, w to 0f, 0f to h, w to h).forEach { (cx, cy) ->
            p.shader = RadialGradient(cx, cy, m * 0.55f, intArrayOf(0xCCF2F7FF.toInt(), 0x66E6EEF8, 0x00E6EEF8), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, m * 0.55f, p)
        }
        p.shader = LinearGradient(0f, h, 0f, h * 0.75f, 0x88F2F7FF.toInt(), 0x00F2F7FF, Shader.TileMode.CLAMP)
        c.drawRect(0f, h * 0.75f, w, h, p); p.shader = null
        // fern-like crystals
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND
        fun fern(x: Float, y: Float, ang: Float, len: Float, depth: Int) {
            if (depth == 0 || len < 2f) return
            val ex = x + kotlin.math.cos(ang) * len; val ey = y + sin(ang) * len
            p.strokeWidth = max(0.6f, len * 0.05f); p.color = withAlpha(Color.WHITE, 0.25f + 0.1f * depth)
            c.drawLine(x, y, ex, ey, p)
            val steps = 4
            for (i in 1..steps) {
                val t = i / (steps + 1f)
                val bx = x + (ex - x) * t; val by = y + (ey - y) * t
                fern(bx, by, ang + 0.9f + (r.nextFloat() - 0.5f) * 0.3f, len * 0.4f, depth - 1)
                fern(bx, by, ang - 0.9f + (r.nextFloat() - 0.5f) * 0.3f, len * 0.4f, depth - 1)
            }
        }
        repeat(14) {
            val corner = r.nextInt(4)
            val cx = if (corner % 2 == 0) 0f else w; val cy = if (corner < 2) 0f else h
            val base = Math.atan2((h / 2 - cy).toDouble(), (w / 2 - cx).toDouble()).toFloat()
            fern(cx + (r.nextFloat() - 0.5f) * m * 0.2f, cy + (r.nextFloat() - 0.5f) * m * 0.2f, base + (r.nextFloat() - 0.5f) * 1.3f, m * (0.12f + r.nextFloat() * 0.14f), 3)
        }
        p.style = Paint.Style.FILL
    }

    private fun hue(c: Int): Float { val hsv = FloatArray(3); Color.colorToHSV(c, hsv); return hsv[0] }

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

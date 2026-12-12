package app.vynl.render

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import app.vynl.data.CoverFrame
import app.vynl.data.LabelMode
import app.vynl.data.TonearmStyle
import app.vynl.data.VinylDesign
import app.vynl.data.VinylStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

object VinylRenderer {
    const val LABEL_RATIO = 0.36f
    const val BIG_LABEL_RATIO = 0.56f

    /** Renders the (unrotated) record. Rotate this bitmap to animate it. */
    fun renderDisc(size: Int, designIn: VinylDesign, art: Bitmap?, labelTitle: String? = null, labelArtist: String? = null): Bitmap {
        val design = resolve(designIn, art)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val r = size / 2f
        val cx = r
        val cy = r
        val labelR = r * if (design.labelMode == LabelMode.BIG_COVER) BIG_LABEL_RATIO else LABEL_RATIO
        val rnd = Random(design.seed)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        c.save()
        c.clipPath(Path().apply { addCircle(cx, cy, r, Path.Direction.CW) })

        val alpha = if (design.style.usesOpacity) design.opacity.coerceIn(0.35f, 1f) else 1f
        fun fillBase(color: Int) {
            p.reset(); p.isAntiAlias = true
            p.color = withAlpha(color, alpha)
            c.drawCircle(cx, cy, r, p)
        }

        when (design.style) {
            VinylStyle.CLASSIC -> fillBase(design.baseColor)
            VinylStyle.AUTO, VinylStyle.AUTO_SPLATTER, VinylStyle.AUTO_SOLID, VinylStyle.AUTO_SPLIT, VinylStyle.AUTO_GALAXY,
            VinylStyle.AUTO_FLORAL, VinylStyle.AUTO_SMOKE -> fillBase(design.baseColor)
            VinylStyle.COLOR -> {
                fillBase(design.baseColor)
                // soft depth so translucent colours look like pressed vinyl
                p.reset(); p.isAntiAlias = true
                p.shader = RadialGradient(cx, cy, r, intArrayOf(0x00000000, 0x00000000, 0x33000000), floatArrayOf(0f, 0.7f, 1f), Shader.TileMode.CLAMP)
                c.drawCircle(cx, cy, r, p)
            }
            VinylStyle.SPLATTER -> {
                fillBase(design.baseColor)
                p.reset(); p.isAntiAlias = true
                repeat(64) { i ->
                    val col = if (i % 2 == 0) design.accent1 else design.accent2
                    val ang = i * 2.39996f + rnd.nextFloat() * 0.6f
                    val dist = sqrt(0.18f + rnd.nextFloat() * 0.82f) * r
                    val x = cx + cos(ang) * dist
                    val y = cy + sin(ang) * dist
                    val br = r * (0.012f + rnd.nextFloat() * rnd.nextFloat() * 0.07f)
                    p.color = withAlpha(col, 0.7f + rnd.nextFloat() * 0.3f)
                    c.drawCircle(x, y, br, p)
                    // droplets flying away from the blob
                    repeat(rnd.nextInt(2, 7)) {
                        val a2 = rnd.nextFloat() * 2f * PI.toFloat()
                        val d2 = br * (1.2f + rnd.nextFloat() * 2.2f)
                        c.drawCircle(x + cos(a2) * d2, y + sin(a2) * d2, br * (0.08f + rnd.nextFloat() * 0.25f), p)
                    }
                }
            }
            VinylStyle.MARBLE -> {
                fillBase(design.baseColor)
                p.reset(); p.isAntiAlias = true
                p.style = Paint.Style.STROKE
                p.strokeCap = Paint.Cap.ROUND
                p.maskFilter = BlurMaskFilter(r * 0.035f, BlurMaskFilter.Blur.NORMAL)
                repeat(26) { i ->
                    val path = Path()
                    val base = r * (0.2f + rnd.nextFloat() * 0.85f)
                    val waves = rnd.nextInt(2, 6)
                    val amp = r * (0.03f + rnd.nextFloat() * 0.12f)
                    val phase = rnd.nextFloat() * 6.28f
                    val start = rnd.nextFloat() * 360f
                    val sweep = 120f + rnd.nextFloat() * 240f
                    var first = true
                    var deg = start
                    while (deg <= start + sweep) {
                        val t = Math.toRadians(deg.toDouble()).toFloat()
                        val rr = base + sin(t * waves + phase) * amp
                        val x = cx + cos(t) * rr
                        val y = cy + sin(t) * rr
                        if (first) { path.moveTo(x, y); first = false } else path.lineTo(x, y)
                        deg += 3f
                    }
                    p.strokeWidth = r * (0.03f + rnd.nextFloat() * 0.11f)
                    p.color = withAlpha(if (i % 3 == 0) design.accent2 else design.accent1, 0.22f + rnd.nextFloat() * 0.4f)
                    c.drawPath(path, p)
                }
                p.maskFilter = null
            }
            VinylStyle.SPLIT -> {
                val oval = RectF(cx - r, cy - r, cx + r, cy + r)
                p.reset(); p.isAntiAlias = true
                p.color = withAlpha(design.baseColor, alpha)
                c.drawArc(oval, 100f, 180f, true, p)
                p.color = withAlpha(design.accent1, alpha)
                c.drawArc(oval, 280f, 180f, true, p)
                // thin seam where the two colours meet
                p.color = withAlpha(design.accent2, 0.9f)
                p.strokeWidth = r * 0.03f
                p.style = Paint.Style.STROKE
                val a = Math.toRadians(100.0)
                c.drawLine(cx + cos(a).toFloat() * r, cy + sin(a).toFloat() * r, cx - cos(a).toFloat() * r, cy - sin(a).toFloat() * r, p)
            }
            VinylStyle.GALAXY -> {
                fillBase(design.baseColor)
                p.reset(); p.isAntiAlias = true
                p.shader = SweepGradient(cx, cy,
                    intArrayOf(withAlpha(design.accent1, 0.7f), 0x00000000, withAlpha(design.accent2, 0.7f), 0x00000000, withAlpha(design.accent1, 0.7f)),
                    null)
                c.drawCircle(cx, cy, r, p)
                p.shader = RadialGradient(cx, cy, r, intArrayOf(withAlpha(design.baseColor, 0.9f), 0x00000000, withAlpha(design.baseColor, 0.6f)),
                    floatArrayOf(0.3f, 0.65f, 1f), Shader.TileMode.CLAMP)
                c.drawCircle(cx, cy, r, p)
                p.shader = null
                repeat(140) {
                    val ang = rnd.nextFloat() * 2f * PI.toFloat()
                    val dist = sqrt(rnd.nextFloat()) * r
                    p.color = Color.argb((80 + rnd.nextInt(175)), 255, 255, 255)
                    c.drawCircle(cx + cos(ang) * dist, cy + sin(ang) * dist, r * (0.002f + rnd.nextFloat() * 0.006f), p)
                }
            }
            VinylStyle.FLORAL -> {
                fillBase(design.baseColor)
                p.reset(); p.isAntiAlias = true
                p.shader = RadialGradient(cx, cy, r, intArrayOf(0x00000000, 0x00000000, 0x30000000), floatArrayOf(0f, 0.75f, 1f), Shader.TileMode.CLAMP)
                c.drawCircle(cx, cy, r, p)
                p.shader = null
            }
            VinylStyle.SMOKE -> {
                // smoked translucent vinyl: the cover glows through, blurred and darkened
                if (art != null) {
                    val tiny = Bitmap.createScaledBitmap(art, 10, 10, true)
                    val soft = Bitmap.createScaledBitmap(Bitmap.createScaledBitmap(tiny, 40, 40, true), size, size, true)
                    p.reset(); p.isAntiAlias = true; p.isFilterBitmap = true
                    c.drawBitmap(soft, 0f, 0f, p)
                }
                p.reset(); p.isAntiAlias = true
                p.color = withAlpha(design.baseColor, design.opacity.coerceIn(0.35f, 0.95f))
                c.drawCircle(cx, cy, r, p)
                // smoky swirls
                p.style = Paint.Style.STROKE
                p.strokeCap = Paint.Cap.ROUND
                p.maskFilter = BlurMaskFilter(r * 0.05f, BlurMaskFilter.Blur.NORMAL)
                // marbled smoke: wide soft bands in the accent colours, thin bright wisps on top
                repeat(26) {
                    val path = Path()
                    val base = r * (0.3f + rnd.nextFloat() * 0.66f)
                    val a0 = rnd.nextFloat() * 6.283f
                    val len = 18 + rnd.nextInt(22)
                    val wob = 2f + rnd.nextFloat() * 3f
                    val ph = rnd.nextFloat() * 6f
                    for (k in 0..len) {
                        val a = a0 + k * 0.11f
                        val rr2 = base + sin(a * wob + ph) * r * (0.05f + 0.05f * (it % 3))
                        val x = cx + cos(a) * rr2
                        val y = cy + sin(a) * rr2
                        if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    when (it % 4) {
                        0 -> { p.strokeWidth = r * (0.10f + rnd.nextFloat() * 0.1f); p.color = withAlpha(design.accent1, 0.45f); p.maskFilter = BlurMaskFilter(r * 0.07f, BlurMaskFilter.Blur.NORMAL) }
                        1 -> { p.strokeWidth = r * (0.08f + rnd.nextFloat() * 0.08f); p.color = withAlpha(design.accent2, 0.4f); p.maskFilter = BlurMaskFilter(r * 0.06f, BlurMaskFilter.Blur.NORMAL) }
                        2 -> { p.strokeWidth = r * (0.05f + rnd.nextFloat() * 0.06f); p.color = 0x44000000; p.maskFilter = BlurMaskFilter(r * 0.05f, BlurMaskFilter.Blur.NORMAL) }
                        else -> { p.strokeWidth = r * (0.008f + rnd.nextFloat() * 0.014f); p.color = 0x55FFFFFF; p.maskFilter = BlurMaskFilter(r * 0.012f, BlurMaskFilter.Blur.NORMAL) }
                    }
                    c.drawPath(path, p)
                }
                p.maskFilter = null
                p.style = Paint.Style.FILL
            }
            VinylStyle.CLEAR -> {
                // see-through glass: only a light tint, bright rim and soft reflections
                p.reset(); p.isAntiAlias = true
                p.color = withAlpha(design.baseColor, design.opacity.coerceIn(0.1f, 0.6f))
                c.drawCircle(cx, cy, r, p)
                p.shader = RadialGradient(cx, cy, r, intArrayOf(0x00FFFFFF, 0x00FFFFFF, 0x30FFFFFF, 0x66FFFFFF), floatArrayOf(0f, 0.72f, 0.94f, 1f), Shader.TileMode.CLAMP)
                c.drawCircle(cx, cy, r, p)
                p.shader = LinearGradient(cx - r, cy - r, cx + r, cy + r, intArrayOf(0x40FFFFFF, 0x00FFFFFF, 0x00FFFFFF, 0x22FFFFFF), floatArrayOf(0f, 0.35f, 0.7f, 1f), Shader.TileMode.CLAMP)
                c.drawCircle(cx, cy, r, p)
                p.shader = null
            }
            VinylStyle.FROSTED -> {
                // frosted glass: milky, a fine frost grain, a little cover colour glowing through
                if (art != null) {
                    val tiny = Bitmap.createScaledBitmap(art, 6, 6, true)
                    val soft = Bitmap.createScaledBitmap(Bitmap.createScaledBitmap(tiny, 24, 24, true), size, size, true)
                    p.reset(); p.isAntiAlias = true; p.isFilterBitmap = true; p.alpha = 90
                    c.drawBitmap(soft, 0f, 0f, p)
                }
                p.reset(); p.isAntiAlias = true
                p.color = withAlpha(design.baseColor, design.opacity.coerceIn(0.3f, 0.85f))
                c.drawCircle(cx, cy, r, p)
                p.shader = RadialGradient(cx, cy, r, intArrayOf(0x00FFFFFF, 0x10FFFFFF, 0x55FFFFFF), floatArrayOf(0f, 0.8f, 1f), Shader.TileMode.CLAMP)
                c.drawCircle(cx, cy, r, p)
                p.shader = null
                repeat((size * size / 260).coerceAtMost(9000)) {
                    val ang = rnd.nextFloat() * 6.2832f
                    val rad = r * sqrt(rnd.nextFloat())
                    p.color = if (rnd.nextBoolean()) 0x26FFFFFF else 0x14000000
                    c.drawCircle(cx + cos(ang) * rad, cy + sin(ang) * rad, maxOf(0.6f, r / 420f), p)
                }
            }
            VinylStyle.METAL -> {
                // polished metal: light and dark bands around the centre glint while it turns
                val base = design.baseColor
                val light = mix(base, 0xFFFFFFFF.toInt(), 0.55f)
                val dark = mix(base, 0xFF000000.toInt(), 0.45f)
                p.reset(); p.isAntiAlias = true
                p.shader = SweepGradient(cx, cy, intArrayOf(light, base, dark, base, light, base, dark, base, light), null)
                c.drawCircle(cx, cy, r, p)
                // brushed look: many very fine rings
                p.shader = null; p.style = Paint.Style.STROKE; p.strokeWidth = maxOf(0.6f, r / 500f)
                var rr0 = r * 0.2f
                while (rr0 < r) { p.color = if (rnd.nextBoolean()) 0x12FFFFFF else 0x10000000; c.drawCircle(cx, cy, rr0, p); rr0 += r / 160f }
                p.style = Paint.Style.FILL
            }
            VinylStyle.CD -> {
                // a shiny old CD: silver, rainbow shimmer, clear plastic ring around the middle
                p.reset(); p.isAntiAlias = true
                p.shader = SweepGradient(cx, cy, intArrayOf(0xFFE9ECF0.toInt(), 0xFFB9BEC6.toInt(), 0xFFF4F6F8.toInt(), 0xFFAEB4BD.toInt(), 0xFFE9ECF0.toInt()), null)
                c.drawCircle(cx, cy, r, p)
                p.shader = SweepGradient(cx, cy,
                    intArrayOf(0x00FFFFFF, 0xCCFF4FC8.toInt(), 0xCC3FB5FF.toInt(), 0xCC5CFF9E.toInt(), 0xCCFFE84F.toInt(), 0x00FFFFFF,
                        0xCCFF4FC8.toInt(), 0xCC3FB5FF.toInt(), 0xCC5CFF9E.toInt(), 0xCCFFE84F.toInt(), 0x00FFFFFF), null)
                p.xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                c.drawCircle(cx, cy, r, p)
                p.xfermode = null; p.shader = null
                p.color = 0x66D9E2EA
                c.drawCircle(cx, cy, labelR * 1.22f, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.006f; p.color = 0x55FFFFFF
                c.drawCircle(cx, cy, labelR * 1.22f, p); c.drawCircle(cx, cy, r * 0.985f, p)
                p.style = Paint.Style.FILL
            }
            VinylStyle.PICTURE -> {
                if (art != null) {
                    drawCenterCrop(c, art, RectF(0f, 0f, size.toFloat(), size.toFloat()), p)
                } else {
                    p.reset(); p.isAntiAlias = true
                    p.shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), design.accent1, design.accent2, Shader.TileMode.CLAMP)
                    c.drawCircle(cx, cy, r, p)
                    p.shader = null
                }
                p.reset(); p.isAntiAlias = true
                p.color = 0x22000000
                c.drawCircle(cx, cy, r, p)
            }
        }

        // ---- own picture over the whole record ----
        val ownImg = app.vynl.data.VinylAssets.load(design.image)
        if (ownImg != null && !design.imageOnLabel) {
            p.reset(); p.isAntiAlias = true; p.isFilterBitmap = true
            p.alpha = (design.imageAlpha.coerceIn(0.1f, 1f) * 255).toInt()
            drawCenterCrop(c, ownImg, RectF(0f, 0f, size.toFloat(), size.toFloat()), p)
            p.alpha = 255
        }

        // ---- grooves ----
        val lightGrooves = design.style == VinylStyle.PICTURE || (ownImg != null && !design.imageOnLabel) || luminance(design.baseColor) < 0.35f
        val gp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = maxOf(1f, r / 320f)
        }
        val grooveStart = labelR * 1.1f
        val grooveEnd = r * 0.955f
        val step = r / 75f
        var rr = grooveStart
        val gr = Random(design.seed + 99)
        if (design.style == VinylStyle.CD) rr = grooveEnd // a CD has no grooves
        while (rr < grooveEnd) {
            val a = 10 + gr.nextInt(22)
            gp.color = if (lightGrooves) Color.argb(a, 255, 255, 255) else Color.argb(a + 6, 0, 0, 0)
            c.drawCircle(cx, cy, rr, gp)
            rr += step
        }
        // track separation gaps
        gp.strokeWidth = r / 90f
        gp.color = if (lightGrooves) 0x14FFFFFF else 0x22000000
        val gaps = if (design.style == VinylStyle.CD) 0 else 3 + gr.nextInt(3)
        repeat(gaps) { i ->
            c.drawCircle(cx, cy, grooveStart + (grooveEnd - grooveStart) * (i + 1) / (gaps + 1), gp)
        }
        // run-out area just outside the label
        gp.strokeWidth = r * 0.012f
        gp.color = if (lightGrooves) 0x22FFFFFF else 0x22000000
        c.drawCircle(cx, cy, labelR * 1.04f, gp)
        // ---- glitter, holo shimmer, own drawing ----
        if (design.holo > 0.01f) {
            p.reset(); p.isAntiAlias = true
            p.shader = android.graphics.SweepGradient(cx, cy,
                intArrayOf(0xFFFF4FD8.toInt(), 0xFF4FC3FF.toInt(), 0xFF7CFFB2.toInt(), 0xFFFFF36B.toInt(), 0xFFFF8A4F.toInt(), 0xFFFF4FD8.toInt()), null)
            p.alpha = (design.holo.coerceIn(0f, 1f) * 110).toInt()
            p.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SCREEN)
            c.drawCircle(cx, cy, r, p)
            p.xfermode = null; p.shader = null; p.alpha = 255
        }
        if (design.glitter > 0.01f) {
            val gr2 = Random(design.seed + 7)
            p.reset(); p.isAntiAlias = true
            repeat((design.glitter.coerceIn(0f, 1f) * 900).toInt()) {
                val ang = gr2.nextFloat() * 6.2832f
                val rad = labelR * 1.08f + (r * 0.97f - labelR * 1.08f) * kotlin.math.sqrt(gr2.nextFloat())
                val x = cx + kotlin.math.cos(ang) * rad; val y = cy + kotlin.math.sin(ang) * rad
                val k = gr2.nextFloat()
                p.color = when { k < 0.55f -> 0xFFFFFFFF.toInt(); k < 0.8f -> 0xFFFFE08A.toInt(); else -> 0xFFBFE8FF.toInt() }
                p.alpha = 90 + gr2.nextInt(165)
                val sz = r * (0.002f + gr2.nextFloat() * 0.006f)
                c.drawCircle(x, y, sz, p)
                if (gr2.nextFloat() < 0.08f) { // a few little stars
                    p.strokeWidth = sz * 0.5f
                    c.drawLine(x - sz * 3, y, x + sz * 3, y, p); c.drawLine(x, y - sz * 3, x, y + sz * 3, p)
                }
            }
            p.alpha = 255
        }
        app.vynl.data.VinylAssets.load(design.drawing)?.let { d ->
            p.reset(); p.isAntiAlias = true; p.isFilterBitmap = true
            c.drawBitmap(d, null, RectF(0f, 0f, size.toFloat(), size.toFloat()), p)
        }
        // rim
        gp.strokeWidth = r * 0.02f
        gp.color = 0x55000000
        c.drawCircle(cx, cy, r - gp.strokeWidth / 2, gp)
        c.restore()

        // ---- label ----
        if (ownImg != null && design.imageOnLabel) {
            c.save()
            c.clipPath(Path().apply { addCircle(cx, cy, labelR, Path.Direction.CW) })
            drawCenterCrop(c, ownImg, RectF(cx - labelR, cy - labelR, cx + labelR, cy + labelR), p)
            c.restore()
        } else if ((design.labelMode == LabelMode.COVER || design.labelMode == LabelMode.BIG_COVER) && art != null) {
            c.save()
            c.clipPath(Path().apply { addCircle(cx, cy, labelR, Path.Direction.CW) })
            drawCenterCrop(c, art, RectF(cx - labelR, cy - labelR, cx + labelR, cy + labelR), p)
            c.restore()
        } else if (design.labelMode == LabelMode.TEXT) {
            p.reset(); p.isAntiAlias = true
            p.color = design.labelColor
            c.drawCircle(cx, cy, labelR, p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = maxOf(1f, r / 260f)
            p.color = withAlpha(design.labelTextColor, 0.25f)
            c.drawCircle(cx, cy, labelR * 0.93f, p)
            c.drawCircle(cx, cy, labelR * 0.2f, p)
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = design.labelTextColor
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textSize = labelR * 0.15f
            }
            val maxW = labelR * 1.45f
            val title = labelTitle?.takeIf { it.isNotBlank() } ?: "Vinyla"
            val lines = wrap(title, tp, maxW, 2)
            var y = cy - labelR * 0.32f - (lines.size - 1) * tp.textSize * 0.6f
            lines.forEach { c.drawText(it, cx, y, tp); y += tp.textSize * 1.15f }
            if (!labelArtist.isNullOrBlank()) {
                tp.typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                tp.textSize = labelR * 0.12f
                tp.color = withAlpha(design.labelTextColor, 0.8f)
                c.drawText(ellipsize(labelArtist, tp, maxW), cx, cy + labelR * 0.45f, tp)
            }
            tp.textSize = labelR * 0.08f
            tp.letterSpacing = 0.3f
            tp.typeface = Typeface.DEFAULT
            tp.color = withAlpha(design.labelTextColor, 0.55f)
            c.drawText("SIDE A · 33⅓", cx, cy + labelR * 0.7f, tp)
        } else {
            p.reset(); p.isAntiAlias = true
            p.color = design.labelColor
            c.drawCircle(cx, cy, labelR, p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = maxOf(1f, r / 200f)
            p.color = withAlpha(design.labelTextColor, 0.35f)
            c.drawCircle(cx, cy, labelR * 0.92f, p)
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = design.labelTextColor
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = labelR * 0.28f
                letterSpacing = 0.15f
            }
            c.drawText("VYNL", cx, cy - labelR * 0.3f, tp)
            if (!labelTitle.isNullOrBlank()) {
                tp.typeface = Typeface.DEFAULT
                tp.letterSpacing = 0f
                tp.textSize = labelR * 0.14f
                val t = ellipsize(labelTitle, tp, labelR * 1.4f)
                c.drawText(t, cx, cy + labelR * 0.5f, tp)
            }
        }
        // label edge shadow
        p.reset(); p.isAntiAlias = true
        p.style = Paint.Style.STROKE
        p.strokeWidth = maxOf(1f, r / 150f)
        p.color = 0x44000000
        c.drawCircle(cx, cy, labelR, p)

        if (design.style == VinylStyle.FLORAL) {
            c.save()
            c.clipPath(Path().apply { addCircle(cx, cy, r * 0.985f, Path.Direction.CW) })
            drawFlowers(c, cx, cy, r, design)
            c.restore()
        }

        // spindle hole
        p.reset(); p.isAntiAlias = true
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        c.drawCircle(cx, cy, r * 0.025f, p)
        return bmp
    }

    // ---------------- flowers (style FLORAL) ----------------

    private fun lighten(c: Int, t: Float) = mix(c, 0xFFFFFFFF.toInt(), t)
    private fun shade(c: Int, t: Float) = mix(c, 0xFF000000.toInt(), t)

    /** Two clusters of painted flowers with leaves and stems, like a printed picture disc. */
    private fun drawFlowers(c: Canvas, cx: Float, cy: Float, r: Float, d: VinylDesign) {
        val rnd = Random(d.seed * 31 + 7)
        val lily = d.seed % 2 == 1
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val leaf = mix(0xFF5F6B4C.toInt(), d.accent1, 0.12f)
        val stem = mix(0xFF6B5A3C.toInt(), d.accent1, 0.2f)
        val start = rnd.nextFloat() * 360f
        for (cluster in 0 until 2) {
            val center = start + cluster * 180f + rnd.nextFloat() * 30f
            val span = if (lily) 80f else 130f
            // stems
            p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND
            p.color = withAlpha(stem, 0.9f); p.strokeWidth = r * 0.006f
            repeat(if (lily) 3 else 7) {
                val a0 = Math.toRadians((center - span / 2 + rnd.nextFloat() * span).toDouble())
                val a1 = a0 + (rnd.nextFloat() - 0.5f) * 0.8f
                val r0 = r * (0.55f + rnd.nextFloat() * 0.35f)
                val r1 = r * (0.5f + rnd.nextFloat() * 0.45f)
                val path = Path()
                path.moveTo(cx + cos(a0).toFloat() * r0, cy + sin(a0).toFloat() * r0)
                path.quadTo(cx + cos((a0 + a1) / 2).toFloat() * (r0 + r1) * 0.62f, cy + sin((a0 + a1) / 2).toFloat() * (r0 + r1) * 0.62f,
                    cx + cos(a1).toFloat() * r1, cy + sin(a1).toFloat() * r1)
                c.drawPath(path, p)
            }
            p.style = Paint.Style.FILL
            // leaves
            repeat(if (lily) 7 else 16) {
                val a = Math.toRadians((center - span / 2 + rnd.nextFloat() * span).toDouble())
                val dist = r * (0.5f + rnd.nextFloat() * 0.42f)
                val len = r * (if (lily) 0.12f else 0.08f) * (1f + rnd.nextFloat() * 0.8f)
                petal(c, p, cx + cos(a).toFloat() * dist, cy + sin(a).toFloat() * dist, len, len * 0.38f,
                    rnd.nextFloat() * 360f, shade(leaf, 0.25f), lighten(leaf, 0.15f), pointed = true, shadow = r)
            }
            // small blossoms / buds
            repeat(if (lily) 3 else 14) {
                val a = Math.toRadians((center - span / 2 + rnd.nextFloat() * span).toDouble())
                val dist = r * (0.48f + rnd.nextFloat() * 0.46f)
                val col = if (rnd.nextFloat() < 0.6f) d.accent1 else d.accent2
                flower(c, p, cx + cos(a).toFloat() * dist, cy + sin(a).toFloat() * dist, r * (0.03f + rnd.nextFloat() * 0.03f),
                    col, 5, false, rnd.nextFloat() * 72f, r)
            }
            // big flowers
            val big = if (lily) 2 else 6
            repeat(big) { i ->
                val a = Math.toRadians((center - span / 2 + span * (i + 0.5f) / big + (rnd.nextFloat() - 0.5f) * 14f).toDouble())
                val dist = r * (if (lily) 0.6f else 0.52f) + rnd.nextFloat() * r * 0.3f
                val col = if (i % 2 == 0) d.accent1 else d.accent2
                val size = r * if (lily) (0.2f + rnd.nextFloat() * 0.07f) else (0.09f + rnd.nextFloat() * 0.07f)
                flower(c, p, cx + cos(a).toFloat() * dist, cy + sin(a).toFloat() * dist, size, col,
                    if (lily) 6 else 5, lily, rnd.nextFloat() * 72f, r)
            }
        }
    }

    private fun petal(c: Canvas, p: Paint, x: Float, y: Float, len: Float, w: Float, rot: Float, inner: Int, outer: Int,
                      pointed: Boolean, shadow: Float) {
        c.save()
        c.rotate(rot, x, y)
        val path = Path()
        if (pointed) {
            path.moveTo(x, y)
            path.cubicTo(x + len * 0.25f, y - w, x + len * 0.75f, y - w * 0.8f, x + len, y)
            path.cubicTo(x + len * 0.75f, y + w * 0.8f, x + len * 0.25f, y + w, x, y)
        } else {
            path.moveTo(x, y)
            path.cubicTo(x + len * 0.2f, y - w * 1.1f, x + len * 1.05f, y - w * 1.2f, x + len, y)
            path.cubicTo(x + len * 1.05f, y + w * 1.2f, x + len * 0.2f, y + w * 1.1f, x, y)
        }
        p.style = Paint.Style.FILL
        p.color = 0xFF000000.toInt()
        p.setShadowLayer(shadow * 0.018f, shadow * 0.004f, shadow * 0.008f, 0x66000000)
        p.shader = LinearGradient(x, y, x + len, y, inner, outer, Shader.TileMode.CLAMP)
        c.drawPath(path, p)
        p.clearShadowLayer()
        p.shader = null
        // vein
        p.style = Paint.Style.STROKE
        p.strokeWidth = maxOf(0.6f, w * 0.06f)
        p.color = withAlpha(shade(inner, 0.25f), 0.45f)
        c.drawLine(x + len * 0.08f, y, x + len * 0.85f, y, p)
        p.style = Paint.Style.FILL
        c.restore()
    }

    private fun flower(c: Canvas, p: Paint, x: Float, y: Float, size: Float, color: Int, petals: Int, lily: Boolean, rot: Float, r: Float) {
        val inner = if (lily) mix(color, 0xFFFFF2C0.toInt(), 0.45f) else shade(color, 0.28f)
        val outer = if (lily) shade(color, 0.1f) else lighten(color, 0.18f)
        repeat(petals) { k ->
            val a = rot + k * 360f / petals
            petal(c, p, x, y, size, size * (if (lily) 0.3f else 0.55f), a, inner, outer, pointed = lily, shadow = r)
        }
        if (lily) {
            // stamens
            p.style = Paint.Style.STROKE; p.strokeWidth = size * 0.03f
            repeat(6) { k ->
                val a = Math.toRadians((rot + 20f + k * 55f).toDouble())
                val ex = x + cos(a).toFloat() * size * 0.55f
                val ey = y + sin(a).toFloat() * size * 0.55f
                p.color = 0xFF9CB06A.toInt(); c.drawLine(x, y, ex, ey, p)
                p.style = Paint.Style.FILL; p.color = 0xFF8A3B1E.toInt()
                c.drawOval(RectF(ex - size * 0.05f, ey - size * 0.025f, ex + size * 0.05f, ey + size * 0.025f), p)
                p.style = Paint.Style.STROKE
            }
            p.style = Paint.Style.FILL
            // speckles
            p.color = withAlpha(shade(color, 0.45f), 0.6f)
            val rr = Random((x * 13 + y).toInt())
            repeat(14) {
                val a = rr.nextFloat() * 6.283f
                val d = size * (0.15f + rr.nextFloat() * 0.45f)
                c.drawCircle(x + cos(a) * d, y + sin(a) * d, size * 0.018f, p)
            }
        } else {
            p.style = Paint.Style.FILL
            p.color = 0xFFC99A2E.toInt()
            c.drawCircle(x, y, size * 0.2f, p)
            p.color = 0xFF7A4E12.toInt()
            val rr = Random((x * 7 + y).toInt())
            repeat(9) {
                val a = rr.nextFloat() * 6.283f
                val d = size * rr.nextFloat() * 0.17f
                c.drawCircle(x + cos(a) * d, y + sin(a) * d, size * 0.03f, p)
            }
        }
    }

    /**
     * Static light reflection drawn on top of the spinning disc: two soft light wedges (like a lamp
     * reflected in the grooves), stronger towards the edge, plus a thin bright rim. strength 0 = off.
     */
    /**
     * Vintage look: dust specks, fine hairs and a few circular scratches. Drawn on its own layer so it turns
     * with the record. [amount] 0..1.
     */
    fun renderDust(size: Int, amount: Float): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        if (amount <= 0.01f) return bmp
        val c = Canvas(bmp)
        val r = size / 2f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rnd = kotlin.random.Random(1234)
        val ring = Path().apply {
            fillType = Path.FillType.EVEN_ODD
            addCircle(r, r, r * 0.985f, Path.Direction.CW)
            addCircle(r, r, r * LABEL_RATIO, Path.Direction.CW)
        }
        c.clipPath(ring)
        fun white(a: Float) = Color.argb((255 * a).toInt().coerceIn(0, 255), 235, 230, 220)
        // specks
        repeat((140 + 900 * amount).toInt()) {
            val ang = rnd.nextFloat() * 6.2832f
            val d = r * (LABEL_RATIO + rnd.nextFloat() * (1f - LABEL_RATIO))
            p.color = white((0.15f + rnd.nextFloat() * 0.55f) * amount)
            c.drawCircle(r + kotlin.math.cos(ang) * d, r + kotlin.math.sin(ang) * d, size / 1400f * (0.6f + rnd.nextFloat() * 1.8f), p)
        }
        // hairs / lint
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND
        repeat((2 + 8 * amount).toInt()) {
            val ang = rnd.nextFloat() * 6.2832f
            val d = r * (0.45f + rnd.nextFloat() * 0.5f)
            var x = r + kotlin.math.cos(ang) * d; var y = r + kotlin.math.sin(ang) * d
            val path = Path(); path.moveTo(x, y)
            var dir = rnd.nextFloat() * 6.2832f
            repeat(12) { dir += (rnd.nextFloat() - 0.5f) * 0.9f; x += kotlin.math.cos(dir) * size / 220f; y += kotlin.math.sin(dir) * size / 220f; path.lineTo(x, y) }
            p.strokeWidth = size / 1500f; p.color = white(0.5f * amount)
            c.drawPath(path, p)
        }
        // circular scratches along the grooves
        repeat((3 + 10 * amount).toInt()) {
            val d = r * (0.42f + rnd.nextFloat() * 0.55f)
            val start = rnd.nextFloat() * 360f
            val sweep = 10f + rnd.nextFloat() * 70f
            p.strokeWidth = size / 1800f * (1f + rnd.nextFloat())
            p.color = white((0.25f + rnd.nextFloat() * 0.35f) * amount)
            c.drawArc(r - d, r - d, r + d, r + d, start, sweep, false, p)
        }
        // one or two straight scuffs
        repeat((1 + 2 * amount).toInt()) {
            val ang = rnd.nextFloat() * 6.2832f; val d = r * (0.5f + rnd.nextFloat() * 0.4f)
            val x = r + kotlin.math.cos(ang) * d; val y = r + kotlin.math.sin(ang) * d
            val l = size * 0.06f; val a2 = rnd.nextFloat() * 6.2832f
            p.strokeWidth = size / 2000f; p.color = white(0.35f * amount)
            c.drawLine(x, y, x + kotlin.math.cos(a2) * l, y + kotlin.math.sin(a2) * l, p)
        }
        return bmp
    }

    fun renderSheen(size: Int, strength: Float = 0.55f): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        if (strength <= 0.01f) return bmp
        val c = Canvas(bmp)
        val r = size / 2f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        fun w(a: Float) = Color.argb((255 * a * strength).toInt().coerceIn(0, 255), 255, 255, 255)
        p.shader = SweepGradient(r, r,
            intArrayOf(w(0f), w(0.25f), w(0.95f), w(0.25f), w(0f), w(0f), w(0.18f), w(0.7f), w(0.18f), w(0f), w(0f)),
            floatArrayOf(0f, 0.035f, 0.08f, 0.125f, 0.18f, 0.44f, 0.495f, 0.55f, 0.605f, 0.67f, 1f))
        c.save()
        val ring = Path().apply {
            fillType = Path.FillType.EVEN_ODD
            addCircle(r, r, r, Path.Direction.CW)
            addCircle(r, r, r * LABEL_RATIO, Path.Direction.CW)
        }
        c.clipPath(ring)
        c.rotate(-40f, r, r)
        c.drawCircle(r, r, r, p)
        c.restore()
        // fade towards the label, strongest in the outer grooves
        p.shader = RadialGradient(r, r, r, intArrayOf(0x22000000, 0x88000000.toInt(), 0xFF000000.toInt(), 0xDD000000.toInt()),
            floatArrayOf(LABEL_RATIO, 0.55f, 0.85f, 1f), Shader.TileMode.CLAMP)
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        c.drawCircle(r, r, r, p)
        p.xfermode = null
        p.shader = null
        // thin rim light
        p.style = Paint.Style.STROKE
        p.strokeWidth = r * 0.006f
        p.color = w(0.35f)
        c.drawCircle(r, r, r * 0.992f, p)
        return bmp
    }

    /** A rotated frame (used by widgets, which can't animate themselves). */
    fun renderFrame(disc: Bitmap, sheen: Bitmap?, angle: Float): Bitmap {
        val out = Bitmap.createBitmap(disc.width, disc.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        c.save()
        c.rotate(angle, disc.width / 2f, disc.height / 2f)
        c.drawBitmap(disc, 0f, 0f, p)
        c.restore()
        sheen?.let { c.drawBitmap(it, 0f, 0f, p) }
        return out
    }

    /** Geometry of the sleeve + record composition, shared by app, widgets and share card. */
    data class SceneLayout(val sleeve: RectF, val cx: Float, val cy: Float, val r: Float, val vertical: Boolean = false)

    /**
     * Where sleeve and record go. [discScale] / [coverScale] resize them, [discOut] is how far the record
     * comes out of the sleeve (in sleeve widths). Everything is fitted into w × h.
     */
    fun sceneLayout(w: Float, h: Float, slide: Float = 1f, discScale: Float = 1f, coverScale: Float = 1f, discOut: Float = 0.72f): SceneLayout {
        val rK = 0.48f * discScale
        // the record's distance follows the sizes, so a small record stays snug against a small sleeve
        val d = discOut * (0.5f * coverScale + rK) / 0.98f
        val total = 0.5f * coverScale + d + rK * 1.3f
        val total0 = 0.5f + discOut + 0.48f * 1.3f
        if (h > w * 1.15f) {
            // portrait: sleeve on top, record slides out downwards, tonearm mounted bottom-right
            // scale from the default sizes: smaller really means smaller; only shrink everything if it would not fit
            val s0 = minOf(w / (1.15f * 1.008f), h / (total0 + 0.09f))
            val s = minOf(s0, w / (1.15f * maxOf(coverScale, rK * 2.1f)), h / (total + 0.09f))
            val cxs = w / 2f
            val cs = s * coverScale
            val top = (h - s * total) / 2f
            val cys = top + cs / 2f
            return SceneLayout(RectF(cxs - cs / 2, cys - cs / 2, cxs + cs / 2, cys + cs / 2), cxs, cys + s * d * slide, s * rK, true)
        }
        val s0 = minOf(w / (total0 + 0.09f), h * 0.84f / 0.96f.coerceAtLeast(1f))
        val s = minOf(s0, w / (total + 0.09f), h * 0.84f / maxOf(coverScale, rK * 2f))
        val cs = s * coverScale
        val left = (w - s * total) / 2f
        val cxs = left + cs / 2f
        val cy = h / 2f
        return SceneLayout(RectF(cxs - cs / 2, cy - cs / 2, cxs + cs / 2, cy + cs / 2), cxs + s * d * slide, cy, s * rK)
    }

    /** Sleeve + spinning record as one bitmap (widgets, share card). */
    fun renderScene(w: Int, h: Int, disc: Bitmap, art: Bitmap?, angle: Float, bgColor: Int?, arm: Float = 22f, corner: Float = 0f,
                    armStyle: TonearmStyle = TonearmStyle.WHITE, sheen: Float = 0.55f): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (bgColor != null) {
            p.color = bgColor
            c.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), corner, corner, p)
        }
        val l = sceneLayout(w.toFloat(), h.toFloat())
        val dst = RectF(l.cx - l.r, l.cy - l.r, l.cx + l.r, l.cy + l.r)
        // record shadow
        p.color = 0x33000000
        c.drawCircle(l.cx + l.r * 0.02f, l.cy + l.r * 0.04f, l.r, p)
        p.color = 0xFF000000.toInt()
        c.save()
        c.rotate(angle, l.cx, l.cy)
        c.drawBitmap(disc, null, dst, p)
        c.restore()
        // sheen
        c.drawBitmap(renderSheen(dst.width().toInt().coerceAtLeast(1), sheen), null, dst, p)
        drawSleeve(c, l.sleeve, art, p)
        if (l.vertical) { c.save(); c.rotate(90f, l.cx, l.cy) }
        drawTonearm(c, l.cx, l.cy, l.r, arm, armStyle)
        if (l.vertical) c.restore()
        return out
    }

    fun frameWidth(frame: CoverFrame, size: Float): Float = when (frame) {
        CoverFrame.NONE -> 0f
        CoverFrame.GALLERY -> size * 0.11f
        CoverFrame.MOSAIC -> size * 0.08f
        else -> size * 0.06f
    }

    /** Album sleeve, optionally tilted by [tilt] degrees and with a picture frame around it. */
    fun drawSleeve(c: Canvas, rect: RectF, art: Bitmap?, p: Paint, frame: CoverFrame = CoverFrame.NONE, frameColor: Int = 0xFF2B2B2B.toInt(), tilt: Float = 0f) {
        c.save()
        if (tilt != 0f) c.rotate(tilt, rect.centerX(), rect.centerY())
        // the frame fits into the sleeve's space, the cover gets a bit smaller instead
        val k = frameWidth(frame, 1f)
        val fw = rect.width() * k / (1f + 2f * k)
        val outer = RectF(rect)
        @Suppress("NAME_SHADOWING") val rect = RectF(rect.left + fw, rect.top + fw, rect.right - fw, rect.bottom - fw)
        val rad = if (frame == CoverFrame.NONE) rect.width() * 0.012f else 0f
        p.reset(); p.isAntiAlias = true; p.isFilterBitmap = true
        p.color = if (frame == CoverFrame.NONE) 0x40000000 else 0x55000000
        p.maskFilter = BlurMaskFilter(outer.width() * 0.035f, BlurMaskFilter.Blur.NORMAL)
        c.drawRoundRect(RectF(outer.left, outer.top + outer.height() * 0.02f, outer.right, outer.bottom + outer.height() * 0.025f), rad, rad, p)
        p.maskFilter = null
        if (frame != CoverFrame.NONE) drawFrame(c, outer, rect, frame, frameColor, art, p)
        p.reset(); p.isAntiAlias = true; p.isFilterBitmap = true
        p.color = 0xFF000000.toInt()
        c.save()
        c.clipPath(Path().apply { addRoundRect(rect, rad, rad, Path.Direction.CW) })
        if (art != null) drawCenterCrop(c, art, rect, p) else {
            p.shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, 0xFF2A2A2E.toInt(), 0xFF141416.toInt(), Shader.TileMode.CLAMP)
            c.drawRect(rect, p)
            p.shader = null
        }
        // paper edge highlight / inner shadow of the frame
        p.style = Paint.Style.STROKE
        p.strokeWidth = rect.width() * (if (frame == CoverFrame.NONE) 0.006f else 0.012f)
        p.color = if (frame == CoverFrame.NONE) 0x30FFFFFF else 0x50000000
        c.drawRoundRect(rect, rad, rad, p)
        c.restore()
        c.restore()
        p.reset(); p.isAntiAlias = true; p.isFilterBitmap = true
    }

    private fun drawFrame(c: Canvas, outer: RectF, inner: RectF, frame: CoverFrame, color: Int, art: Bitmap?, p: Paint) {
        p.reset(); p.isAntiAlias = true
        val ring = Path().apply {
            fillType = Path.FillType.EVEN_ODD
            addRect(outer, Path.Direction.CW); addRect(inner, Path.Direction.CW)
        }
        val fw = inner.left - outer.left
        fun material(colors: IntArray, pos: FloatArray? = null) {
            p.shader = LinearGradient(outer.left, outer.top, outer.right, outer.bottom, colors, pos, Shader.TileMode.CLAMP)
            c.drawPath(ring, p); p.shader = null
        }
        fun mitre(alpha: Int) {
            p.style = Paint.Style.STROKE; p.strokeWidth = maxOf(1f, fw * 0.03f); p.color = Color.argb(alpha, 0, 0, 0)
            c.drawLine(outer.left, outer.top, inner.left, inner.top, p); c.drawLine(outer.right, outer.top, inner.right, inner.top, p)
            c.drawLine(outer.left, outer.bottom, inner.left, inner.bottom, p); c.drawLine(outer.right, outer.bottom, inner.right, inner.bottom, p)
            p.style = Paint.Style.FILL
        }
        fun bevel() {
            p.style = Paint.Style.STROKE
            p.strokeWidth = maxOf(1.5f, fw * 0.07f)
            p.color = 0x55FFFFFF; c.drawRect(RectF(outer.left + p.strokeWidth / 2, outer.top + p.strokeWidth / 2, outer.right - p.strokeWidth / 2, outer.bottom - p.strokeWidth / 2), p)
            p.color = 0x66000000; c.drawRect(RectF(inner.left - p.strokeWidth / 2, inner.top - p.strokeWidth / 2, inner.right + p.strokeWidth / 2, inner.bottom + p.strokeWidth / 2), p)
            p.style = Paint.Style.FILL
        }
        when (frame) {
            CoverFrame.WOOD -> {
                material(intArrayOf(0xFF8B5A2B.toInt(), 0xFF6B3F1D.toInt(), 0xFF9A6634.toInt(), 0xFF5A3417.toInt()), floatArrayOf(0f, 0.35f, 0.65f, 1f))
                // wood grain along each side
                c.save(); c.clipPath(ring)
                val rnd = Random(17)
                p.style = Paint.Style.STROKE
                repeat(70) {
                    p.strokeWidth = maxOf(1f, fw * (0.02f + rnd.nextFloat() * 0.04f))
                    p.color = if (rnd.nextBoolean()) 0x26000000 else 0x14FFE0B0
                    val off = rnd.nextFloat() * fw
                    when (it % 4) {
                        0 -> c.drawLine(outer.left, outer.top + off, outer.right, outer.top + off + (rnd.nextFloat() - 0.5f) * fw * 0.3f, p)
                        1 -> c.drawLine(outer.left, outer.bottom - off, outer.right, outer.bottom - off + (rnd.nextFloat() - 0.5f) * fw * 0.3f, p)
                        2 -> c.drawLine(outer.left + off, outer.top, outer.left + off + (rnd.nextFloat() - 0.5f) * fw * 0.3f, outer.bottom, p)
                        else -> c.drawLine(outer.right - off, outer.top, outer.right - off + (rnd.nextFloat() - 0.5f) * fw * 0.3f, outer.bottom, p)
                    }
                }
                p.style = Paint.Style.FILL
                c.restore()
                mitre(0x55); bevel()
            }
            CoverFrame.METAL -> {
                material(intArrayOf(0xFFEDEFF2.toInt(), 0xFF8E949C.toInt(), 0xFFF8F9FA.toInt(), 0xFF9AA0A8.toInt(), 0xFF6E747C.toInt()), floatArrayOf(0f, 0.3f, 0.5f, 0.75f, 1f))
                mitre(0x40); bevel()
            }
            CoverFrame.GOLD -> {
                material(intArrayOf(0xFFF7E08A.toInt(), 0xFFB8862F.toInt(), 0xFFFFF1B8.toInt(), 0xFF9C7224.toInt(), 0xFFE9C766.toInt()), floatArrayOf(0f, 0.3f, 0.5f, 0.75f, 1f))
                // inner ridge
                p.style = Paint.Style.STROKE; p.strokeWidth = fw * 0.12f; p.color = 0x667A5418
                val m = fw * 0.5f
                c.drawRect(RectF(outer.left + m, outer.top + m, outer.right - m, outer.bottom - m), p)
                p.style = Paint.Style.FILL
                mitre(0x40); bevel()
            }
            CoverFrame.MOSAIC -> {
                p.color = 0xFF2E2C2A.toInt(); c.drawPath(ring, p)
                val pal = (ColorUtil.palette(art, 6).ifEmpty { listOf(0xFF3F7CAC.toInt(), 0xFFE0A458.toInt(), 0xFFF4F1E8.toInt()) })
                val tile = fw / 2f
                val gap = maxOf(1f, tile * 0.12f)
                val rnd = Random(5)
                c.save(); c.clipPath(ring)
                var y = outer.top
                while (y < outer.bottom) {
                    var x = outer.left
                    while (x < outer.right) {
                        val inside = x + tile > inner.left && x < inner.right && y + tile > inner.top && y < inner.bottom
                        if (!inside) {
                            val base = pal[rnd.nextInt(pal.size)]
                            p.color = when (rnd.nextInt(3)) { 0 -> lighten(base, 0.25f); 1 -> shade(base, 0.2f); else -> base }
                            c.drawRect(x + gap / 2, y + gap / 2, x + tile - gap / 2, y + tile - gap / 2, p)
                            p.color = 0x22FFFFFF
                            c.drawRect(x + gap / 2, y + gap / 2, x + tile - gap / 2, y + gap / 2 + tile * 0.25f, p)
                        }
                        x += tile
                    }
                    y += tile
                }
                c.restore()
                bevel()
            }
            CoverFrame.GALLERY -> {
                p.color = 0xFF161616.toInt(); c.drawPath(ring, p)
                val bw = fw * 0.2f
                p.color = 0xFFF6F3EC.toInt()
                c.drawPath(Path().apply {
                    fillType = Path.FillType.EVEN_ODD
                    addRect(RectF(outer.left + bw, outer.top + bw, outer.right - bw, outer.bottom - bw), Path.Direction.CW)
                    addRect(inner, Path.Direction.CW)
                }, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = maxOf(1f, fw * 0.03f); p.color = 0x33000000
                c.drawRect(RectF(inner.left - p.strokeWidth, inner.top - p.strokeWidth, inner.right + p.strokeWidth, inner.bottom + p.strokeWidth), p)
                p.style = Paint.Style.FILL
            }
            CoverFrame.COLOR -> {
                material(intArrayOf(lighten(color, 0.18f), color, shade(color, 0.25f)))
                mitre(0x40); bevel()
            }
            CoverFrame.NONE -> {}
        }
    }

    /** Colours / materials of one tonearm look. */
    private class ArmLook(
        val tube: Int, val tubeHi: Int, val edge: Int,
        val weight: Int, val weightHi: Int,
        val bearing: Int, val bearingRing: Int,
        val head: Int, val headHi: Int,
        val cap: Int, val capHi: Int,
        val grain: Int = 0, val roundWeight: Boolean = false,
    )

    private fun look(style: TonearmStyle) = when (style) {
        TonearmStyle.WHITE -> ArmLook(
            tube = 0xFFFAFAFA.toInt(), tubeHi = 0xFFFFFFFF.toInt(), edge = 0x26000000,
            weight = 0xFFFAFAFA.toInt(), weightHi = 0xFFFFFFFF.toInt(),
            bearing = 0xB3FFFFFF.toInt(), bearingRing = 0x33000000,
            head = 0xFFFAFAFA.toInt(), headHi = 0xFFFFFFFF.toInt(), cap = 0xFFFAFAFA.toInt(), capHi = 0xFFFFFFFF.toInt(),
        )
        TonearmStyle.CHROME -> ArmLook(
            tube = 0xFFA9AEB5.toInt(), tubeHi = 0xFFF4F6F8.toInt(), edge = 0x66000000,
            weight = 0xFF8D939B.toInt(), weightHi = 0xFFEDEFF2.toInt(),
            bearing = 0xFF6E747C.toInt(), bearingRing = 0xFFC9CDD2.toInt(),
            head = 0xFF2B2D31.toInt(), headHi = 0xFF6B6F76.toInt(), cap = 0xFF9EA3AA.toInt(), capHi = 0xFFFFFFFF.toInt(),
            roundWeight = true,
        )
        TonearmStyle.WOOD -> ArmLook(
            tube = 0xFF8A5528.toInt(), tubeHi = 0xFFC48A52.toInt(), edge = 0x99341A06.toInt(),
            weight = 0xFFB8862F.toInt(), weightHi = 0xFFF3D27A.toInt(),
            bearing = 0xFF5B3518.toInt(), bearingRing = 0xFFB8862F.toInt(),
            head = 0xFF1E1A17.toInt(), headHi = 0xFF5A4A3E.toInt(), cap = 0xFFB8862F.toInt(), capHi = 0xFFF7DE91.toInt(),
            grain = 0x55341A06, roundWeight = true,
        )
        TonearmStyle.BLACK_GOLD -> ArmLook(
            tube = 0xFF17171A.toInt(), tubeHi = 0xFF5C5C63.toInt(), edge = 0x55000000,
            weight = 0xFFB98F2E.toInt(), weightHi = 0xFFF5D77E.toInt(),
            bearing = 0xFF111113.toInt(), bearingRing = 0xFFC9A13B.toInt(),
            head = 0xFFC9A13B.toInt(), headHi = 0xFFF7E19A.toInt(), cap = 0xFFC9A13B.toInt(), capHi = 0xFFFFF1B8.toInt(),
        )
    }

    /** Shiny round part: light spot at the top left. */
    private fun metalCircle(c: Canvas, p: Paint, x: Float, y: Float, rad: Float, base: Int, hi: Int) {
        p.style = Paint.Style.FILL
        p.color = 0xFF000000.toInt() // shader colours are multiplied with the paint alpha
        p.shader = RadialGradient(x - rad * 0.35f, y - rad * 0.4f, rad * 1.4f, intArrayOf(hi, base, base), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(x, y, rad, p)
        p.shader = null
    }

    /**
     * Tonearm (pivot at the top right of the record) in one of several looks: white, chrome, wood, black & gold.
     * theta ~ -3 (rest) .. 30 (near the label).
     */
    fun drawTonearm(c: Canvas, cx: Float, cy: Float, r: Float, theta: Float, style: TonearmStyle = TonearmStyle.WHITE) {
        val k = look(style)
        val px = cx + r * 1.08f
        val py = cy - r * 0.9f
        val len = r * 1.55f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // bearing / base plate
        p.color = 0x24000000
        c.drawCircle(px + r * 0.02f, py + r * 0.035f, r * 0.2f, p)
        if (style == TonearmStyle.WHITE) {
            p.color = k.bearing
            c.drawCircle(px, py, r * 0.2f, p)
        } else {
            metalCircle(c, p, px, py, r * 0.2f, k.bearing, mix(k.bearing, 0xFFFFFFFF.toInt(), 0.3f))
        }
        p.style = Paint.Style.STROKE
        p.strokeWidth = r * 0.008f
        p.color = k.edge
        c.drawCircle(px, py, r * 0.2f, p)
        p.color = k.bearingRing
        p.strokeWidth = r * (if (style == TonearmStyle.WHITE) 0.008f else 0.012f)
        c.drawCircle(px, py, r * 0.13f, p)
        p.style = Paint.Style.FILL

        c.save()
        c.rotate(theta, px, py)
        val ex = px
        val ey = py + len * 0.84f
        val tx = px - len * 0.075f
        val ty = py + len
        val sx = r * 0.035f
        val sy = r * 0.05f
        // shadow
        p.strokeCap = Paint.Cap.ROUND
        p.style = Paint.Style.STROKE
        p.color = 0x28000000
        p.strokeWidth = r * 0.034f
        c.drawLine(px + sx, py - r * 0.08f + sy, ex + sx, ey + sy, p)
        c.drawLine(ex + sx, ey + sy, tx + sx, ty + sy, p)
        // counterweight
        p.style = Paint.Style.FILL
        if (k.roundWeight) {
            val cwr = RectF(px - r * 0.075f, py - r * 0.34f, px + r * 0.075f, py - r * 0.14f)
            p.color = 0xFF000000.toInt()
            p.shader = LinearGradient(cwr.left, 0f, cwr.right, 0f, intArrayOf(k.weight, k.weightHi, k.weight, darken(k.weight)),
                floatArrayOf(0f, 0.3f, 0.65f, 1f), Shader.TileMode.CLAMP)
            c.drawRoundRect(cwr, r * 0.02f, r * 0.02f, p)
            p.shader = null
            p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.005f; p.color = k.edge
            for (i in 1..3) { val y = cwr.top + cwr.height() * i / 4f; c.drawLine(cwr.left, y, cwr.right, y, p) }
            c.drawRoundRect(cwr, r * 0.02f, r * 0.02f, p)
        } else {
            val cw = RectF(px - r * 0.055f, py - r * 0.3f, px + r * 0.055f, py - r * 0.12f)
            p.color = 0xFF000000.toInt()
            p.shader = LinearGradient(cw.left, 0f, cw.right, 0f, intArrayOf(k.weight, k.weightHi, k.weight), null, Shader.TileMode.CLAMP)
            c.drawRoundRect(cw, r * 0.03f, r * 0.03f, p)
            p.shader = null
            p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.006f; p.color = k.edge
            c.drawRoundRect(cw, r * 0.03f, r * 0.03f, p)
        }
        // arm tube: outline, body, grain, highlight
        p.style = Paint.Style.STROKE
        val w = if (style == TonearmStyle.WOOD) 0.03f else 0.022f
        p.color = k.edge
        p.strokeWidth = r * (w + 0.008f)
        c.drawLine(px, py - r * 0.1f, ex, ey, p)
        c.drawLine(ex, ey, tx, ty, p)
        p.color = k.tube
        p.strokeWidth = r * w
        c.drawLine(px, py - r * 0.1f, ex, ey, p)
        c.drawLine(ex, ey, tx, ty, p)
        if (k.grain != 0) {
            p.color = k.grain
            p.strokeWidth = r * 0.0035f
            for (o in floatArrayOf(-0.008f, 0.004f, 0.009f)) {
                c.drawLine(px + r * o, py - r * 0.06f, ex + r * o, ey - r * 0.02f, p)
            }
        }
        p.color = k.tubeHi
        p.strokeWidth = r * w * 0.3f
        val hiOff = -r * w * 0.22f
        c.drawLine(px + hiOff, py - r * 0.08f, ex + hiOff, ey - r * 0.01f, p)
        // collar where the tube bends
        p.style = Paint.Style.FILL
        if (style != TonearmStyle.WHITE) metalCircle(c, p, ex, ey, r * w * 0.75f, k.cap, k.capHi)
        // headshell
        c.save()
        c.rotate(22f, tx, ty)
        val hs = RectF(tx - r * 0.06f, ty - r * 0.03f, tx + r * 0.06f, ty + r * 0.15f)
        p.color = 0x26000000
        c.drawRoundRect(RectF(hs.left + sx * 0.6f, hs.top + sy * 0.6f, hs.right + sx * 0.6f, hs.bottom + sy * 0.6f), r * 0.025f, r * 0.025f, p)
        p.color = 0xFF000000.toInt()
        p.shader = LinearGradient(hs.left, 0f, hs.right, 0f, intArrayOf(k.head, k.headHi, k.head), floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP)
        c.drawRoundRect(hs, r * 0.025f, r * 0.025f, p)
        p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.006f; p.color = k.edge
        c.drawRoundRect(hs, r * 0.025f, r * 0.025f, p)
        // finger lift
        p.strokeWidth = r * 0.014f
        p.color = if (style == TonearmStyle.WOOD || style == TonearmStyle.BLACK_GOLD) k.cap else k.tube
        c.drawLine(hs.right - r * 0.01f, hs.top + r * 0.05f, hs.right + r * 0.07f, hs.top + r * 0.02f, p)
        // stylus
        p.style = Paint.Style.FILL
        p.color = if (style == TonearmStyle.WHITE) 0xFF3A3A3A.toInt() else 0xFFE8E8E8.toInt()
        c.drawRoundRect(RectF(tx - r * 0.02f, hs.bottom - r * 0.035f, tx + r * 0.02f, hs.bottom + r * 0.005f), r * 0.008f, r * 0.008f, p)
        c.restore()
        c.restore()
        // pivot cap
        if (style == TonearmStyle.WHITE) {
            p.style = Paint.Style.FILL
            p.color = k.cap
            c.drawCircle(px, py, r * 0.07f, p)
        } else {
            metalCircle(c, p, px, py, r * 0.075f, k.cap, k.capHi)
        }
        p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.006f; p.color = k.edge
        c.drawCircle(px, py, r * if (style == TonearmStyle.WHITE) 0.07f else 0.075f, p)
    }

    /** A flower colour: keeps the hue, makes it bright enough to bloom on black vinyl. */
    private fun bloom(c: Int, minV: Float): Int {
        val h = FloatArray(3)
        Color.colorToHSV(c, h)
        return Color.HSVToColor(floatArrayOf(h[0], h[1].coerceIn(0.25f, 0.75f), h[2].coerceAtLeast(minV)))
    }

    private fun mix(a: Int, b: Int, t: Float): Int = Color.argb(
        255,
        (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt(),
    )

    private fun darken(c: Int): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(c, hsv)
        hsv[2] *= 0.6f
        return Color.HSVToColor(Color.alpha(c), hsv)
    }

    fun drawCenterCrop(c: Canvas, src: Bitmap, dst: RectF, p: Paint) {
        val sw = src.width.toFloat()
        val sh = src.height.toFloat()
        val scale = maxOf(dst.width() / sw, dst.height() / sh)
        val w = dst.width() / scale
        val h = dst.height() / scale
        val l = (sw - w) / 2f
        val t = (sh - h) / 2f
        c.drawBitmap(src, Rect(l.toInt(), t.toInt(), (l + w).toInt(), (t + h).toInt()), dst, p)
    }

    /** Turns the AUTO styles into concrete colours taken from the album art. */
    fun resolve(d: VinylDesign, art: Bitmap?): VinylDesign {
        if (!d.style.auto) return d
        val pal = ColorUtil.palette(art, 4)
        if (pal.isEmpty()) {
            return d.copy(style = VinylStyle.CLASSIC, baseColor = 0xFF151515.toInt(), labelColor = 0xFF1C1C1C.toInt(), labelTextColor = 0xFFF2F2F2.toInt())
        }
        val colorful = pal.filter { ColorUtil.saturation(it) > 0.28f && luminance(it) > 0.12f }
        val label = { c: Int -> d.copy(labelColor = ColorUtil.darkTint(c, 0.16f), labelTextColor = 0xFFF2F2F2.toInt()) }
        if (colorful.isEmpty()) {
            // black & white / grey cover -> clear or smoke vinyl
            val darkCover = luminance(pal.first()) < 0.35f
            val base = if (darkCover) 0xFF2A2A2A.toInt() else 0xFFDCDCDC.toInt()
            val l = d.copy(labelColor = 0xFF161616.toInt(), labelTextColor = 0xFFF2F2F2.toInt())
            return when (d.style) {
                VinylStyle.AUTO_SOLID -> l.copy(style = VinylStyle.COLOR, baseColor = base, opacity = 0.55f)
                VinylStyle.AUTO_SPLIT -> l.copy(style = VinylStyle.SPLIT, baseColor = 0xFF151515.toInt(), accent1 = 0xFFE8E8E8.toInt(), accent2 = 0xFF888888.toInt(), opacity = 0.9f)
                VinylStyle.AUTO_GALAXY -> l.copy(style = VinylStyle.GALAXY, baseColor = 0xFF0C0C0E.toInt(), accent1 = 0xFF9A9A9A.toInt(), accent2 = 0xFF5A5A5A.toInt())
                VinylStyle.AUTO_FLORAL -> d.copy(style = VinylStyle.FLORAL, baseColor = 0xFF121212.toInt(), accent1 = 0xFFF2EEE6.toInt(), accent2 = 0xFF9A9A9A.toInt(),
                    labelColor = 0xFFEDEBE6.toInt(), labelTextColor = 0xFF222222.toInt())
                VinylStyle.AUTO_SMOKE -> l.copy(style = VinylStyle.SMOKE, baseColor = 0xFF101010.toInt(), opacity = 0.7f, accent1 = 0xFFBDBDBD.toInt(), accent2 = 0xFF5E5E5E.toInt())
                VinylStyle.AUTO -> l.copy(style = VinylStyle.MARBLE, baseColor = base, accent1 = 0xFFFFFFFF.toInt(), accent2 = 0xFF555555.toInt(), opacity = 0.6f)
                else -> l.copy(style = VinylStyle.SPLATTER, baseColor = base, accent1 = 0xFF151515.toInt(), accent2 = 0xFFFFFFFF.toInt(), opacity = 0.5f)
            }
        }
        val main = colorful.first()
        val hsv = FloatArray(3)
        Color.colorToHSV(main, hsv)
        val light = Color.HSVToColor(floatArrayOf(hsv[0], hsv[1] * 0.45f, minOf(1f, hsv[2] + 0.35f)))
        val second = colorful.getOrNull(1) ?: pal.firstOrNull { it != main } ?: light
        val third = colorful.getOrNull(2) ?: 0xFFFFFFFF.toInt()
        return when (d.style) {
            VinylStyle.AUTO_SPLATTER -> label(main).copy(style = VinylStyle.SPLATTER, baseColor = main, accent1 = second, accent2 = third, opacity = 0.9f)
            VinylStyle.AUTO_SOLID -> label(main).copy(style = VinylStyle.COLOR, baseColor = main, opacity = 0.82f)
            VinylStyle.AUTO_SPLIT -> label(main).copy(style = VinylStyle.SPLIT, baseColor = main, accent1 = second, accent2 = light, opacity = 0.9f)
            VinylStyle.AUTO_GALAXY -> label(main).copy(style = VinylStyle.GALAXY, baseColor = ColorUtil.darkTint(main, 0.12f), accent1 = main, accent2 = second)
            VinylStyle.AUTO_FLORAL -> {
                // flowers in the cover colours on black vinyl, pastel label
                val f1 = bloom(main, 0.82f)
                val f2 = bloom(if (second != main) second else light, 0.62f)
                d.copy(style = VinylStyle.FLORAL, baseColor = 0xFF121110.toInt(), accent1 = f1, accent2 = f2,
                    labelColor = ColorUtil.pastel(main), labelTextColor = ColorUtil.darkTint(main, 0.22f))
            }
            VinylStyle.AUTO_SMOKE -> d.copy(style = VinylStyle.SMOKE, baseColor = ColorUtil.darkTint(main, 0.14f), opacity = 0.62f,
                accent1 = bloom(main, 0.78f), accent2 = bloom(second, 0.6f), labelColor = 0xFF8E8E93.toInt(), labelTextColor = 0xFFF2F2F2.toInt())
            else -> label(main).copy(style = VinylStyle.MARBLE, baseColor = main, accent1 = light, accent2 = second, opacity = 0.88f)
        }
    }

    private fun wrap(text: String, p: Paint, max: Float, maxLines: Int): List<String> {
        val words = text.split(" ")
        val lines = mutableListOf<String>()
        var cur = ""
        for (w in words) {
            val t = if (cur.isEmpty()) w else "$cur $w"
            if (p.measureText(t) <= max || cur.isEmpty()) cur = t else { lines += cur; cur = w }
        }
        if (cur.isNotEmpty()) lines += cur
        if (lines.size > maxLines) {
            val keep = lines.take(maxLines).toMutableList()
            keep[maxLines - 1] = ellipsize(lines.drop(maxLines - 1).joinToString(" "), p, max)
            return keep
        }
        return lines.map { ellipsize(it, p, max) }
    }

    private fun ellipsize(text: String, p: Paint, max: Float): String {
        if (p.measureText(text) <= max) return text
        var t = text
        while (t.isNotEmpty() && p.measureText("$t…") > max) t = t.dropLast(1)
        return "$t…"
    }

    fun withAlpha(color: Int, a: Float): Int =
        Color.argb((Color.alpha(color) * a).toInt().coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    fun luminance(color: Int): Float =
        (0.2126f * Color.red(color) + 0.7152f * Color.green(color) + 0.0722f * Color.blue(color)) / 255f
}

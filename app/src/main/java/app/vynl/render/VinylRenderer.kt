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
import app.vynl.data.LabelMode
import app.vynl.data.VinylDesign
import app.vynl.data.VinylStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

object VinylRenderer {
    const val LABEL_RATIO = 0.36f

    /** Renders the (unrotated) record. Rotate this bitmap to animate it. */
    fun renderDisc(size: Int, design: VinylDesign, art: Bitmap?, labelTitle: String? = null): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val r = size / 2f
        val cx = r
        val cy = r
        val labelR = r * LABEL_RATIO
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

        // ---- grooves ----
        val lightGrooves = design.style == VinylStyle.PICTURE || luminance(design.baseColor) < 0.35f
        val gp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = maxOf(1f, r / 320f)
        }
        val grooveStart = labelR * 1.1f
        val grooveEnd = r * 0.955f
        val step = r / 75f
        var rr = grooveStart
        val gr = Random(design.seed + 99)
        while (rr < grooveEnd) {
            val a = 10 + gr.nextInt(22)
            gp.color = if (lightGrooves) Color.argb(a, 255, 255, 255) else Color.argb(a + 6, 0, 0, 0)
            c.drawCircle(cx, cy, rr, gp)
            rr += step
        }
        // track separation gaps
        gp.strokeWidth = r / 90f
        gp.color = if (lightGrooves) 0x14FFFFFF else 0x22000000
        val gaps = 3 + gr.nextInt(3)
        repeat(gaps) { i ->
            c.drawCircle(cx, cy, grooveStart + (grooveEnd - grooveStart) * (i + 1) / (gaps + 1), gp)
        }
        // run-out area just outside the label
        gp.strokeWidth = r * 0.012f
        gp.color = if (lightGrooves) 0x22FFFFFF else 0x22000000
        c.drawCircle(cx, cy, labelR * 1.04f, gp)
        // rim
        gp.strokeWidth = r * 0.02f
        gp.color = 0x55000000
        c.drawCircle(cx, cy, r - gp.strokeWidth / 2, gp)
        c.restore()

        // ---- label ----
        if (design.labelMode == LabelMode.COVER && art != null) {
            c.save()
            c.clipPath(Path().apply { addCircle(cx, cy, labelR, Path.Direction.CW) })
            drawCenterCrop(c, art, RectF(cx - labelR, cy - labelR, cx + labelR, cy + labelR), p)
            c.restore()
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

        // spindle hole
        p.reset(); p.isAntiAlias = true
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        c.drawCircle(cx, cy, r * 0.025f, p)
        return bmp
    }

    /** Static light reflection drawn on top of the spinning disc. */
    fun renderSheen(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val r = size / 2f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = SweepGradient(r, r,
            intArrayOf(0x00FFFFFF, 0x24FFFFFF, 0x00FFFFFF, 0x00FFFFFF, 0x24FFFFFF, 0x00FFFFFF, 0x00FFFFFF),
            floatArrayOf(0f, 0.08f, 0.2f, 0.5f, 0.58f, 0.7f, 1f))
        c.save()
        val ring = Path().apply {
            fillType = Path.FillType.EVEN_ODD
            addCircle(r, r, r, Path.Direction.CW)
            addCircle(r, r, r * LABEL_RATIO, Path.Direction.CW)
        }
        c.clipPath(ring)
        c.rotate(-35f, r, r)
        c.drawCircle(r, r, r, p)
        c.restore()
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

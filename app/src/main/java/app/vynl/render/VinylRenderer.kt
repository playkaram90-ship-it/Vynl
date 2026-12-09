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
    fun renderDisc(size: Int, designIn: VinylDesign, art: Bitmap?, labelTitle: String? = null, labelArtist: String? = null): Bitmap {
        val design = resolve(designIn, art)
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
            VinylStyle.AUTO, VinylStyle.AUTO_SPLATTER, VinylStyle.AUTO_SOLID, VinylStyle.AUTO_SPLIT, VinylStyle.AUTO_GALAXY -> fillBase(design.baseColor)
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
            val title = labelTitle?.takeIf { it.isNotBlank() } ?: "Vynl"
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

    /** Geometry of the sleeve + record composition, shared by app, widgets and share card. */
    data class SceneLayout(val sleeve: RectF, val cx: Float, val cy: Float, val r: Float, val vertical: Boolean = false)

    fun sceneLayout(w: Float, h: Float, slide: Float = 1f): SceneLayout {
        if (h > w * 1.15f) {
            // portrait: sleeve on top, record slides out downwards, tonearm mounted bottom-right
            val s = minOf(w / 1.15f, h / 1.9f)
            val cxs = w / 2f
            val top = (h - s * 1.81f) / 2f
            val left = cxs - s / 2f
            return SceneLayout(RectF(left, top, left + s, top + s), cxs, top + s * 0.5f + s * 0.72f * slide, s * 0.48f, true)
        }
        val s = minOf(w / 1.92f, h * 0.84f)
        val left = (w - s * 1.83f) / 2f
        val top = (h - s) / 2f
        return SceneLayout(RectF(left, top, left + s, top + s), left + s * 0.5f + s * 0.72f * slide, top + s / 2f, s * 0.48f)
    }

    /** Sleeve + spinning record as one bitmap (widgets, share card). */
    fun renderScene(w: Int, h: Int, disc: Bitmap, art: Bitmap?, angle: Float, bgColor: Int?, arm: Float = 22f, corner: Float = 0f): Bitmap {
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
        p.shader = SweepGradient(l.cx, l.cy, intArrayOf(0x00FFFFFF, 0x22FFFFFF, 0x00FFFFFF, 0x00FFFFFF, 0x22FFFFFF, 0x00FFFFFF),
            floatArrayOf(0f, 0.1f, 0.22f, 0.5f, 0.6f, 0.72f))
        c.drawCircle(l.cx, l.cy, l.r, p)
        p.shader = null
        drawSleeve(c, l.sleeve, art, p)
        if (l.vertical) { c.save(); c.rotate(90f, l.cx, l.cy) }
        drawTonearm(c, l.cx, l.cy, l.r, arm)
        if (l.vertical) c.restore()
        return out
    }

    fun drawSleeve(c: Canvas, rect: RectF, art: Bitmap?, p: Paint) {
        val rad = rect.width() * 0.012f
        p.reset(); p.isAntiAlias = true; p.isFilterBitmap = true
        p.color = 0x40000000
        p.maskFilter = BlurMaskFilter(rect.width() * 0.035f, BlurMaskFilter.Blur.NORMAL)
        c.drawRoundRect(RectF(rect.left, rect.top + rect.height() * 0.02f, rect.right, rect.bottom + rect.height() * 0.025f), rad, rad, p)
        p.maskFilter = null
        p.color = 0xFF000000.toInt()
        c.save()
        c.clipPath(Path().apply { addRoundRect(rect, rad, rad, Path.Direction.CW) })
        if (art != null) drawCenterCrop(c, art, rect, p) else {
            p.shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, 0xFF2A2A2E.toInt(), 0xFF141416.toInt(), Shader.TileMode.CLAMP)
            c.drawRect(rect, p)
            p.shader = null
        }
        // paper edge highlight
        p.style = Paint.Style.STROKE
        p.strokeWidth = rect.width() * 0.006f
        p.color = 0x30FFFFFF
        c.drawRoundRect(rect, rad, rad, p)
        c.restore()
        p.reset(); p.isAntiAlias = true; p.isFilterBitmap = true
    }

    /**
     * Minimal white tonearm (pivot at the top right of the record): thin ring as bearing,
     * slim straight arm, small headshell with finger lift. theta ~ -3 (rest) .. 30 (near the label).
     */
    fun drawTonearm(c: Canvas, cx: Float, cy: Float, r: Float, theta: Float) {
        val px = cx + r * 1.08f
        val py = cy - r * 0.9f
        val len = r * 1.55f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val white = 0xFFFAFAFA.toInt()
        val edge = 0x26000000

        // bearing: soft shadow, frosted disc, thin rings
        p.color = 0x1F000000
        c.drawCircle(px + r * 0.02f, py + r * 0.035f, r * 0.2f, p)
        p.color = 0xB3FFFFFF.toInt()
        c.drawCircle(px, py, r * 0.2f, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = r * 0.008f
        p.color = edge
        c.drawCircle(px, py, r * 0.2f, p)
        p.color = 0x33000000
        c.drawCircle(px, py, r * 0.13f, p)
        p.style = Paint.Style.FILL

        c.save()
        c.rotate(theta, px, py)
        val ex = px
        val ey = py + len * 0.84f
        val tx = px - len * 0.075f
        val ty = py + len
        // shadow of the arm
        p.strokeCap = Paint.Cap.ROUND
        p.style = Paint.Style.STROKE
        p.color = 0x24000000
        p.strokeWidth = r * 0.032f
        val sx = r * 0.035f
        val sy = r * 0.05f
        c.drawLine(px + sx, py - r * 0.08f + sy, ex + sx, ey + sy, p)
        c.drawLine(ex + sx, ey + sy, tx + sx, ty + sy, p)
        // counterweight
        p.style = Paint.Style.FILL
        p.color = white
        val cw = RectF(px - r * 0.055f, py - r * 0.3f, px + r * 0.055f, py - r * 0.12f)
        c.drawRoundRect(cw, r * 0.03f, r * 0.03f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.006f; p.color = edge
        c.drawRoundRect(cw, r * 0.03f, r * 0.03f, p)
        // arm tube: outline first, then white
        p.color = edge
        p.strokeWidth = r * 0.03f
        c.drawLine(px, py - r * 0.1f, ex, ey, p)
        c.drawLine(ex, ey, tx, ty, p)
        p.color = white
        p.strokeWidth = r * 0.022f
        c.drawLine(px, py - r * 0.1f, ex, ey, p)
        c.drawLine(ex, ey, tx, ty, p)
        // headshell
        c.save()
        c.rotate(22f, tx, ty)
        val hs = RectF(tx - r * 0.06f, ty - r * 0.03f, tx + r * 0.06f, ty + r * 0.15f)
        p.style = Paint.Style.FILL
        p.color = 0x22000000
        c.drawRoundRect(RectF(hs.left + sx * 0.6f, hs.top + sy * 0.6f, hs.right + sx * 0.6f, hs.bottom + sy * 0.6f), r * 0.025f, r * 0.025f, p)
        p.color = white
        c.drawRoundRect(hs, r * 0.025f, r * 0.025f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.006f; p.color = edge
        c.drawRoundRect(hs, r * 0.025f, r * 0.025f, p)
        // finger lift
        p.strokeWidth = r * 0.014f
        p.color = white
        c.drawLine(hs.right - r * 0.01f, hs.top + r * 0.05f, hs.right + r * 0.07f, hs.top + r * 0.02f, p)
        // stylus
        p.style = Paint.Style.FILL
        p.color = 0xFF3A3A3A.toInt()
        c.drawRoundRect(RectF(tx - r * 0.02f, hs.bottom - r * 0.035f, tx + r * 0.02f, hs.bottom + r * 0.005f), r * 0.008f, r * 0.008f, p)
        c.restore()
        c.restore()
        // pivot cap
        p.style = Paint.Style.FILL
        p.color = white
        c.drawCircle(px, py, r * 0.07f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.006f; p.color = edge
        c.drawCircle(px, py, r * 0.07f, p)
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

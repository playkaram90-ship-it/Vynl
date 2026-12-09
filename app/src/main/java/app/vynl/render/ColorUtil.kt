package app.vynl.render

import android.graphics.Bitmap
import android.graphics.Color

object ColorUtil {
    /** Picks a lively representative colour from album art. */
    fun dominant(bitmap: Bitmap?, fallback: Int = 0xFF3A2A1A.toInt()): Int {
        if (bitmap == null || bitmap.isRecycled) return fallback
        return runCatching {
            val small = Bitmap.createScaledBitmap(bitmap, 16, 16, true)
            val hsv = FloatArray(3)
            var best = fallback
            var bestScore = -1f
            var rs = 0L; var gs = 0L; var bs = 0L
            for (y in 0 until 16) for (x in 0 until 16) {
                val px = small.getPixel(x, y)
                rs += Color.red(px); gs += Color.green(px); bs += Color.blue(px)
                Color.colorToHSV(px, hsv)
                if (hsv[2] < 0.2f) continue
                val score = hsv[1] * 0.7f + hsv[2] * 0.3f
                if (score > bestScore) { bestScore = score; best = px }
            }
            if (bestScore < 0.25f) Color.rgb((rs / 256).toInt(), (gs / 256).toInt(), (bs / 256).toInt()) else best
        }.getOrDefault(fallback)
    }

    /** Darkens a colour so white text stays readable on it. */
    fun darkTint(color: Int, value: Float = 0.28f): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(color, hsv)
        hsv[1] = (hsv[1] * 0.8f).coerceAtMost(0.75f)
        hsv[2] = value
        return Color.HSVToColor(hsv)
    }
}

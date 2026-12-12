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

    /** Up to [n] distinct prominent colours of the image, most prominent first. */
    fun palette(bitmap: Bitmap?, n: Int = 3): List<Int> {
        if (bitmap == null || bitmap.isRecycled) return emptyList()
        return runCatching {
            val small = Bitmap.createScaledBitmap(bitmap, 24, 24, true)
            val hsv = FloatArray(3)
            // buckets: 12 hues x 2 brightness + 3 greys
            val counts = IntArray(27)
            val sums = Array(27) { LongArray(3) }
            for (y in 0 until 24) for (x in 0 until 24) {
                val px = small.getPixel(x, y)
                Color.colorToHSV(px, hsv)
                val b = when {
                    hsv[1] < 0.18f || hsv[2] < 0.12f -> 24 + when { hsv[2] < 0.35f -> 0; hsv[2] < 0.75f -> 1; else -> 2 }
                    else -> ((hsv[0] / 30f).toInt() % 12) * 2 + if (hsv[2] < 0.55f) 0 else 1
                }
                counts[b]++
                sums[b][0] += Color.red(px).toLong(); sums[b][1] += Color.green(px).toLong(); sums[b][2] += Color.blue(px).toLong()
            }
            counts.indices.filter { counts[it] > 8 }.sortedByDescending { counts[it] }.take(n).map { i ->
                Color.rgb((sums[i][0] / counts[i]).toInt(), (sums[i][1] / counts[i]).toInt(), (sums[i][2] / counts[i]).toInt())
            }
        }.getOrDefault(emptyList())
    }

    /**
     * The most luminous colour of the image: bright and saturated (for glows, the light behind the play
     * button). Greys and near-black are skipped; a grey cover gives a soft warm white.
     */
    fun brightest(bitmap: Bitmap?, fallback: Int = 0xFFFFE2B8.toInt()): Int {
        if (bitmap == null || bitmap.isRecycled) return fallback
        return runCatching {
            val small = Bitmap.createScaledBitmap(bitmap, 20, 20, true)
            val hsv = FloatArray(3)
            var best = fallback
            var bestScore = -1f
            for (y in 0 until 20) for (x in 0 until 20) {
                val px = small.getPixel(x, y)
                Color.colorToHSV(px, hsv)
                if (hsv[2] < 0.35f || hsv[1] < 0.22f) continue
                val score = hsv[2] * 0.6f + hsv[1] * 0.4f
                if (score > bestScore) { bestScore = score; best = px }
            }
            if (bestScore < 0f) fallback else {
                // lift it a bit so it really glows
                Color.colorToHSV(best, hsv)
                hsv[2] = maxOf(hsv[2], 0.92f)
                hsv[1] = hsv[1].coerceAtMost(0.85f)
                Color.HSVToColor(hsv)
            }
        }.getOrDefault(fallback)
    }

    fun saturation(color: Int): Float {
        val hsv = FloatArray(3); Color.colorToHSV(color, hsv); return hsv[1]
    }

    /** Soft pastel version of a colour, used as a light backdrop. */
    fun pastel(color: Int): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(color, hsv)
        hsv[1] = (hsv[1] * 0.38f).coerceAtMost(0.32f)
        hsv[2] = 0.9f
        return Color.HSVToColor(hsv)
    }

    fun isLight(color: Int): Boolean =
        (0.2126f * Color.red(color) + 0.7152f * Color.green(color) + 0.0722f * Color.blue(color)) / 255f > 0.6f
}

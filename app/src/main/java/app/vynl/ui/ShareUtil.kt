package app.vynl.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import app.vynl.data.VinylDesign
import app.vynl.music.Track
import app.vynl.render.ColorUtil
import app.vynl.render.VinylRenderer
import java.io.File

object ShareUtil {
    /** Builds a 1080x1350 "now spinning" card and opens the share sheet. */
    fun shareNowPlaying(context: Context, design: VinylDesign, track: Track?) {
        val w = 1080
        val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val accent = ColorUtil.dominant(track?.art)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        p.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), ColorUtil.darkTint(accent, 0.45f), 0xFF0E0E10.toInt(), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null

        val discSize = 860
        val disc = VinylRenderer.renderDisc(discSize, design, track?.art, track?.title)
        val frame = VinylRenderer.renderFrame(disc, VinylRenderer.renderSheen(discSize), 0f)
        c.drawBitmap(frame, (w - discSize) / 2f, 110f, p)

        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 58f
        }
        c.drawText(fit(track?.title ?: "Vynl", tp, w - 120f), w / 2f, 1080f, tp)
        tp.typeface = Typeface.DEFAULT
        tp.textSize = 42f
        tp.color = 0xCCFFFFFF.toInt()
        c.drawText(fit(track?.artist ?: "", tp, w - 120f), w / 2f, 1145f, tp)
        tp.textSize = 30f
        tp.color = 0x88FFFFFF.toInt()
        tp.letterSpacing = 0.3f
        c.drawText("NOW SPINNING · VYNL", w / 2f, 1270f, tp)

        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "vynl_now_spinning.png")
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(context, context.packageName + ".share", file)
        val text = track?.let { "🎶 ${it.title} – ${it.artist}" } ?: "🎶 Vynl"
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Teilen"))
    }

    private fun fit(text: String, p: Paint, max: Float): String {
        if (p.measureText(text) <= max) return text
        var t = text
        while (t.isNotEmpty() && p.measureText("$t…") > max) t = t.dropLast(1)
        return "$t…"
    }
}

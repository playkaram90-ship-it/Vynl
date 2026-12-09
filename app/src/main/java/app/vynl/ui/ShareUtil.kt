package app.vynl.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.FileProvider
import app.vynl.data.BgMode
import app.vynl.data.VinylDesign
import app.vynl.music.Track
import app.vynl.render.ColorUtil
import app.vynl.render.VinylRenderer
import java.io.File

object ShareUtil {
    /** Builds a 1080x1350 "now spinning" card and opens the share sheet. */
    fun shareNowPlaying(context: Context, design: VinylDesign, track: Track?, bgMode: BgMode = BgMode.COVER_LIGHT) {
        val w = 1080
        val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val bg = backdropColor(bgMode, track?.art)
        val light = ColorUtil.isLight(bg)
        c.drawColor(bg)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val sceneW = 1000
        val sceneH = 640
        val l = VinylRenderer.sceneLayout(sceneW.toFloat(), sceneH.toFloat())
        val disc = VinylRenderer.renderDisc((l.r * 2).toInt(), design, track?.art, track?.title, track?.artist)
        val scene = VinylRenderer.renderScene(sceneW, sceneH, disc, track?.art, 35f, null, armStyle = app.vynl.data.Prefs.settings.value.tonearmStyle, sheen = app.vynl.data.Prefs.settings.value.sheen)
        c.drawBitmap(scene, (w - sceneW) / 2f, 260f, p)

        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (light) 0xFF1A1A1A.toInt() else 0xFFFFFFFF.toInt()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textSize = 60f
        }
        c.drawText(fit(track?.title ?: "Vinyla", tp, w - 120f), w / 2f, 1040f, tp)
        tp.typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        tp.textSize = 42f
        tp.alpha = 200
        c.drawText(fit(track?.artist ?: "", tp, w - 120f), w / 2f, 1105f, tp)
        tp.typeface = Typeface.DEFAULT
        tp.textSize = 28f
        tp.alpha = 130
        tp.letterSpacing = 0.3f
        c.drawText("NOW SPINNING · VYNL", w / 2f, 1270f, tp)

        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "vynl_now_spinning.png")
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(context, context.packageName + ".share", file)
        val text = track?.let { "${it.title} – ${it.artist}" } ?: "Vinyla"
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

package app.vynl

import androidx.test.core.app.ApplicationProvider
import app.vynl.data.Looks
import app.vynl.data.Prefs
import app.vynl.data.TvLink
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import android.os.Looper

/** The TV takes over the style the phone sends. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TvLinkTest {
    @Test fun styleFromPhone() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        Prefs.update { it.copy(showClock = true, showLyrics = true, rpm = 45f) }
        val code = Looks.encode(Looks.snapshot(ctx, "Vom Handy", freezeLive = false), withPictures = false)
        Prefs.update { it.copy(showClock = false, showLyrics = false, rpm = 33f) }

        val answer = TvLink.handle(JSONObject().put("type", "look").put("code", code).put("pics", false))
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(answer.optBoolean("ok"))
        val s = Prefs.settings.value
        assertTrue(s.showClock && s.showLyrics)
        assertEquals(45f, s.rpm)
    }

    /** A gallery photo from the phone becomes the TV's background; later only its key comes and the TV keeps it. */
    @Test fun photoFromPhone() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        app.vynl.data.PhotoBg.init(ctx)
        val bmp = android.graphics.Bitmap.createBitmap(64, 40, android.graphics.Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF3366CC.toInt()) }
        val jpeg = java.io.ByteArrayOutputStream().also { bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
        val code = Looks.encode(Looks.snapshot(ctx, "x", freezeLive = false), withPictures = false)
        val m = JSONObject().put("type", "look").put("code", code).put("photoKey", "0|123|1").put("pz", 1.5).put("px", 0.2).put("py", 0.0)
            .put("photo", android.util.Base64.encodeToString(jpeg, android.util.Base64.NO_WRAP))
        TvLink.handle(m)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(app.vynl.data.PhotoBg.PHONE_SLOT, app.vynl.data.PhotoBg.current)
        assertEquals(1.5f, app.vynl.data.PhotoBg.zoom())
        // next time without the picture: the TV says it has it
        val a = TvLink.handle(JSONObject().put("type", "hello"))
        assertEquals("0|123|1", a.optString("photoKey"))
    }

    @Test fun lyricsFromPhone() {
        Prefs.update { it.copy(showLyrics = false) }
        TvLink.handle(JSONObject().put("type", "cmd").put("c", "lyrics"))
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(Prefs.settings.value.showLyrics)
    }
}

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

    @Test fun lyricsFromPhone() {
        Prefs.update { it.copy(showLyrics = false) }
        TvLink.handle(JSONObject().put("type", "cmd").put("c", "lyrics"))
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(Prefs.settings.value.showLyrics)
    }
}

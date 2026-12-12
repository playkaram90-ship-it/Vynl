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
    // ---------------------------------------------------------------- "Geräte verbinden"

    private fun art(): android.graphics.Bitmap =
        android.graphics.Bitmap.createBitmap(500, 500, android.graphics.Bitmap.Config.ARGB_8888).apply { eraseColor(0xFFCC3366.toInt()) }

    /** Every answer says what plays here, which kind of device this is, and the cover only when asked and new. */
    @Test fun answerCarriesSongAndCover() {
        app.vynl.music.MediaHub.setStateForTest(app.vynl.music.PlayerState(
            track = app.vynl.music.Track("Get Lucky", "Daft Punk", "", 248_000, art()), isPlaying = false, positionMs = 61_000,
            updateTime = android.os.SystemClock.elapsedRealtime(), appLabel = "Spotify", hasPermission = true))
        val a = TvLink.handle(JSONObject().put("type", "hello").put("art", true))
        assertEquals("Get Lucky", a.optString("title"))
        assertEquals(61_000L, a.optLong("pos"))
        assertEquals(248_000L, a.optLong("dur"))
        assertEquals("phone", a.optString("kind"))
        assertTrue(a.optString("id").isNotBlank())
        assertTrue("cover goes along", a.optString("art").isNotBlank())
        // the asker already has this cover: not again
        val b = TvLink.handle(JSONObject().put("type", "hello").put("art", true).put("artKey", a.optString("artKey")))
        assertTrue(!b.has("art"))
    }

    /** Found devices: not this one, TVs first; the first TV is taken by itself like before, phones are not. */
    @Test fun foundDevices() {
        ApplicationProvider.getApplicationContext<android.content.Context>()
        TvLink.resetForTest()
        TvLink.found("Vinyla – Ich", "10.0.0.9", 1, "phone", TvLink.myId)
        TvLink.found("Vinyla – Saras Handy", "10.0.0.5", 4001, "phone", "aaa")
        assertEquals(null, TvLink.chosen)
        TvLink.found("Vinyla – Wohnzimmer", "10.0.0.7", 4002, null, null) // an older TV says nothing about itself
        TvLink.found("Vinyla – Laptop", "10.0.0.8", 4003, "pc", "ccc")
        val list = TvLink.screens.value
        assertEquals(listOf("Saras Handy", "Wohnzimmer", "Laptop"), list.map { it.label })
        assertEquals(TvLink.Kind.TV, list[1].kind)
        assertEquals("Vinyla – Wohnzimmer", TvLink.chosen)
        TvLink.choose("Vinyla – Laptop")
        assertEquals(TvLink.Kind.PC, TvLink.target()?.kind)
        TvLink.resetForTest()
    }

    /** Someone says hello with "glow": this device shows who connected. */
    @Test fun helloGlows() {
        TvLink.resetForTest()
        TvLink.handle(JSONObject().put("type", "hello").put("glow", true).put("from", "Laptop").put("kind", "pc"))
        val g = TvLink.greet.value
        assertEquals("Laptop", g?.name)
        assertEquals(TvLink.Kind.PC, g?.kind)
    }

    /** "Musik überall": the other device's song (with its cover) becomes this device's song. */
    @Test fun followShowsOtherDevicesSong() {
        TvLink.resetForTest()
        val jpeg = java.io.ByteArrayOutputStream().also { art().compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, it) }.toByteArray()
        TvLink.setFollow(true)
        TvLink.take(JSONObject().put("ok", true).put("playing", true).put("title", "Blinding Lights").put("artist", "The Weeknd")
            .put("app", "Spotify").put("pos", 30_000).put("dur", 200_000).put("artKey", "the weeknd|blinding lights")
            .put("art", android.util.Base64.encodeToString(jpeg, android.util.Base64.NO_WRAP)).put("kind", "pc").put("name", "Laptop"))
        shadowOf(Looper.getMainLooper()).idle()
        val st = app.vynl.music.MediaHub.state.value
        assertEquals("Blinding Lights", st.track?.title)
        assertTrue(st.track?.art != null)
        assertTrue(st.isPlaying)
        assertTrue(app.vynl.music.MediaHub.fromDevice)
        assertEquals("Laptop · Spotify", st.appLabel)
        // the next answer without a cover keeps the one we have
        TvLink.take(JSONObject().put("playing", false).put("title", "Blinding Lights").put("artKey", "the weeknd|blinding lights").put("dur", 200_000))
        assertTrue(TvLink.tvState.value?.art != null)
        TvLink.setFollow(false)
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(!app.vynl.music.MediaHub.fromDevice)
        TvLink.resetForTest()
    }

    /** A style from the PC says who sent it; an absolute seek is understood. */
    @Test fun seekToAndOldMessagesStillWork() {
        val a = TvLink.handle(JSONObject().put("type", "cmd").put("c", "seekTo").put("ms", 12_000))
        assertTrue(a.optBoolean("ok"))
        // the old phone app sends exactly this - must keep working
        val b = TvLink.handle(JSONObject().put("type", "hello"))
        assertTrue(b.optBoolean("ok") && b.has("playing"))
    }
}

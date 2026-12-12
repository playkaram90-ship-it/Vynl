package app.vynl

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.SystemClock
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertTrue
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.geometry.Offset
import app.vynl.data.Presets
import app.vynl.data.Prefs
import app.vynl.data.Settings
import app.vynl.music.MediaHub
import app.vynl.music.PlayerState
import app.vynl.music.Track
import app.vynl.render.VinylRenderer
import app.vynl.ui.DesignScreen
import app.vynl.ui.NowPlayingScreen
import app.vynl.ui.SettingsScreen
import app.vynl.ui.StatsScreen
import app.vynl.ui.VynlTheme
import app.vynl.data.StatsStore
import org.junit.Rule
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import org.junit.Test
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.assertTextEquals
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
@org.robolectric.annotation.LooperMode(org.robolectric.annotation.LooperMode.Mode.PAUSED)
class ScreenshotTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val out = File(System.getProperty("user.dir"), "build/screens").apply { mkdirs() }

    init {
        // screenshots are drawn in software: no live blur and no shaders there - show the dense glass
        // the app uses where blur is not available (that is also close to how the blurred glass reads)
        app.vynl.ui.glass.GlassCaps.forceSimple = true
        app.vynl.ui.PreviewSpin.on = false
    }

    private fun fakeArt(): Bitmap {
        val b = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint().apply { shader = LinearGradient(0f, 0f, 400f, 400f, 0xFFE94057.toInt(), 0xFF8A2387.toInt(), Shader.TileMode.CLAMP) }
        c.drawRect(0f, 0f, 400f, 400f, p)
        p.shader = null; p.color = 0xFFF27121.toInt()
        c.drawCircle(200f, 200f, 110f, p)
        return b
    }

    private fun blueArt(): Bitmap {
        val b = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawColor(0xFF4FB3E8.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val r = java.util.Random(3)
        repeat(40) {
            p.color = listOf(0xFFE8412C, 0xFF1D3F8F, 0xFFF4C430, 0xFF2E9E6A, 0xFFFFFFFF)[it % 5].toInt()
            c.drawCircle(r.nextFloat() * 400, 60 + r.nextFloat() * 300, 10 + r.nextFloat() * 40, p)
        }
        p.color = 0xFF1D3F8F.toInt(); p.textSize = 34f; p.isFakeBoldText = true
        c.drawText("DIASPORA", 30f, 45f, p)
        return b
    }

    private fun greyArt(): Bitmap {
        val b = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawColor(0xFFEDEBE6.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = 0xFF222222.toInt(); p.textSize = 44f; p.letterSpacing = 0.2f
        c.drawText("EMAHOY", 40f, 120f, p); c.drawText("TSEGE", 40f, 175f, p); c.drawText("MARIAM", 40f, 230f, p)
        p.color = 0xFF777777.toInt(); c.drawRect(250f, 40f, 360f, 170f, p)
        return b
    }

    private var lastPlaying: PlayerState? = null
    private var lastSettings: Settings? = null

    private fun playingWith(art: Bitmap, title: String, artist: String) {
        lastPlaying = null
        MediaHub.setStateForTest(
            PlayerState(
                track = Track(title, artist, "", 240_000, art),
                isPlaying = true, positionMs = 30_000, updateTime = SystemClock.elapsedRealtime(),
                packageName = "x", appLabel = "YouTube Music", hasPermission = true, canSeek = true,
            ),
        )
        lastPlaying = MediaHub.state.value
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun showcaseTabletBlue() { playingWith(blueArt(), "Edlarean Moonrise", "Barry Walker Jr."); shoot("showcase_tablet_blue") { app.vynl.ui.ShowcaseScreen() } }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun showcaseTabletGrey() { playingWith(greyArt(), "The Homeless Wanderer", "Emahoy Tsege Mariam Gebru"); shoot("showcase_tablet_grey") { app.vynl.ui.ShowcaseScreen() } }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun showcaseTabletDarkTitle() {
        playingWith(fakeArt(), "Midnight Drive", "The Neon Lights")
        Prefs.update { it.copy(bgMode = app.vynl.data.BgMode.COVER_DARK, showTitle = true) }
        shoot("showcase_tablet_dark") { app.vynl.ui.ShowcaseScreen() }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun showcaseControls() {
        playingWith(blueArt(), "Edlarean Moonrise", "Barry Walker Jr.")
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(2500)
        compose.onRoot().performTouchInput { click(center) }
        compose.mainClock.advanceTimeBy(1000)
        compose.activityRule.scenario.onActivity { a ->
            val v = a.window.decorView
            val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            v.draw(Canvas(b)); save(b, "showcase_controls")
        }
    }

    /** Deko-Modus "Mini-Pille": small pill at the bottom, the scene stays clear; tapping it shows all buttons. */
    @Test fun decoPill() {
        playingWith(blueArt(), "Edlarean Moonrise", "Barry Walker Jr.")
        Prefs.update { it.withDefaultLayout().copy(showLyrics = false, decoConsole = app.vynl.data.DecoConsole.PILL) }
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(2500)
        Thread.sleep(500); compose.mainClock.advanceTimeBy(600)
        shootNow("deco_pill")
        compose.onNodeWithTag("microPill").assertExists()
        // quiet after 4 s
        compose.mainClock.advanceTimeBy(5000)
        shootNow("deco_pill_faded")
        compose.onAllNodesWithTag("btn_Alle Knöpfe").onFirst().performClick()
        compose.mainClock.advanceTimeBy(900)
        compose.onNodeWithTag("bar_Gestalten").assertExists()
        compose.onNodeWithTag("decoTransport").assertExists()
        shootNow("deco_pill_open")
        Prefs.update { Settings() }
    }

    /** Deko-Modus "Frei": the console floats and can be dragged; it snaps and remembers the place. */
    @Test fun decoFree() {
        playingWith(blueArt(), "Edlarean Moonrise", "Barry Walker Jr.")
        Prefs.update { it.withDefaultLayout().copy(showLyrics = false, decoConsole = app.vynl.data.DecoConsole.FREE) }
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(2500)
        Thread.sleep(500); compose.mainClock.advanceTimeBy(600)
        shootNow("deco_free")
        val y0 = Prefs.settings.value.consoleY
        // drag it by the grab line at the top up into the upper part of the screen
        compose.onNodeWithTag("freeConsole").performTouchInput {
            down(Offset(centerX, 12f)); moveBy(Offset(0f, -40f)); repeat(10) { moveBy(Offset(-20f, -60f)) }; up()
        }
        compose.mainClock.advanceTimeBy(1200)
        shootNow("deco_free_moved")
        assertTrue("console moved up", Prefs.settings.value.consoleY < y0 - 0.1f)
        Prefs.update { Settings() }
    }

    /** Deko-Modus "Unsichtbar": a tap shows nothing, holding shows the buttons. */
    @Test fun decoHidden() {
        playingWith(blueArt(), "Edlarean Moonrise", "Barry Walker Jr.")
        Prefs.update { it.withDefaultLayout().copy(showLyrics = false, decoConsole = app.vynl.data.DecoConsole.HIDDEN) }
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(1500)
        Thread.sleep(500); compose.mainClock.advanceTimeBy(600)
        shootNow("deco_hidden_hint")
        compose.mainClock.advanceTimeBy(5000)
        compose.onRoot().performTouchInput { click(center) }
        compose.mainClock.advanceTimeBy(1000)
        compose.onAllNodesWithTag("bar_Gestalten").assertCountEquals(0)
        compose.onRoot().performTouchInput { longClick(center) }
        compose.mainClock.advanceTimeBy(1000)
        compose.onNodeWithTag("bar_Gestalten").assertExists()
        Prefs.update { Settings() }
    }

    /** Studio tab "Knöpfe": choose how the buttons show up. */
    @Test fun consolePanel() {
        playingWith(blueArt(), "Edlarean Moonrise", "Barry Walker Jr.")
        Prefs.update { it.withDefaultLayout().copy(showLyrics = false) }
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(2500)
        compose.onRoot().performTouchInput { click(center) }
        compose.mainClock.advanceTimeBy(800)
        compose.onNodeWithTag("bar_Gestalten").performClick()
        compose.mainClock.advanceTimeBy(700)
        // the tab may sit outside the visible part of the tab bar: press it through its click action
        compose.onNodeWithTag("tab_Knöpfe").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        compose.mainClock.advanceTimeBy(700)
        compose.onNodeWithTag("console_PILL").performClick()
        compose.mainClock.advanceTimeBy(600)
        assertTrue(Prefs.settings.value.decoConsole == app.vynl.data.DecoConsole.PILL)
        Thread.sleep(500); compose.mainClock.advanceTimeBy(600)
        shootNow("console_panel")
        Prefs.update { Settings() }
    }

    /** Bewegter Hintergrund "Farbfluss": soft colour clouds from the cover behind the record (no shader in tests = fallback). */
    @Test fun meshBackground() {
        playingWith(blueArt(), "Edlarean Moonrise", "Barry Walker Jr.")
        Prefs.update { it.withDefaultLayout().copy(showLyrics = false, bgMode = app.vynl.data.BgMode.MESH) }
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(2500)
        Thread.sleep(500); compose.mainClock.advanceTimeBy(600)
        shootNow("bg_mesh")
        Prefs.update { Settings() }
    }

    /** Hintergrund panel with the live tiles; Farbfluss chosen shows its own slider. */
    @Test fun backgroundPanelLive() {
        playingWith(blueArt(), "Edlarean Moonrise", "Barry Walker Jr.")
        Prefs.update { it.withDefaultLayout().copy(showLyrics = false, bgMode = app.vynl.data.BgMode.MESH) }
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(2500)
        compose.onRoot().performTouchInput { click(center) }
        compose.mainClock.advanceTimeBy(800)
        compose.onNodeWithTag("bar_Gestalten").performClick()
        compose.mainClock.advanceTimeBy(700)
        compose.onNodeWithTag("tab_Hintergrund").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        compose.mainClock.advanceTimeBy(900)
        Thread.sleep(500); compose.mainClock.advanceTimeBy(600)
        shootNow("bg_panel_live")
        Prefs.update { Settings() }
    }

    /** Fernseher (1080p): first the plain record, then OK on the remote, then one step right with the arrow key. */
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    fun tvRemote() {
        playingWith(blueArt(), "Edlarean Moonrise", "Barry Walker Jr.")
        Prefs.update { it.copy(showLyrics = false) }
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(2500)
        Thread.sleep(500); compose.mainClock.advanceTimeBy(600)
        shootNow("tv_plain")
        compose.activityRule.scenario.onActivity { a -> org.junit.Assert.assertTrue(app.vynl.ui.Tv.isTv(a)) }
        compose.onRoot().performKeyInput { pressKey(androidx.compose.ui.input.key.Key.DirectionCenter) }
        compose.mainClock.advanceTimeBy(1000)
        compose.onRoot().performKeyInput { pressKey(androidx.compose.ui.input.key.Key.DirectionRight) }
        compose.mainClock.advanceTimeBy(600)
        shootNow("tv_controls")
        // OK showed the buttons with "Gestalten" chosen, the arrow moved on to "Überrasch mich"
        compose.onNode(androidx.compose.ui.test.hasTestTag("bar_Überrasch mich") and androidx.compose.ui.test.isFocused()).assertExists()
        compose.activityRule.scenario.onActivity { a -> a.onBackPressedDispatcher.onBackPressed() }
        compose.mainClock.advanceTimeBy(600)
        compose.onRoot().performKeyInput { pressKey(androidx.compose.ui.input.key.Key.DirectionDown) }
        compose.mainClock.advanceTimeBy(1500)
        shootNow("tv_lyrics")
    }

    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvLyrics() { tvLyricsShot("tv_lyrics_ltr") }

    @Test @Config(qualifiers = "ar-ldrtl-w960dp-h540dp-land-television-xhdpi")
    fun tvLyricsArabicTv() { tvLyricsShot("tv_lyrics_rtl") }

    @Test @Config(qualifiers = "ar-ldrtl-w960dp-h540dp-land-television-xhdpi")
    fun tvLyricsArabicSong() {
        playingAt(fakeArt(), "تملي معاك", "عمرو دياب", 12_600)
        Prefs.update { it.copy(showLyrics = true, lyricsOnly = false) }
        val lrc = "[00:05.00]تملي معاك ولو حتى بعيد عني\n[00:09.00]في قلبي هواك\n[00:11.00]تملي معاك تملي في بالي وفي قلبي\n" +
            "[00:16.00]ولا بنساك\n[00:19.00]تملي واحشني لو حتى بتبقى وياي"
        app.vynl.lyrics.LyricsRepo.setForTest("عمرو دياب|تملي معاك", app.vynl.lyrics.LyricsState.Synced(app.vynl.lyrics.LyricsRepo.parseLrc(lrc)))
        shoot("tv_lyrics_rtl_arabic") { app.vynl.ui.ShowcaseScreen() }
    }

    private fun tvLyricsShot(name: String) {
        playingAt(blueArt(), "Get Lucky", "Daft Punk", 12_600)
        Prefs.update { it.copy(showLyrics = true, lyricsOnly = false) }
        app.vynl.lyrics.LyricsRepo.setForTest("daft punk|get lucky", lyricsSample())
        shoot(name) { app.vynl.ui.ShowcaseScreen() }
    }

    /** Über YouTube legen: the window comes, OK pauses (goes to the music app), Back takes it away again. */
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvOverlay() {
        playingWith(blueArt(), "Edlarean Moonrise", "Barry Walker Jr.")
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        app.vynl.ui.TvOverlay.show(ctx)
        org.junit.Assert.assertTrue(app.vynl.ui.TvOverlay.isShowing)
        val v = app.vynl.ui.TvOverlay.viewForTest!!
        org.robolectric.shadows.ShadowLooper.idleMainLooper(3, java.util.concurrent.TimeUnit.SECONDS)
        v.measure(android.view.View.MeasureSpec.makeMeasureSpec(1920, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(1080, android.view.View.MeasureSpec.EXACTLY))
        v.layout(0, 0, 1920, 1080)
        org.robolectric.shadows.ShadowLooper.idleMainLooper(1, java.util.concurrent.TimeUnit.SECONDS)
        val b = Bitmap.createBitmap(1920, 1080, Bitmap.Config.ARGB_8888); v.draw(Canvas(b)); save(b, "tv_overlay")
        Prefs.update { it.copy(showLyrics = false) }
        v.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_DPAD_DOWN))
        org.junit.Assert.assertTrue(Prefs.settings.value.showLyrics)
        v.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_BACK))
        org.junit.Assert.assertFalse(app.vynl.ui.TvOverlay.isShowing)
        org.junit.Assert.assertNull(app.vynl.ui.TvOverlay.viewForTest)
    }

    /** YouTube plays (seen over the link): Vinyla lies on top by itself; Back = away for this song; the next song brings it back. */
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvAutoOverlay() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        org.robolectric.shadows.ShadowSettings.setCanDrawOverlays(true)
        Prefs.update { it.copy(tvOverlay = true) }
        val ov = app.vynl.ui.TvOverlay
        ov.hide(); ov.appInFront = false
        fun feed(json: String) = app.vynl.music.YtLounge.parseChunks(listOf((json.length + 1).toString(), json).iterator())
        feed("""[[1,["nowPlaying",{"videoId":"song1","currentTime":"30","duration":"200","state":"1","listId":"RDabc"}]]]""")
        ov.onYoutubeChanged(ctx)
        org.junit.Assert.assertFalse(ov.isShowing) // not at once
        org.robolectric.shadows.ShadowLooper.idleMainLooper(2500, java.util.concurrent.TimeUnit.MILLISECONDS)
        org.junit.Assert.assertTrue(ov.isShowing)
        ov.viewForTest!!.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_BACK))
        org.junit.Assert.assertFalse(ov.isShowing)
        ov.onYoutubeChanged(ctx)
        org.robolectric.shadows.ShadowLooper.idleMainLooper(2500, java.util.concurrent.TimeUnit.MILLISECONDS)
        org.junit.Assert.assertFalse("stays away for this song", ov.isShowing)
        feed("""[[2,["nowPlaying",{"videoId":"song2","currentTime":"0","duration":"180","state":"1","listId":"RDabc"}]]]""")
        ov.onYoutubeChanged(ctx)
        org.robolectric.shadows.ShadowLooper.idleMainLooper(2500, java.util.concurrent.TimeUnit.MILLISECONDS)
        org.junit.Assert.assertTrue("next song: back on top", ov.isShowing)
        // the link that reopens YouTube on the song (when it was left after all)
        org.junit.Assert.assertEquals("https://www.youtube.com/watch?v=song2&t=95s&list=RDabc", app.vynl.music.YtLounge.watchUrl("song2", 95_400))
        ov.hide()
        // second way: the YouTube app itself reports the song to the system
        // (the test has no real music app, so the hub's own refresh would clear the state - keep setting it)
        fun ytSession() = MediaHub.setStateForTest(PlayerState(track = Track("Ya Habibi", "Amr Diab", "", 200_000, null), isPlaying = true, positionMs = 0,
            updateTime = SystemClock.elapsedRealtime(), packageName = "com.google.android.youtube.tv", appLabel = "YouTube", hasPermission = true))
        org.robolectric.shadows.ShadowLooper.idleMainLooper(6, java.util.concurrent.TimeUnit.SECONDS)
        feed("""[[3,["onStateChange",{"state":"2","currentTime":"5"}]]]""") // the link says paused - the system report still counts
        ytSession()
        ov.onSessionPlaying(ctx, "com.google.android.youtube.tv", "Ya Habibi")
        repeat(5) { ytSession(); org.robolectric.shadows.ShadowLooper.idleMainLooper(500, java.util.concurrent.TimeUnit.MILLISECONDS) }
        org.junit.Assert.assertTrue("seen via the system: " + ov.log.value.take(4) + " state=" + MediaHub.state.value.packageName + "/" + MediaHub.state.value.isPlaying, ov.isShowing)
        ov.viewForTest!!.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_BACK))
        ov.onSessionPlaying(ctx, "com.google.android.youtube.tv", "Ya Habibi")
        org.robolectric.shadows.ShadowLooper.idleMainLooper(2500, java.util.concurrent.TimeUnit.MILLISECONDS)
        org.junit.Assert.assertFalse(ov.isShowing)
        // Spotify keeps playing in the background anyway - never covered
        ov.onSessionPlaying(ctx, "com.spotify.tv.android", "x")
        org.robolectric.shadows.ShadowLooper.idleMainLooper(2500, java.util.concurrent.TimeUnit.MILLISECONDS)
        org.junit.Assert.assertFalse(ov.isShowing)
    }

    /** Remote: once = next song (after a short wait), twice quickly = +5 s, a third press = +10 s. */
    @Test fun remoteSeek() {
        playingWith(blueArt(), "Edlarean Moonrise", "Barry Walker Jr.")
        val rs = app.vynl.ui.RemoteSeek
        rs.flash.value = null
        rs.press(1)
        org.junit.Assert.assertNull(rs.flash.value)
        org.robolectric.shadows.ShadowLooper.idleMainLooper(100, java.util.concurrent.TimeUnit.MILLISECONDS)
        rs.press(1)
        org.junit.Assert.assertEquals(1 to 5, rs.flash.value!!.let { it.first to it.second })
        org.robolectric.shadows.ShadowLooper.idleMainLooper(300, java.util.concurrent.TimeUnit.MILLISECONDS)
        rs.press(1)
        org.junit.Assert.assertEquals(1 to 10, rs.flash.value!!.let { it.first to it.second })
        org.robolectric.shadows.ShadowLooper.idleMainLooper(2, java.util.concurrent.TimeUnit.SECONDS)
        rs.press(-1); org.robolectric.shadows.ShadowLooper.idleMainLooper(100, java.util.concurrent.TimeUnit.MILLISECONDS); rs.press(-1)
        org.junit.Assert.assertEquals(-1 to 5, rs.flash.value!!.let { it.first to it.second })
    }

    private fun lyricsSample(): app.vynl.lyrics.LyricsState {
        val json = javaClass.classLoader!!.getResource("lrclib_get_lucky.json")!!.readText()
        return app.vynl.lyrics.LyricsRepo.parse(org.json.JSONObject(json))
    }

    @Test fun lyricsParser() {
        val st = lyricsSample()
        check(st is app.vynl.lyrics.LyricsState.Synced) { "expected synced, got $st" }
        val lines = st.lines
        check(lines.size > 30) { "too few lines: ${lines.size}" }
        check(lines.first().timeMs == 30_640L) { "first line at ${lines.first().timeMs}" }
        check(lines.first().text == "Like the legend of the phoenix, huh")
        check(lines.zipWithNext().all { (a, b) -> a.timeMs <= b.timeMs })
        val multi = app.vynl.lyrics.LyricsRepo.parseLrc("[00:01.5]a\n[01:02.345][01:10.00]b\nno tag")
        check(multi.map { it.timeMs } == listOf(1500L, 62345L, 70000L)) { multi.toString() }
    }

    private fun playingAt(art: Bitmap, title: String, artist: String, pos: Long) {
        MediaHub.setStateForTest(
            PlayerState(
                track = Track(title, artist, "", 248_000, art),
                isPlaying = true, positionMs = pos, updateTime = SystemClock.elapsedRealtime(),
                packageName = "x", appLabel = "Spotify", hasPermission = true, canSeek = true,
            ),
        )
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsTablet() {
        playingAt(fakeArt(), "Get Lucky", "Daft Punk", 52_500)
        Prefs.update { it.copy(showLyrics = true, bgMode = app.vynl.data.BgMode.COVER_DARK) }
        app.vynl.lyrics.LyricsRepo.setForTest("daft punk|get lucky", lyricsSample())
        shoot("lyrics_tablet") { app.vynl.ui.ShowcaseScreen() }
    }

    @Test
    fun lyricsPhone() {
        playingAt(blueArt(), "Get Lucky", "Daft Punk", 52_500)
        Prefs.update { it.copy(showLyrics = true) }
        app.vynl.lyrics.LyricsRepo.setForTest("daft punk|get lucky", lyricsSample())
        shoot("lyrics_phone") { app.vynl.ui.ShowcaseScreen() }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun armDrag() {
        playingAt(blueArt(), "Edlarean Moonrise", "Barry Walker Jr.", 30_000)
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(3000)
        compose.onRoot().performTouchInput {
            down(Offset(995f, 541f))
            moveTo(Offset(1040f, 520f)); moveTo(Offset(1150f, 450f)); moveTo(Offset(1260f, 420f))
        }
        compose.mainClock.advanceTimeBy(300)
        compose.activityRule.scenario.onActivity { a ->
            val v = a.window.decorView
            val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            v.draw(Canvas(b)); save(b, "arm_lifted")
        }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun designPanel() {
        playingWith(blueArt(), "Edlarean Moonrise", "Barry Walker Jr.")
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(2500)
        compose.onRoot().performTouchInput { click(Offset(300f, 300f)) }
        compose.mainClock.advanceTimeBy(800)
        openCat("Platten")
        compose.mainClock.advanceTimeBy(1500)
        compose.activityRule.scenario.onActivity { a ->
            val v = a.window.decorView
            val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            v.draw(Canvas(b)); save(b, "design_panel")
        }
    }

    private fun shootRaw(name: String) { Thread.sleep(400); compose.mainClock.advanceTimeBy(500); shootNow(name) }
    private fun shootNow(name: String) = compose.activityRule.scenario.onActivity { a ->
        val v = a.window.decorView
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b)); save(b, name)
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsArabic() {
        playingAt(fakeArt(), "تملي معاك", "عمرو دياب", 12_600)
        Prefs.update { it.copy(showLyrics = true, bgMode = app.vynl.data.BgMode.COVER_DARK) }
        val lrc = "[00:05.00]تملي معاك ولو حتى بعيد عني\n[00:09.00]في قلبي هواك\n[00:11.00]تملي معاك تملي في بالي وفي قلبي\n" +
            "[00:16.00]ولا بنساك\n[00:19.00]تملي واحشني لو حتى بتبقى وياي\n[00:24.00]Habibi ya nour el ain"
        app.vynl.lyrics.LyricsRepo.setForTest("عمرو دياب|تملي معاك", app.vynl.lyrics.LyricsState.Synced(app.vynl.lyrics.LyricsRepo.parseLrc(lrc)))
        shoot("lyrics_arabic") { app.vynl.ui.ShowcaseScreen() }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun editPanel() {
        playingWith(blueArt(), "Edlarean Moonrise", "Barry Walker Jr.")
        Prefs.update { it.copy(showLyrics = false, bgMode = app.vynl.data.BgMode.COVER_LIGHT, selectedDesignId = app.vynl.data.Presets.AUTO_ID) }
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(2500)
        compose.onRoot().performTouchInput { click(Offset(300f, 300f)) }
        compose.mainClock.advanceTimeBy(800)
        openCat("Farben")
        compose.mainClock.advanceTimeBy(800)
        // drag in the colour field -> record changes live
        val tab = compose.onNodeWithText("Vinyl").fetchSemanticsNode().boundsInRoot
        val y = tab.bottom + 70f
        compose.onRoot().performTouchInput { down(Offset(tab.left + 40f, y)); moveTo(Offset(tab.left + 120f, y - 20f)); moveTo(Offset(tab.left + 230f, y - 30f)); up() }
        compose.mainClock.advanceTimeBy(1500)
        shootRaw("edit_panel")
        compose.onNodeWithText("Muster").performClick()
        compose.mainClock.advanceTimeBy(1500)
        shootRaw("edit_panel_pattern")
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun tonearmWhite() {
        playingWith(blueArt(), "Edlarean Moonrise", "Barry Walker Jr.")
        Prefs.update { it.copy(showLyrics = false, bgMode = app.vynl.data.BgMode.WHITE, selectedDesignId = app.vynl.data.Presets.AUTO_ID, tonearmStyle = app.vynl.data.TonearmStyle.WHITE) }
        shoot("tonearm_white") { app.vynl.ui.ShowcaseScreen() }
    }

    private fun amrLyrics(): app.vynl.lyrics.LyricsState {
        val lrc = "[00:05.00]وبينا معاد لو إحنا بعاد\n[00:09.00]أكيد راجع ولو بيني وبينه بلاد\n[00:13.00]وبينا معاد لو إحنا بعاد\n" +
            "[00:17.00]قصاد عيني في كل مكان\n[00:21.00]ومن تاني أكيد راجعين\n[00:25.00]أنا دايب وكلي حنين"
        return app.vynl.lyrics.LyricsState.Synced(app.vynl.lyrics.LyricsRepo.parseLrc(lrc))
    }

    private fun lyricsStyled(name: String, font: app.vynl.data.LyricsFont, mode: app.vynl.data.LyricsColorMode, arabic: Boolean) {
        if (arabic) {
            playingAt(blueArt(), "قصاد عيني", "عمرو دياب", 10_400)
            app.vynl.lyrics.LyricsRepo.setForTest("عمرو دياب|قصاد عيني", amrLyrics())
        } else {
            playingAt(blueArt(), "Get Lucky", "Daft Punk", 52_500)
            app.vynl.lyrics.LyricsRepo.setForTest("daft punk|get lucky", lyricsSample())
        }
        Prefs.update {
            it.copy(showLyrics = true, bgMode = app.vynl.data.BgMode.COVER_DARK, lyricsFont = font, lyricsColorMode = mode,
                lyricsAlign = app.vynl.data.LyricsAlign.AUTO, tonearmStyle = app.vynl.data.TonearmStyle.WHITE)
        }
        shoot(name) { app.vynl.ui.ShowcaseScreen() }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsArabicCentered() = lyricsStyled("lyrics_arabic_auto", app.vynl.data.LyricsFont.CLASSIC, app.vynl.data.LyricsColorMode.AUTO, true)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsArabicPoster() = lyricsStyled("lyrics_arabic_poster", app.vynl.data.LyricsFont.POSTER, app.vynl.data.LyricsColorMode.AUTO, true)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsArabicHand() = lyricsStyled("lyrics_arabic_hand", app.vynl.data.LyricsFont.HAND, app.vynl.data.LyricsColorMode.AUTO, true)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsPoster() = lyricsStyled("lyrics_poster", app.vynl.data.LyricsFont.POSTER, app.vynl.data.LyricsColorMode.AUTO, false)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsMarker() = lyricsStyled("lyrics_marker", app.vynl.data.LyricsFont.MARKER, app.vynl.data.LyricsColorMode.AUTO, false)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsPanel() {
        playingAt(blueArt(), "Get Lucky", "Daft Punk", 52_500)
        app.vynl.lyrics.LyricsRepo.setForTest("daft punk|get lucky", lyricsSample())
        Prefs.update { it.copy(showLyrics = true, bgMode = app.vynl.data.BgMode.COVER_DARK, lyricsFont = app.vynl.data.LyricsFont.ELEGANT, lyricsColorMode = app.vynl.data.LyricsColorMode.AUTO) }
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(2500)
        compose.onRoot().performTouchInput { click(Offset(300f, 150f)) }
        compose.mainClock.advanceTimeBy(800)
        openCat("Lyrics")
        compose.mainClock.advanceTimeBy(800)
        shootRaw("lyrics_panel")
    }

    // ---- Phase 4: lyrics stages, depth of field, Arabic font, timing, share editor ----

    private fun stageShot(name: String, stage: app.vynl.data.LyricsStage, arabic: Boolean = false, ar: app.vynl.data.ArabicFont = app.vynl.data.ArabicFont.AUTO) {
        if (arabic) {
            playingAt(blueArt(), "قصاد عيني", "عمرو دياب", 10_400)
            app.vynl.lyrics.LyricsRepo.setForTest("عمرو دياب|قصاد عيني", amrLyrics())
        } else {
            playingAt(blueArt(), "Get Lucky", "Daft Punk", 52_500)
            app.vynl.lyrics.LyricsRepo.setForTest("daft punk|get lucky", lyricsSample())
        }
        Prefs.update { Settings().copy(showLyrics = true, bgMode = app.vynl.data.BgMode.COVER_DARK, arabicFont = ar).withStage(stage) }
        shoot(name) { app.vynl.ui.ShowcaseScreen() }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsStageSubtitle() {
        stageShot("lyrics_stage_subtitle", app.vynl.data.LyricsStage.SUBTITLE)
        compose.onNodeWithTag("subtitleLyrics").assertExists()
        Prefs.update { Settings() }
    }

    @Test fun lyricsStageSubtitlePhone() {
        stageShot("lyrics_stage_subtitle_phone", app.vynl.data.LyricsStage.SUBTITLE)
        compose.onNodeWithTag("subtitleLyrics").assertExists()
        Prefs.update { Settings() }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsStagePoster() {
        stageShot("lyrics_stage_poster", app.vynl.data.LyricsStage.POSTER)
        compose.onNodeWithTag("posterLyrics").assertExists()
        Prefs.update { Settings() }
    }

    @Test fun lyricsStagePosterPhone() {
        stageShot("lyrics_stage_poster_phone", app.vynl.data.LyricsStage.POSTER)
        Prefs.update { Settings() }
    }

    @Test @Config(qualifiers = "ar-ldrtl-w1280dp-h800dp-land-mdpi")
    fun lyricsStagePosterArabic() {
        stageShot("lyrics_stage_poster_arabic", app.vynl.data.LyricsStage.POSTER, arabic = true, ar = app.vynl.data.ArabicFont.RUQAA)
        Prefs.update { Settings() }
    }

    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun lyricsStageSubtitleTv() {
        stageShot("tv_lyrics_subtitle", app.vynl.data.LyricsStage.SUBTITLE)
        Prefs.update { Settings() }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsArabicLalezar() {
        stageShot("lyrics_arabic_lalezar", app.vynl.data.LyricsStage.SIDE, arabic = true, ar = app.vynl.data.ArabicFont.LALEZAR)
        assertTrue(Prefs.settings.value.stage == app.vynl.data.LyricsStage.SIDE)
        Prefs.update { Settings() }
    }

    /** The stage switch keeps "Nur Lyrics" in step. */
    @Test fun lyricsStageSettings() {
        var s = Settings().withStage(app.vynl.data.LyricsStage.FULL)
        assertTrue(s.lyricsOnly && s.stage == app.vynl.data.LyricsStage.FULL)
        s = s.withStage(app.vynl.data.LyricsStage.POSTER)
        assertTrue(!s.lyricsOnly && s.stage == app.vynl.data.LyricsStage.POSTER)
        s = s.copy(lyricsOnly = true)
        assertTrue(s.stage == app.vynl.data.LyricsStage.FULL)
        s = s.copy(lyricsOnly = false)
        assertTrue(s.stage == app.vynl.data.LyricsStage.POSTER)
        Prefs.update { it.withStage(app.vynl.data.LyricsStage.SUBTITLE).copy(arabicFont = app.vynl.data.ArabicFont.AMIRI, lyricsDepth = false) }
        Prefs.init(androidx.test.core.app.ApplicationProvider.getApplicationContext())
        val back = Prefs.settings.value
        assertTrue("stage kept", back.lyricsStage == app.vynl.data.LyricsStage.SUBTITLE)
        assertTrue("arabic font kept", back.arabicFont == app.vynl.data.ArabicFont.AMIRI)
        assertTrue("depth kept", !back.lyricsDepth)
        Prefs.update { Settings() }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsDepthOfField() {
        playingAt(blueArt(), "Get Lucky", "Daft Punk", 52_500)
        app.vynl.lyrics.LyricsRepo.setForTest("daft punk|get lucky", lyricsSample())
        Prefs.update { Settings().copy(showLyrics = true, bgMode = app.vynl.data.BgMode.COVER_DARK, lyricsDepth = true) }
        shoot("lyrics_depth") { app.vynl.ui.ShowcaseScreen() }
        // scrolling by hand: everything sharp and readable
        compose.onRoot().performTouchInput { down(Offset(1000f, 500f)); moveBy(Offset(0f, -60f)); moveBy(Offset(0f, -60f)) }
        compose.mainClock.advanceTimeBy(400)
        shootNow("lyrics_depth_scrolling")
        compose.onRoot().performTouchInput { up() }
        Prefs.update { Settings() }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsTimingPill() {
        playingAt(blueArt(), "Get Lucky", "Daft Punk", 52_500)
        app.vynl.lyrics.LyricsRepo.setForTest("daft punk|get lucky", lyricsSample())
        Prefs.update { Settings().copy(showLyrics = true, bgMode = app.vynl.data.BgMode.COVER_DARK) }
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(2500)
        compose.onRoot().performTouchInput { click(Offset(300f, 150f)) }
        compose.mainClock.advanceTimeBy(800)
        compose.onNodeWithTag("lyricsTiming").assertExists()
        val before = app.vynl.lyrics.LyricsRepo.offset
        compose.onNodeWithTag("timingLater").performClick()
        compose.mainClock.advanceTimeBy(300)
        assertTrue("later by half a second", app.vynl.lyrics.LyricsRepo.offset == before + 500)
        compose.onNodeWithText("+0,5 s", substring = true).assertExists()
        shootRaw("lyrics_timing_pill")
        compose.onNodeWithTag("timingEarlier").performClick()
        compose.mainClock.advanceTimeBy(300)
        assertTrue("back", app.vynl.lyrics.LyricsRepo.offset == before)
        Prefs.update { Settings() }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsPanelStages() {
        playingAt(blueArt(), "Get Lucky", "Daft Punk", 52_500)
        app.vynl.lyrics.LyricsRepo.setForTest("daft punk|get lucky", lyricsSample())
        Prefs.update { Settings().copy(showLyrics = true, bgMode = app.vynl.data.BgMode.COVER_DARK) }
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(2500)
        compose.onRoot().performTouchInput { click(Offset(300f, 150f)) }
        compose.mainClock.advanceTimeBy(800)
        openCat("Lyrics")
        compose.onNodeWithText("Untertitel").performClick()
        compose.mainClock.advanceTimeBy(900)
        assertTrue(Prefs.settings.value.stage == app.vynl.data.LyricsStage.SUBTITLE)
        shootRaw("lyrics_panel_subtitle")
        compose.onNodeWithText("Schrift").performClick()
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithTag("arFont_RAKKAS").performClick()
        compose.mainClock.advanceTimeBy(500)
        assertTrue(Prefs.settings.value.arabicFont == app.vynl.data.ArabicFont.RAKKAS)
        shootRaw("lyrics_panel_arabic_font")
        Prefs.update { Settings() }
    }

    private fun grabDialog(name: String) {
        Thread.sleep(300); compose.mainClock.advanceTimeBy(400)
        val d = org.robolectric.shadows.ShadowDialog.getLatestDialog() ?: error("no dialog")
        val v = d.window!!.decorView
        val b = Bitmap.createBitmap(v.width.coerceAtLeast(1), v.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b)); save(b, name)
    }

    @Test fun lyricsShareEditor() {
        val lines = (lyricsSample() as app.vynl.lyrics.LyricsState.Synced).lines.map { it.text }.filter { it.isNotBlank() }.take(14)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            VynlTheme {
                app.vynl.ui.LyricsShareDialog(lines, 2, "Get Lucky", "Daft Punk", blueArt(), null) {}
            }
        }
        compose.mainClock.advanceTimeBy(800)
        compose.onNodeWithTag("pick_3").performClick()
        compose.onNodeWithTag("pick_4").performClick()
        compose.mainClock.advanceTimeBy(400)
        grabDialog("share_pick")
        compose.onNodeWithTag("pickNext").performClick()
        compose.mainClock.advanceTimeBy(900)
        compose.onNodeWithTag("cardPreview").assertExists()
        grabDialog("share_design")
        compose.onNodeWithTag("font_POSTER").performClick()
        compose.mainClock.advanceTimeBy(900)
        grabDialog("share_design_poster")
    }

    @Test fun lyricsCardRender() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val base = app.vynl.ui.LyricsCard.Spec(
            lines = listOf("Like the legend of the phoenix", "All ends with beginnings", "What keeps the planet spinning"),
            title = "Get Lucky", artist = "Daft Punk", font = app.vynl.data.LyricsFont.POSTER,
        )
        app.vynl.ui.LyricsCard.Look.entries.forEach { look ->
            save(app.vynl.ui.LyricsCard.render(ctx, base.copy(look = look), blueArt(), null, 1080), "card_${look.name.lowercase()}")
        }
        val ar = base.copy(lines = listOf("وبينا معاد لو إحنا بعاد", "قصاد عيني في كل مكان"), title = "قصاد عيني", artist = "عمرو دياب",
            font = app.vynl.data.LyricsFont.HAND, bg = app.vynl.ui.LyricsCard.Backdrop.GRADIENT)
        val b = app.vynl.ui.LyricsCard.render(ctx, ar, blueArt(), null, 1080)
        assertTrue("9:16", b.width == 1080 && b.height == 1920)
        save(b, "card_arabic")
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun tonearms() {
        compose.setContent {
            VynlTheme {
                androidx.compose.foundation.layout.Row(androidx.compose.ui.Modifier.background(androidx.compose.ui.graphics.Color(0xFFE9E4DC))) {
                    app.vynl.data.TonearmStyle.entries.forEach { s -> app.vynl.ui.TonearmPreview(s, androidx.compose.ui.Modifier.size(androidx.compose.ui.unit.Dp(300f))) }
                }
            }
        }
        compose.waitForIdle()
        shootNow("tonearms")
    }

    private fun armShot(style: app.vynl.data.TonearmStyle, bg: app.vynl.data.BgMode) {
        playingWith(blueArt(), "Edlarean Moonrise", "Barry Walker Jr.")
        Prefs.update { it.copy(showLyrics = false, bgMode = bg, selectedDesignId = app.vynl.data.Presets.AUTO_ID, tonearmStyle = style) }
        shoot("tonearm_${style.name.lowercase()}") { app.vynl.ui.ShowcaseScreen() }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun tonearmChrome() = armShot(app.vynl.data.TonearmStyle.CHROME, app.vynl.data.BgMode.COVER_DARK)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun tonearmWood() = armShot(app.vynl.data.TonearmStyle.WOOD, app.vynl.data.BgMode.WHITE)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun tonearmGold() = armShot(app.vynl.data.TonearmStyle.BLACK_GOLD, app.vynl.data.BgMode.COVER_LIGHT)

    private fun designShot(id: String, bg: app.vynl.data.BgMode, arm: app.vynl.data.TonearmStyle, sheen: Float) {
        playingWith(greyArt(), "Midnight Drive", "Vynl")
        Prefs.update { it.copy(showLyrics = false, bgMode = bg, selectedDesignId = id, tonearmStyle = arm, sheen = sheen) }
        shoot("design_$id") { app.vynl.ui.ShowcaseScreen() }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun floralScene() = designShot("preset_floral", app.vynl.data.BgMode.WHITE, app.vynl.data.TonearmStyle.WOOD, 0.7f)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lilyScene() = designShot("preset_lily", app.vynl.data.BgMode.BLACK, app.vynl.data.TonearmStyle.CHROME, 0.7f)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun espressoScene() = designShot("preset_espresso", app.vynl.data.BgMode.COVER_LIGHT, app.vynl.data.TonearmStyle.CHROME, 0.9f)

    @Test
    fun showcasePhone() { playingWith(blueArt(), "Edlarean Moonrise", "Barry Walker Jr."); shoot("showcase_phone") { app.vynl.ui.ShowcaseScreen() } }

    private fun grab(name: String) = compose.activityRule.scenario.onActivity { a ->
        val v = a.window.decorView
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b)); save(b, name)
    }

    private fun save(b: Bitmap, name: String) = File(out, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }


    private fun pinkArt(): Bitmap {
        val b = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(0f, 0f, 0f, 400f, 0xFFFFB3CF.toInt(), 0xFFE0457B.toInt(), Shader.TileMode.CLAMP) }
        c.drawRect(0f, 0f, 400f, 400f, p)
        p.shader = null; p.color = 0xFFFFFFFF.toInt(); p.textSize = 40f; p.isFakeBoldText = true
        c.drawText("BLOSSOM", 40f, 360f, p)
        return b
    }

    private fun purpleArt(): Bitmap {
        val b = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawColor(0xFF2B1640.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val r = java.util.Random(11)
        repeat(18) {
            p.color = listOf(0xFF9B5DE5, 0xFFF15BB5, 0xFF6A4C93)[it % 3].toInt(); p.alpha = 150
            c.drawCircle(r.nextFloat() * 400, r.nextFloat() * 400, 30 + r.nextFloat() * 70, p)
        }
        return b
    }

    private fun greenArt(): Bitmap {
        val b = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawColor(0xFF1E6F5C.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFA7E3C8.toInt() }
        c.drawRect(60f, 60f, 340f, 340f, p)
        p.color = 0xFF29BB89.toInt(); c.drawCircle(200f, 200f, 100f, p)
        return b
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun crate() = crateShot("crate", 0f)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun cratePulled() = crateShot("crate_pulled", 1f)

    @Test
    fun cratePhone() = crateShot("crate_phone", 0f)

    @Test
    fun crateQueue() {
        app.vynl.music.SongQueue.clear()
        crateShot("crate_queue_before", 0f)
        compose.onNodeWithTag("crateQueue").performClick()
        compose.waitForIdle()
        assertTrue("queued", app.vynl.music.SongQueue.items.value.size == 1)
        shootRaw("crate_queue")
        // near the end of the current song the queued one starts and leaves the list
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        val st = MediaHub.state.value
        val d = st.track!!.durationMs
        app.vynl.music.SongQueue.onTick(compose.activity, st.copy(isPlaying = true, positionMs = d - 1500, updateTime = SystemClock.elapsedRealtime()))
        assertTrue("started next", app.vynl.music.SongQueue.items.value.isEmpty())
        app.vynl.music.SongQueue.clear()
    }

    private fun shelfItems(): List<app.vynl.ui.ShelfItem> {
        val arts = listOf(fakeArt(), blueArt(), pinkArt(), null, purpleArt(), greyArt(), greenArt(), fakeArt(), null, blueArt())
        val names = listOf("Midnight Drive" to "The Neon Lights", "Edlarean Moonrise" to "Barry Walker Jr.", "Blossom" to "Lena Rose",
            "Get Lucky" to "Daft Punk", "Purple Haze" to "Nova", "Wanderer" to "Emahoy Tsege", "Green Light" to "Lorde", "Sunset" to "Kavinsky",
            "قصاد عيني" to "عمرو دياب", "Diaspora" to "Unknown", "Instant Crush" to "Daft Punk", "Ribs" to "Lorde")
        return names.mapIndexed { i, (t, a) ->
            val art = arts[i % arts.size]
            val dom = art?.let { app.vynl.render.ColorUtil.dominant(it) }
            val hsv = FloatArray(3).also { if (dom != null) android.graphics.Color.colorToHSV(dom, it) }
            app.vynl.ui.ShelfItem(app.vynl.data.SongStat(t, a, listOf(64, 31, 22, 14, 11, 9, 7, 30, 52, 5, 3, 12)[i], 40L * 200_000L), art, if (dom == null || hsv[1] < 0.12f) -1f else hsv[0], hsv[2])
        }
    }

    @Test
    fun shelfPhone() {
        compose.setContent { VynlTheme { app.vynl.ui.ShelfContent(shelfItems(), onClose = {}) } }
        shootRaw("shelf_phone")
        compose.onNodeWithTag("shelfSort_ARTIST").performClick(); compose.waitForIdle()
        shootRaw("shelf_artist")
        compose.onNodeWithTag("shelfSort_COLOR").performClick(); compose.waitForIdle()
        shootRaw("shelf_color")
        compose.onNodeWithTag("shelfSort_TOP").performClick(); compose.waitForIdle()
        compose.onNodeWithTag("podium_0").performClick()
        compose.mainClock.advanceTimeBy(2500)
        shootRaw("shelf_pulled")
        compose.onNodeWithTag("shelfPlay").assertExists()
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun shelfTablet() {
        compose.setContent { VynlTheme { app.vynl.ui.ShelfContent(shelfItems(), onClose = {}) } }
        shootRaw("shelf_tablet")
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun dreamMode() {
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { Settings().copy(bgMode = app.vynl.data.BgMode.AURORA, selectedDesignId = "preset_auto_floral") }
        val now = SystemClock.elapsedRealtime()
        app.vynl.music.SleepTimer.setDreamForTest(app.vynl.music.SleepTimer.Dream(now - 20 * 60_000L, now + 10 * 60_000L))
        shoot("dream_mid") { app.vynl.ui.ShowcaseScreen() }
        app.vynl.music.SleepTimer.cancel()
        Prefs.update { Settings() }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun dreamDone() {
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { Settings().copy(bgMode = app.vynl.data.BgMode.AURORA, selectedDesignId = "preset_auto_floral") }
        val now = SystemClock.elapsedRealtime()
        app.vynl.music.SleepTimer.setDreamForTest(app.vynl.music.SleepTimer.Dream(now - 30 * 60_000L, now, done = true))
        shoot("dream_done") { app.vynl.ui.ShowcaseScreen() }
        app.vynl.music.SleepTimer.cancel()
        Prefs.update { Settings() }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun colorSourceSwitch() {
        app.vynl.data.PhotoBg.set(fakePhoto())
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { Settings().copy(bgMode = app.vynl.data.BgMode.PHOTO, selectedDesignId = "preset_auto_floral") }
        manualShot("color_source", listOf(" Hintergrund"))
        Prefs.update { it.copy(bgMode = app.vynl.data.BgMode.PHOTO, autoMatch = true) }
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithText("Cover").performClick(); compose.mainClock.advanceTimeBy(300)
        assertTrue("colours from cover", Prefs.settings.value.colorFromCover)
        Prefs.update { Settings() }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun looksSaveShareApply() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        // look 1: karaoke lyrics, own record with glitter
        val mine = app.vynl.data.VinylDesign(name = "Rosa", style = app.vynl.data.VinylStyle.entries[2], accent1 = 0xFFFF4F8B.toInt(), glitter = 0.6f)
        app.vynl.data.DesignStore.save(mine)
        Prefs.update { Settings().copy(selectedDesignId = mine.id, lyricsMode = app.vynl.data.LyricsMode.KARAOKE, showClock = true, rpm = 45f) }
        app.vynl.data.Looks.save(ctx, "Sonntagabend")
        Prefs.update { Settings().copy(selectedDesignId = "preset_auto_floral", lyricsMode = app.vynl.data.LyricsMode.KINO) }
        app.vynl.data.Looks.save(ctx, "Kino-Nacht")
        // share code round trip, also hidden inside a chat message
        val look = app.vynl.data.Looks.looks.value.first { it.name == "Sonntagabend" }
        val code = app.vynl.data.Looks.encode(look)
        val back = app.vynl.data.Looks.decode("Hey schau mal 😍\n$code\nliebe Grüße")
        assertTrue("decodes", back != null && back.name == "Sonntagabend" && back.design != null)
        assertTrue("broken code", app.vynl.data.Looks.decode("VINYLA1:kaputt") == null)
        // the device keeps its own things
        Prefs.update { it.copy(orientation = app.vynl.data.Orientation.LANDSCAPE) }
        val orient = Prefs.settings.value.orientation
        app.vynl.data.Looks.apply(ctx, back!!)
        val s = Prefs.settings.value
        assertTrue("applied", s.lyricsMode == app.vynl.data.LyricsMode.KARAOKE && s.showClock && s.rpm == 45f && s.selectedDesignId == mine.id)
        assertTrue("device stays", s.orientation == orient)
        Prefs.update { Settings().copy(selectedDesignId = mine.id) }
        manualShot("looks_panel", listOf("Meine Stile"))
        compose.onNodeWithTag("look_Kino-Nacht").performClick(); compose.mainClock.advanceTimeBy(500)
        assertTrue("tap puts look on", Prefs.settings.value.lyricsMode == app.vynl.data.LyricsMode.KINO)
        // change something, then ⟳ twice: the look keeps the new state (same name, same place)
        Prefs.update { it.copy(rpm = 78f) }
        val click = androidx.compose.ui.semantics.SemanticsActions.OnClick
        compose.onAllNodesWithTag("lookUpdate")[0].performSemanticsAction(click); compose.mainClock.advanceTimeBy(300)
        shootRaw("looks_panel_update")
        compose.onAllNodesWithTag("lookUpdate")[0].performSemanticsAction(click); compose.mainClock.advanceTimeBy(300)
        val kino = app.vynl.data.Looks.looks.value.first()
        assertTrue("updated", kino.name == "Kino-Nacht" && kino.settings.optJSONObject("rpm")?.optDouble("v") == 78.0)
        assertTrue("still two", app.vynl.data.Looks.looks.value.size == 2)
        Prefs.update { Settings() }
    }

    /** Phone: the song buttons are small and follow the "Größe" setting. */
    @Test fun showcaseControlsPhone() {
        playingWith(blueArt(), "Edlarean Moonrise", "Barry Walker Jr.")
        Prefs.update { it.withDefaultLayout().copy(showLyrics = false) }
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(2500)
        compose.onRoot().performTouchInput { click(center) }
        compose.mainClock.advanceTimeBy(1000)
        Thread.sleep(500); compose.mainClock.advanceTimeBy(600)
        shootNow("showcase_controls_phone")
        val h1 = compose.onNodeWithTag("decoTransport").fetchSemanticsNode().size.height
        Prefs.update { it.copy(consoleScale = 0.7f) }
        compose.mainClock.advanceTimeBy(600)
        shootNow("showcase_controls_phone_small")
        val h2 = compose.onNodeWithTag("decoTransport").fetchSemanticsNode().size.height
        assertTrue("smaller with Größe", h2 < h1)
        Prefs.update { Settings() }
    }

    private fun nightShot(name: String, morph: Long?) {
        playingWith(blueArt(), "Midnight Drive", "The Neon Lights")
        Prefs.update { Settings().copy(showClock = true, clockPos = app.vynl.data.ClockPos.TOP_RIGHT, clockFont = app.vynl.data.ClockFont.entries[1]) }
        val keep = MediaHub.state.value
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(2600)
        MediaHub.setStateForTest(keep.copy(updateTime = SystemClock.elapsedRealtime()))
        app.vynl.ui.NightClock.show()
        compose.mainClock.advanceTimeBy(morph ?: 2500)
        Thread.sleep(1500); compose.mainClock.advanceTimeBy(16)
        shootRaw(name)
        if (morph == null) {
            compose.onNodeWithTag("nightClock").performClick(); compose.mainClock.advanceTimeBy(1200)
            assertTrue("tap wakes", !app.vynl.ui.NightClock.on.value)
        }
        app.vynl.ui.NightClock.hide()
        Prefs.update { Settings() }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun nightClockDoubleTap() {
        playingWith(blueArt(), "Midnight Drive", "The Neon Lights")
        Prefs.update { Settings().copy(showClock = true, clockPos = app.vynl.data.ClockPos.TOP_RIGHT) }
        val keep = MediaHub.state.value
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(2600)
        MediaHub.setStateForTest(keep.copy(updateTime = SystemClock.elapsedRealtime()))
        compose.mainClock.advanceTimeBy(300)
        val pos = MediaHub.state.value.positionMs
        // the clock sits top right: 1280 wide, about 1100..1250 x 20..150
        compose.onRoot().performTouchInput { click(Offset(1150f, 70f)); advanceEventTime(120); click(Offset(1150f, 70f)) }
        compose.mainClock.advanceTimeBy(1600)
        assertTrue("double tap on the clock starts the Nachtuhr", app.vynl.ui.NightClock.on.value)
        assertTrue("no seeking", kotlin.math.abs(MediaHub.state.value.positionMs - pos) < 3000)
        app.vynl.ui.NightClock.hide()
        Prefs.update { Settings() }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun nightClockTablet() = nightShot("night_clock_tablet", null)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun nightClockMorph() = nightShot("night_clock_morph", 520)

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun nightClockPhone() = nightShot("night_clock_phone", null)

    private fun crateShot(name: String, pulled: Float) {
        val arts = listOf(fakeArt(), blueArt(), pinkArt(), null, purpleArt(), greyArt(), greenArt(), fakeArt(), null, blueArt())
        val recs = listOf("Midnight Drive" to "The Neon Lights", "Edlarean Moonrise" to "Barry Walker Jr.", "Blossom" to "Lena Rose",
            "Get Lucky" to "Daft Punk", "Purple Haze" to "Nova", "The Homeless Wanderer" to "Emahoy Tsege Mariam Gebru",
            "Green Light" to "Lorde", "Sunset" to "Kavinsky", "قصاد عيني" to "عمرو دياب", "Diaspora" to "Unknown").let { base ->
                base + base.map { it.first + " II" to it.second } }.map { app.vynl.ui.CrateRecord(it.first, it.second) }
        compose.setContent {
            VynlTheme {
                app.vynl.ui.CrateContent(recs, loader = { r -> arts[recs.indexOf(r) % arts.size] }, onClose = {}, onSearch = {}, onPlay = { "" },
                    onQueue = { r -> app.vynl.music.SongQueue.add(r.title, r.artist); "Auf der Warteliste ✓" },
                    startIndex = 7, pulledPreview = pulled)
            }
        }
        shootRaw(name)
    }

    private fun autoDesign(name: String, id: String, art: Bitmap, bg: app.vynl.data.BgMode) {
        playingWith(art, "Blossom", "Lena Rose")
        Prefs.update { it.copy(showLyrics = false, bgMode = bg, selectedDesignId = id, tonearmStyle = app.vynl.data.TonearmStyle.CHROME, sheen = 0.7f) }
        shoot(name) { app.vynl.ui.ShowcaseScreen() }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun autoFloralPink() = autoDesign("auto_floral_pink", "preset_auto_floral", pinkArt(), app.vynl.data.BgMode.COVER_LIGHT)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun autoFloralBlue() = autoDesign("auto_floral_blue", "preset_auto_lily", blueArt(), app.vynl.data.BgMode.COVER_DARK)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun autoSmoke() = autoDesign("auto_smoke", "preset_auto_smoke", purpleArt(), app.vynl.data.BgMode.COVER_DARK)

    private fun lyricsModeShot(name: String, mode: app.vynl.data.LyricsMode, only: Boolean, arabic: Boolean) {
        if (arabic) {
            playingAt(blueArt(), "قصاد عيني", "عمرو دياب", 10_400)
            app.vynl.lyrics.LyricsRepo.setForTest("عمرو دياب|قصاد عيني", amrLyrics())
        } else {
            playingAt(purpleArt(), "Get Lucky", "Daft Punk", 52_500)
            app.vynl.lyrics.LyricsRepo.setForTest("daft punk|get lucky", lyricsSample())
        }
        Prefs.update {
            it.copy(showLyrics = true, bgMode = app.vynl.data.BgMode.COVER_DARK, lyricsFont = app.vynl.data.LyricsFont.POSTER,
                lyricsColorMode = app.vynl.data.LyricsColorMode.AUTO, lyricsMode = mode, lyricsOnly = only)
        }
        shoot(name) { app.vynl.ui.ShowcaseScreen() }
        Prefs.update { it.copy(lyricsMode = app.vynl.data.LyricsMode.LIST, lyricsOnly = false) }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsFocus() = lyricsModeShot("lyrics_focus", app.vynl.data.LyricsMode.FOCUS, false, false)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsOnlyFocus() = lyricsModeShot("lyrics_only_focus", app.vynl.data.LyricsMode.FOCUS, true, false)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsOnlyArabic() = lyricsModeShot("lyrics_only_arabic", app.vynl.data.LyricsMode.FOCUS, true, true)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsOnlyPop() = lyricsModeShot("lyrics_only_pop", app.vynl.data.LyricsMode.POP, true, false)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsOnlyWave() = lyricsModeShot("lyrics_only_wave", app.vynl.data.LyricsMode.WAVE, true, false)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsWaveBeside() = lyricsModeShot("lyrics_wave", app.vynl.data.LyricsMode.WAVE, false, false)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsOnlyStory() = lyricsModeShot("lyrics_only_story", app.vynl.data.LyricsMode.STORY, true, false)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsStoryArabic() = lyricsModeShot("lyrics_story_arabic", app.vynl.data.LyricsMode.STORY, false, true)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsOnlyType() = lyricsModeShot("lyrics_only_type", app.vynl.data.LyricsMode.TYPE, true, false)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsTypeArabic() = lyricsModeShot("lyrics_type_arabic", app.vynl.data.LyricsMode.TYPE, true, true)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsOnlyKaraoke() = lyricsModeShot("lyrics_only_karaoke", app.vynl.data.LyricsMode.KARAOKE, true, false)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsKaraokeArabic() = lyricsModeShot("lyrics_karaoke_arabic", app.vynl.data.LyricsMode.KARAOKE, false, true)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsOnlyList() = lyricsModeShot("lyrics_only_list", app.vynl.data.LyricsMode.LIST, true, false)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsOnlyKino() = lyricsModeShot("lyrics_only_kino", app.vynl.data.LyricsMode.KINO, true, false)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsOnlyFall() = lyricsModeShot("lyrics_only_fall", app.vynl.data.LyricsMode.FALL, true, false)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsOnlyDecode() = lyricsModeShot("lyrics_only_decode", app.vynl.data.LyricsMode.DECODE, true, false)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsOnlyDecodeArabic() = lyricsModeShot("lyrics_only_decodearabic", app.vynl.data.LyricsMode.DECODE, true, true)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsOnlyCollage() = lyricsModeShot("lyrics_only_collage", app.vynl.data.LyricsMode.COLLAGE, true, false)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsOnlyCollageBeside() = lyricsModeShot("lyrics_only_collagebeside", app.vynl.data.LyricsMode.COLLAGE, false, false)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsOnlyKinoArabic() = lyricsModeShot("lyrics_only_kinoarabic", app.vynl.data.LyricsMode.KINO, false, true)


    private fun layoutShot(name: String, f: (Prefs.() -> Unit)? = null, block: (app.vynl.data.Settings) -> app.vynl.data.Settings) {
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { block(it.withDefaultLayout().copy(showLyrics = false, bgMode = app.vynl.data.BgMode.COVER_DARK,
            selectedDesignId = "preset_auto_floral", tonearmStyle = app.vynl.data.TonearmStyle.CHROME, coverFrame = app.vynl.data.CoverFrame.NONE)) }
        shoot(name) { app.vynl.ui.ShowcaseScreen() }
        Prefs.update { it.withDefaultLayout().copy(coverFrame = app.vynl.data.CoverFrame.NONE) }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun layoutOnTopWood() = layoutShot("layout_ontop_wood") { it.copy(discOnTop = true, discOut = 0.55f, discScale = 1.05f, coverFrame = app.vynl.data.CoverFrame.WOOD) }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun layoutTiltedGold() = layoutShot("layout_tilted_gold") { it.copy(coverTilt = -6f, discOut = 0.6f, coverFrame = app.vynl.data.CoverFrame.GOLD) }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun layoutBigMosaic() = layoutShot("layout_big_mosaic") { it.copy(discOnTop = true, discOut = 0.62f, discScale = 1.32f, coverScale = 0.8f, coverTilt = 4f, coverFrame = app.vynl.data.CoverFrame.MOSAIC) }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun layoutGalleryMetal() = layoutShot("layout_gallery") { it.copy(coverFrame = app.vynl.data.CoverFrame.GALLERY, sceneY = -0.05f) }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun layoutMetal() = layoutShot("layout_metal") { it.copy(coverFrame = app.vynl.data.CoverFrame.METAL, coverTilt = 3f) }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun layoutPanel() {
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { it.withDefaultLayout().copy(showLyrics = false, bgMode = app.vynl.data.BgMode.COVER_DARK, selectedDesignId = "preset_auto_floral") }
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(2500)
        compose.onRoot().performTouchInput { click(Offset(300f, 150f)) }
        compose.mainClock.advanceTimeBy(800)
        openCat("Layout")
        compose.mainClock.advanceTimeBy(900)
        shootRaw("layout_panel")
    }

    private fun customTitle() = Settings().withDefaultLayout().copy(
        showLyrics = false, bgMode = app.vynl.data.BgMode.COVER_DARK, selectedDesignId = "preset_auto_floral",
        songInfo = app.vynl.data.SongInfo.CUSTOM, songFont = app.vynl.data.TitleFont.POSTER,
        songColorA = 0xFF7CF2C8.toInt(), songColorB = 0xFFFFD166.toInt(), songGradient = true, songScale = 1.3f,
    )

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun songTitleCustom() {
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { customTitle() }
        shoot("song_title_custom") { app.vynl.ui.ShowcaseScreen() }
        compose.onNodeWithTag("songInfo").assertExists()
        Prefs.update { Settings() }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun songTitleCustomArabic() {
        playingWith(blueArt(), "قصاد عيني", "عمرو دياب")
        Prefs.update { customTitle().copy(songGradient = false, songFont = app.vynl.data.TitleFont.HAND, arabicFont = app.vynl.data.ArabicFont.RUQAA) }
        shoot("song_title_custom_arabic") { app.vynl.ui.ShowcaseScreen() }
        Prefs.update { Settings() }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun songTitleEditor() {
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { customTitle().copy(songInfo = app.vynl.data.SongInfo.GRADIENT) }
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(2500)
        compose.onRoot().performTouchInput { click(Offset(300f, 150f)) }
        compose.mainClock.advanceTimeBy(800)
        openCat("Layout")
        compose.mainClock.advanceTimeBy(900)
        compose.onNodeWithText("Eigene").performClick()
        compose.mainClock.advanceTimeBy(600)
        assertTrue(Prefs.settings.value.songInfo == app.vynl.data.SongInfo.CUSTOM)
        compose.onNodeWithTag("songFont_MARKER").assertExists()
        shootRaw("song_title_editor")
        Prefs.update { Settings() }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun designPicker() {
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { it.withDefaultLayout().copy(showLyrics = false, bgMode = app.vynl.data.BgMode.COVER_DARK, selectedDesignId = "preset_auto_floral") }
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(2500)
        compose.onRoot().performTouchInput { click(Offset(300f, 150f)) }
        compose.mainClock.advanceTimeBy(800)
        openCat("Platten")
        compose.mainClock.advanceTimeBy(900)
        Thread.sleep(1500); compose.mainClock.advanceTimeBy(600)
        shootRaw("design_picker")
    }

    private fun cleanLyrics(name: String, mode: app.vynl.data.LyricsMode, font: app.vynl.data.LyricsFont, scale: Float) {
        playingAt(blueArt(), "قصاد عيني", "عمرو دياب", 11_800)
        app.vynl.lyrics.LyricsRepo.setForTest("عمرو دياب|قصاد عيني", amrLyrics())
        Prefs.update {
            it.withDefaultLayout().copy(showLyrics = true, bgMode = app.vynl.data.BgMode.COVER_DARK, lyricsFont = font, lyricsOnly = false,
                lyricsColorMode = app.vynl.data.LyricsColorMode.AUTO, lyricsMode = mode, lyricsFill = app.vynl.data.LyricsFill.CLEAN, lyricsScale = scale,
                selectedDesignId = "preset_floral")
        }
        shoot(name) { app.vynl.ui.ShowcaseScreen() }
        Prefs.update { it.copy(lyricsMode = app.vynl.data.LyricsMode.LIST, lyricsScale = 1f) }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsCleanList() = cleanLyrics("lyrics_clean_list", app.vynl.data.LyricsMode.LIST, app.vynl.data.LyricsFont.HAND, 1.2f)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsCleanFocus() = cleanLyrics("lyrics_clean_focus", app.vynl.data.LyricsMode.FOCUS, app.vynl.data.LyricsFont.ELEGANT, 1.2f)


    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun backgroundScenes() {
        // every painted background with the record on top, in a 3-column sheet
        val modes = app.vynl.data.BgMode.entries.filter { it.textured }
        val sheet = Bitmap.createBitmap(3 * 640, ((modes.size + 2) / 3) * 400, Bitmap.Config.ARGB_8888)
        val c = Canvas(sheet)
        modes.forEachIndexed { i, m ->
            val bg = app.vynl.render.Backdrops.render(m, 640, 400, if (i % 2 == 0) purpleArt() else blueArt())!!
            c.drawBitmap(bg, (i % 3) * 640f, (i / 3) * 400f, null)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (app.vynl.render.ColorUtil.isLight(app.vynl.render.Backdrops.tone(m, null))) 0xFF222222.toInt() else 0xFFFFFFFF.toInt(); textSize = 30f; isFakeBoldText = true }
            c.drawText(m.label, (i % 3) * 640f + 24f, (i / 3) * 400f + 48f, p)
        }
        save(sheet, "backgrounds")
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun bgWood() = bgShot("bg_wood", app.vynl.data.BgMode.WOOD)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun bgAurora() = bgShot("bg_aurora", app.vynl.data.BgMode.AURORA)

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun bgMarble() = bgShot("bg_marble", app.vynl.data.BgMode.MARBLE)

    private fun bgShot(name: String, m: app.vynl.data.BgMode) {
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { it.withDefaultLayout().copy(showLyrics = false, bgMode = m, selectedDesignId = "preset_auto_floral", tonearmStyle = app.vynl.data.TonearmStyle.CHROME) }
        shoot(name) { app.vynl.ui.ShowcaseScreen() }
        Prefs.update { it.copy(bgMode = app.vynl.data.BgMode.COVER_LIGHT) }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun backgroundPanel() {
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { it.withDefaultLayout().copy(showLyrics = false, bgMode = app.vynl.data.BgMode.AURORA, selectedDesignId = "preset_auto_floral") }
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(2500)
        compose.onRoot().performTouchInput { click(Offset(300f, 150f)) }
        compose.mainClock.advanceTimeBy(800)
        openCat("Hintergrund")
        compose.mainClock.advanceTimeBy(900)
        Thread.sleep(2500); compose.mainClock.advanceTimeBy(1000)
        shootRaw("background_panel")
        Prefs.update { it.copy(bgMode = app.vynl.data.BgMode.COVER_LIGHT) }
    }


    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsPanelCustomColor() {
        playingAt(blueArt(), "Get Lucky", "Daft Punk", 52_500)
        app.vynl.lyrics.LyricsRepo.setForTest("daft punk|get lucky", lyricsSample())
        Prefs.update { it.withDefaultLayout().copy(showLyrics = true, lyricsOnly = false, bgMode = app.vynl.data.BgMode.COVER_DARK, lyricsColorMode = app.vynl.data.LyricsColorMode.CUSTOM) }
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(2500)
        compose.onRoot().performTouchInput { click(Offset(300f, 150f)) }
        compose.mainClock.advanceTimeBy(800)
        openCat("Lyrics")
        compose.mainClock.advanceTimeBy(800)
        compose.onNodeWithText("Farbe").performClick()
        compose.mainClock.advanceTimeBy(800)
        shootRaw("lyrics_panel_color")
        Prefs.update { it.copy(lyricsColorMode = app.vynl.data.LyricsColorMode.AUTO) }
    }


    @Test
    fun controlsPhone() {
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { it.withDefaultLayout().copy(showLyrics = true, bgMode = app.vynl.data.BgMode.AURORA, selectedDesignId = "preset_auto_floral") }
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(2500)
        compose.onRoot().performTouchInput { click(Offset(200f, 300f)) }
        compose.mainClock.advanceTimeBy(900)
        Thread.sleep(1500); compose.mainClock.advanceTimeBy(600)
        shootRaw("controls_phone")
        Prefs.update { it.copy(bgMode = app.vynl.data.BgMode.COVER_LIGHT, showLyrics = false) }
    }


    /** Opens a design area of the studio: the "Gestalten" button, then its tab. */
    private fun openCat(name: String) {
        if (compose.onAllNodesWithTag("tab_$name").fetchSemanticsNodes().isEmpty()) {
            compose.onNodeWithTag("bar_Gestalten").performClick()
            compose.mainClock.advanceTimeBy(700)
        }
        compose.onNodeWithTag("tab_$name").performClick()
        compose.mainClock.advanceTimeBy(700)
    }

    private fun manualShot(name: String, open: List<String> = emptyList()) {
        val keep = lastPlaying ?: MediaHub.state.value
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(300)
        MediaHub.setStateForTest(keep.copy(updateTime = SystemClock.elapsedRealtime())) // the activity's onResume may have reset it
        compose.mainClock.advanceTimeBy(2300)
        MediaHub.setStateForTest(keep.copy(updateTime = SystemClock.elapsedRealtime()))
        compose.mainClock.advanceTimeBy(300)
        if (open.isNotEmpty()) {
            compose.onRoot().performTouchInput { click(Offset(300f, 150f)) }
            compose.mainClock.advanceTimeBy(800)
            val cats = mapOf("Meine Stile" to "Meine Stile", " Uhr" to "Uhr", " Effekte" to "Licht", " Hintergrund" to "Hintergrund", "Hintergrund" to "Hintergrund", " Lyrics" to "Lyrics")
            open.forEach { item ->
                val cat = cats[item]
                if (cat != null) openCat(cat) else compose.onNodeWithText(item).performClick()
                compose.mainClock.advanceTimeBy(700)
            }
        }
        Thread.sleep(2500); compose.mainClock.advanceTimeBy(900)
        shootRaw(name)
        lastSettings = Prefs.settings.value
        Prefs.update { Settings() }
        app.vynl.music.SleepTimer.cancel()
    }

    // ---------------------------------------------------------------- Phase 6: moods, hairline, glass widget, living room

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun vibeWarmVinyl() {
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        app.vynl.lyrics.LyricsRepo.setForTest("lena rose|blossom", lyricsSample())
        Prefs.update { app.vynl.data.Vibe.WARM_VINYL.apply(Settings()) }
        assertTrue(app.vynl.data.Vibe.of(Prefs.settings.value) == app.vynl.data.Vibe.WARM_VINYL)
        manualShot("vibe_warm_vinyl")
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun vibeArabic() {
        playingAt(blueArt(), "قصاد عيني", "عمرو دياب", 10_400)
        app.vynl.lyrics.LyricsRepo.setForTest("عمرو دياب|قصاد عيني", amrLyrics())
        Prefs.update { app.vynl.data.Vibe.ARABIC.apply(Settings()) }
        manualShot("vibe_arabic")
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun vibeMinimalGlassHairline() {
        playingWith(blueArt(), "Edlarean Moonrise", "Barry Walker Jr.")
        Prefs.update { app.vynl.data.Vibe.MINIMAL_GLASS.apply(Settings()).copy(showLyrics = false, vizStrength = 1f) }
        assertTrue(Prefs.settings.value.visualizer == app.vynl.data.Visualizer.HAIRLINE)
        manualShot("vibe_minimal_glass")
    }

    /** Settings: the four mood tiles - one tap puts a whole mood on. */
    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun vibesInSettings() {
        playing()
        Prefs.update { app.vynl.data.Vibe.LIQUID_NIGHT.apply(it) }
        shoot("vibes_settings") { SettingsScreen() }
        compose.onNodeWithTag("vibe_WARM_VINYL").performClick()
        compose.mainClock.advanceTimeBy(500)
        assertTrue(Prefs.settings.value.bgMode == app.vynl.data.BgMode.WOOD)
        assertTrue(app.vynl.data.Vibe.of(Prefs.settings.value) == app.vynl.data.Vibe.WARM_VINYL)
        shootRaw("vibes_settings_warm")
        Prefs.update { Settings() }
    }

    /** Lyrics widget as frosted glass: the home screen shines through. */
    @Test fun lyricsWidgetGlass() {
        playingWith(blueArt(), "Get Lucky", "Daft Punk")
        app.vynl.lyrics.LyricsRepo.setForTest("daft punk|get lucky", lyricsSample())
        MediaHub.setStateForTest(MediaHub.state.value.copy(positionMs = 75_000, updateTime = SystemClock.elapsedRealtime()))
        Prefs.update { it.copy(lyricsWidgetBg = 3) }
        widgetShot(4, 340, 175, "widget_lyrics_glass")
        Prefs.update { Settings() }
    }

    /** TV: the "Wohnzimmer" layout - big record, big lyrics, big clock. */
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun livingRoomTv() {
        playingAt(pinkArt(), "Get Lucky", "Daft Punk", 52_500)
        app.vynl.lyrics.LyricsRepo.setForTest("daft punk|get lucky", lyricsSample())
        Prefs.update { Settings().copy(showLyrics = true, bgMode = app.vynl.data.BgMode.COVER_DARK, discOnTop = false, discOut = 0.7f, discScale = 1.12f,
            coverScale = 0.92f, lyricsWidth = 0.5f, lyricsScale = 1.3f, showClock = true, clockPos = app.vynl.data.ClockPos.TOP_RIGHT, clockScale = 1.25f) }
        manualShot("living_room_tv")
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun clockNeon() {
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { Settings().copy(bgMode = app.vynl.data.BgMode.NEON, selectedDesignId = "preset_auto_floral", showClock = true,
            clockEffect = app.vynl.data.ClockEffect.NEON, clockFont = app.vynl.data.ClockFont.HAND, clockColorMode = app.vynl.data.ClockColor.CUSTOM,
            clockColor = 0xFFFF2BD6.toInt(), visualizer = app.vynl.data.Visualizer.BARS) }
        manualShot("clock_neon")
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun clockWinter() {
        playingWith(blueArt(), "Edlarean Moonrise", "Barry Walker Jr.")
        Prefs.update { Settings().copy(bgMode = app.vynl.data.BgMode.WINTER, selectedDesignId = "preset_lily_night", showClock = true,
            clockEffect = app.vynl.data.ClockEffect.REFLECT, clockFont = app.vynl.data.ClockFont.THIN, clockPos = app.vynl.data.ClockPos.TOP_CENTER,
            visualizer = app.vynl.data.Visualizer.GLOW, dust = 0.8f, coverFrame = app.vynl.data.CoverFrame.WOOD) }
        manualShot("clock_winter")
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun clockRainLyrics() {
        playingAt(purpleArt(), "Midnight Rain", "Nova", 9_400)
        val lrc = "[00:05.00]Drops are running down the glass\n[00:09.00]Every light outside is gold\n[00:13.00]Hold me while the city sleeps\n[00:17.00]Stay until the night is old"
        app.vynl.lyrics.LyricsRepo.setForTest("nova|midnight rain", app.vynl.lyrics.LyricsState.Synced(app.vynl.lyrics.LyricsRepo.parseLrc(lrc)))
        Prefs.update { Settings().copy(bgMode = app.vynl.data.BgMode.RAIN, selectedDesignId = "preset_auto_smoke", showLyrics = true, showClock = true,
            clockEffect = app.vynl.data.ClockEffect.GRADIENT, clockFont = app.vynl.data.ClockFont.ELEGANT, clockColorMode = app.vynl.data.ClockColor.AUTO,
            clockPos = app.vynl.data.ClockPos.TOP_RIGHT, visualizer = app.vynl.data.Visualizer.WAVE) }
        manualShot("clock_rain")
    }

    @Test
    fun clockPhone() {
        playingWith(greenArt(), "Green Hours", "Mira")
        Prefs.update { Settings().copy(bgMode = app.vynl.data.BgMode.SUNSET, selectedDesignId = "preset_auto_floral", showClock = true,
            clockEffect = app.vynl.data.ClockEffect.OUTLINE, clockFont = app.vynl.data.ClockFont.POSTER, clockPos = app.vynl.data.ClockPos.TOP_CENTER) }
        manualShot("clock_phone")
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun clockPanel() {
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { Settings().copy(bgMode = app.vynl.data.BgMode.VELVET, selectedDesignId = "preset_auto_floral", showClock = true,
            clockEffect = app.vynl.data.ClockEffect.SHADOW, clockPos = app.vynl.data.ClockPos.TOP_RIGHT) }
        manualShot("clock_panel", listOf(" Uhr", "Stil"))
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun effectsPanel() {
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { Settings().copy(bgMode = app.vynl.data.BgMode.SUNSET, selectedDesignId = "preset_auto_floral", visualizer = app.vynl.data.Visualizer.GLOW, dust = 0.5f) }
        manualShot("effects_panel", listOf(" Effekte"))
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun sleepPanel() {
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { Settings().copy(bgMode = app.vynl.data.BgMode.STARS, selectedDesignId = "preset_lily_night", showClock = true) }
        app.vynl.music.SleepTimer.start(androidx.test.core.app.ApplicationProvider.getApplicationContext(), 30)
        manualShot("sleep_panel", listOf(" Uhr", "Schlaf-Timer"))
    }


    @Test
    fun designPanelPhone() {
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { Settings().copy(selectedDesignId = "preset_auto_floral") }
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(2600)
        compose.onRoot().performTouchInput { click(Offset(200f, 300f)) }
        compose.mainClock.advanceTimeBy(800)
        openCat("Platten")
        compose.mainClock.advanceTimeBy(900)
        Thread.sleep(2500); compose.mainClock.advanceTimeBy(900)
        shootRaw("design_panel_phone")
        Prefs.update { Settings() }
    }


    /** A painted stand-in for a holiday photo: sky, sea, a few palm trunks. */
    private fun fakePhoto(): Bitmap {
        val b = Bitmap.createBitmap(1200, 800, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = android.graphics.LinearGradient(0f, 0f, 0f, 480f, 0xFF4FA3E0.toInt(), 0xFFFFD9A8.toInt(), android.graphics.Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, 1200f, 480f, p)
        p.shader = android.graphics.LinearGradient(0f, 480f, 0f, 800f, 0xFF1F7FA8.toInt(), 0xFFE8D3A6.toInt(), android.graphics.Shader.TileMode.CLAMP)
        c.drawRect(0f, 480f, 1200f, 800f, p)
        p.shader = null; p.color = 0xFFFFF2C4.toInt(); c.drawCircle(900f, 300f, 70f, p)
        p.color = 0xFF3B2A1A.toInt(); p.strokeWidth = 18f
        listOf(150f, 260f, 1050f).forEach { x -> c.drawLine(x, 800f, x + 40f, 330f, p) }
        p.color = 0xFF2E6B3A.toInt()
        listOf(190f, 300f, 1090f).forEach { x -> c.drawOval(x - 110f, 300f, x + 110f, 360f, p) }
        return b
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun photoBackground() {
        app.vynl.data.PhotoBg.set(fakePhoto())
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { Settings().copy(bgMode = app.vynl.data.BgMode.PHOTO, photoBlur = 0.45f, photoDim = 0.2f, selectedDesignId = "preset_auto_floral",
            showClock = true, clockScale = 0.35f, clockEffect = app.vynl.data.ClockEffect.SHADOW) }
        manualShot("photo_background", listOf(" Hintergrund"))
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun smallSceneStaysTogether() {
        // small record + small sleeve: really smaller, and still snug together
        val big = app.vynl.render.VinylRenderer.sceneLayout(1000f, 700f)
        val small = app.vynl.render.VinylRenderer.sceneLayout(1000f, 700f, discScale = 0.5f, coverScale = 0.5f)
        assertTrue(small.r < big.r * 0.6f && small.sleeve.width() < big.sleeve.width() * 0.6f)
        assertTrue(small.cx - small.sleeve.centerX() < (big.cx - big.sleeve.centerX()) * 0.6f)
        // saved arrangements come back
        Prefs.update { Settings().copy(discScale = 0.5f, coverScale = 0.55f, sceneX = 0.2f) }
        Prefs.saveSlot(2)
        Prefs.update { it.withDefaultLayout() }
        assertTrue(Prefs.loadSlot(2) && Prefs.settings.value.coverScale == 0.55f && Prefs.settings.value.sceneX == 0.2f)
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { it.copy(bgMode = app.vynl.data.BgMode.AURORA, selectedDesignId = "preset_auto_floral") }
        manualShot("small_scene")
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun photoColorsMatch() {
        app.vynl.data.PhotoBg.set(fakePhoto())
        app.vynl.data.PhotoBg.add(pinkArt())
        app.vynl.data.PhotoBg.select(app.vynl.data.PhotoBg.slots().first())
        val before = app.vynl.data.PhotoBg.current
        playingWith(greenArt(), "Green Hours", "Mira")
        // "Neuer Look bei jedem Lied" + "Bild bleibt": the photo must stay, colours follow the photo
        Prefs.update { Settings().copy(bgMode = app.vynl.data.BgMode.PHOTO, photoBlur = 0.5f, showLyrics = true, showClock = true, clockScale = 0.5f,
            visualizer = app.vynl.data.Visualizer.GLOW, selectedDesignId = "preset_auto_floral", autoLook = true, photoRotate = false,
            lyricsColorMode = app.vynl.data.LyricsColorMode.CUSTOM, autoMatch = false) }
        manualShot("photo_colors", listOf(" Hintergrund"))
        val s = lastSettings!!
        assertTrue("photo kept", s.bgMode == app.vynl.data.BgMode.PHOTO && app.vynl.data.PhotoBg.current == before)
        assertTrue("all colours follow", s.autoMatch && s.lyricsColorMode == app.vynl.data.LyricsColorMode.AUTO && s.clockColorMode == app.vynl.data.ClockColor.AUTO)
    }

    @Test fun importSeveralPhotos() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val uris = listOf(fakePhoto(), pinkArt(), greenArt()).mapIndexed { k, b ->
            val f = File(ctx.cacheDir, "pick_$k.jpg"); f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            android.net.Uri.fromFile(f)
        } + android.net.Uri.fromFile(File(ctx.cacheDir, "missing.jpg"))
        app.vynl.data.PhotoBg.slots().forEach { app.vynl.data.PhotoBg.remove(it) } // other tests may have left photos
        val before = app.vynl.data.PhotoBg.count()
        val n = kotlinx.coroutines.runBlocking { app.vynl.data.PhotoBg.importAll(ctx, uris) }
        assertTrue("3 of 4 imported (one file is missing), got $n", n == 3 && app.vynl.data.PhotoBg.count() == before + 3)
        app.vynl.data.PhotoBg.slots().forEach { app.vynl.data.PhotoBg.remove(it) }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun stylusTaps() {
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { Settings().copy(bgMode = app.vynl.data.BgMode.AURORA, selectedDesignId = "preset_auto_floral") }
        val keep = lastPlaying!!
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(300)
        MediaHub.setStateForTest(keep.copy(updateTime = SystemClock.elapsedRealtime()))
        compose.mainClock.advanceTimeBy(2300)
        compose.onRoot().performTouchInput { click(Offset(300f, 150f)) }
        compose.mainClock.advanceTimeBy(800)
        // tap "Gestalten" with an S Pen (tool type stylus, side button held)
        val b = compose.onNodeWithTag("bar_Gestalten").fetchSemanticsNode().boundsInWindow
        compose.activityRule.scenario.onActivity { a ->
            fun ev(action: Int, t: Long): android.view.MotionEvent {
                val pp = android.view.MotionEvent.PointerProperties().apply { id = 0; toolType = android.view.MotionEvent.TOOL_TYPE_STYLUS }
                val pc = android.view.MotionEvent.PointerCoords().apply { x = b.center.x; y = b.center.y; pressure = 0.6f; size = 0.01f }
                return android.view.MotionEvent.obtain(100L, t, action, 1, arrayOf(pp), arrayOf(pc), 0, android.view.MotionEvent.BUTTON_STYLUS_PRIMARY,
                    1f, 1f, 0, 0, android.view.InputDevice.SOURCE_STYLUS, 0)
            }
            a.dispatchTouchEvent(ev(android.view.MotionEvent.ACTION_DOWN, 100L))
            a.dispatchTouchEvent(ev(android.view.MotionEvent.ACTION_UP, 160L))
        }
        compose.mainClock.advanceTimeBy(800)
        compose.onNodeWithTag("tab_close").assertExists()
        Prefs.update { Settings() }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun manyPhotos() {
        repeat(12) { k -> app.vynl.data.PhotoBg.add(if (k % 2 == 0) fakePhoto() else pinkArt()) }
        assertTrue("more than 6 photos", app.vynl.data.PhotoBg.count() >= 12)
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { Settings().copy(bgMode = app.vynl.data.BgMode.PHOTO, selectedDesignId = "preset_auto_floral") }
        manualShot("many_photos", listOf(" Hintergrund"))
        app.vynl.data.PhotoBg.slots().drop(1).forEach { app.vynl.data.PhotoBg.remove(it) }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun surpriseSources() {
        app.vynl.data.PhotoBg.set(fakePhoto())
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { Settings().copy(bgMode = app.vynl.data.BgMode.PHOTO, selectedDesignId = "preset_auto_floral", surpriseBg = 1) }
        manualShot("surprise_source", listOf(" Hintergrund"))
        compose.onNodeWithTag("surpriseBg").assertExists()
        // "Nur App": the surprise never picks a gallery photo (manualShot reset the settings)
        Prefs.update { it.copy(bgMode = app.vynl.data.BgMode.PHOTO, surpriseBg = 1) }
        repeat(6) { compose.onNodeWithTag("bar_Überrasch mich").performClick(); compose.mainClock.advanceTimeBy(300) }
        assertTrue("only app backgrounds", Prefs.settings.value.bgMode != app.vynl.data.BgMode.PHOTO)
        // "Nur Galerie": always a photo
        Prefs.update { it.copy(surpriseBg = 2) }
        repeat(4) { compose.onNodeWithTag("bar_Überrasch mich").performClick(); compose.mainClock.advanceTimeBy(300) }
        assertTrue("only gallery photos", Prefs.settings.value.bgMode == app.vynl.data.BgMode.PHOTO)
        Prefs.update { Settings() }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun surpriseKeepsPicture() {
        app.vynl.data.PhotoBg.set(fakePhoto())
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { Settings().copy(bgMode = app.vynl.data.BgMode.PHOTO, selectedDesignId = "preset_auto_floral") }
        manualShot("surprise_split", listOf(" Hintergrund"))
        // colours follow the photo: right half keeps photo, record and colours - only style and arrangement change
        Prefs.update { it.copy(bgMode = app.vynl.data.BgMode.PHOTO, selectedDesignId = "preset_auto_floral", autoMatch = true) }
        val before = Prefs.settings.value
        compose.onNodeWithTag("surpriseStyle").performClick(); compose.mainClock.advanceTimeBy(300)
        val after = Prefs.settings.value
        assertTrue("photo stays", after.bgMode == app.vynl.data.BgMode.PHOTO)
        assertTrue("record stays", after.selectedDesignId == before.selectedDesignId)
        assertTrue("style changed", after.lyricsFont != before.lyricsFont && after.lyricsMode != before.lyricsMode)
        // colours not matched: everything new except the picture
        Prefs.update { it.copy(autoMatch = false) }
        repeat(4) { compose.onNodeWithTag("surpriseStyle").performClick(); compose.mainClock.advanceTimeBy(300) }
        assertTrue("photo still stays", Prefs.settings.value.bgMode == app.vynl.data.BgMode.PHOTO)
        Prefs.update { Settings() }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun snowOnly() {
        app.vynl.data.PhotoBg.set(fakePhoto())
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { Settings().copy(bgMode = app.vynl.data.BgMode.PHOTO, photoBlur = 0.5f, glassFx = app.vynl.data.GlassFx.SNOW, selectedDesignId = "preset_auto_floral") }
        manualShot("snow_only")
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun customVinylArt() {
        // own picture on the record + a painted mandala ring + glitter + holo
        val draw = Bitmap.createBitmap(1024, 1024, Bitmap.Config.ARGB_8888)
        val c = Canvas(draw)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 14f; color = 0xFFFFE14D.toInt(); strokeCap = Paint.Cap.ROUND }
        for (k in 0 until 8) { c.save(); c.rotate(k * 45f, 512f, 512f); c.drawLine(512f, 120f, 600f, 300f, p); c.drawCircle(512f, 90f, 18f, p); c.restore() }
        val d = app.vynl.data.VinylDesign(id = app.vynl.data.DesignStore.LIVE_ID, name = "Mein Vinyl", style = app.vynl.data.VinylStyle.CLASSIC,
            image = app.vynl.data.VinylAssets.store(fakePhoto(), png = false), imageAlpha = 0.85f,
            drawing = app.vynl.data.VinylAssets.store(draw, png = true), glitter = 0.5f, holo = 0.6f)
        app.vynl.data.DesignStore.saveLive(d)
        playingWith(blueArt(), "Edlarean Moonrise", "Barry Walker Jr.")
        Prefs.update { Settings().copy(bgMode = app.vynl.data.BgMode.COVER_DARK, selectedDesignId = app.vynl.data.DesignStore.LIVE_ID) }
        manualShot("vinyl_art")
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun paintDialog() {
        var saved: String? = "none"
        compose.setContent {
            VynlTheme { app.vynl.ui.VinylPaintDialog(app.vynl.data.VinylDesign(style = app.vynl.data.VinylStyle.GALAXY), blueArt(), onDone = { saved = it }, onCancel = {}) }
        }
        compose.waitForIdle()
        compose.onNodeWithText("8×").performClick()
        compose.onNodeWithText("Neon").performClick()
        compose.waitForIdle()
        shootNow("paint_dialog_empty")
        compose.onNodeWithText("Auf die Platte").performClick()
        compose.waitForIdle()
        assertTrue(saved == null) // nothing painted yet -> no drawing
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun focusSwipes() {
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { Settings().copy(bgMode = app.vynl.data.BgMode.AURORA, selectedDesignId = "preset_auto_floral", showLyrics = true) }
        val keep = lastPlaying!!
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(300)
        MediaHub.setStateForTest(keep.copy(updateTime = SystemClock.elapsedRealtime()))
        compose.mainClock.advanceTimeBy(2300)
        // swipe the record down: lyrics only
        compose.onRoot().performTouchInput { swipe(Offset(330f, 330f), Offset(335f, 560f), 300) }
        compose.mainClock.advanceTimeBy(380)
        grab("morph_mid") // the record on its way into the corner
        compose.mainClock.advanceTimeBy(1500)
        assertTrue("swipe down -> lyrics only", Prefs.settings.value.lyricsOnly)
        // tap the little record bottom left: back
        compose.onRoot().performTouchInput { click(Offset(90f, 730f)) }
        compose.mainClock.advanceTimeBy(1500)
        assertTrue("tap mini record -> back", !Prefs.settings.value.lyricsOnly)
        Prefs.update { Settings() }
    }

    @Test @Config(qualifiers = "w400dp-h860dp-xhdpi")
    fun phoneButtons() {
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { Settings().copy(bgMode = app.vynl.data.BgMode.AURORA, selectedDesignId = "preset_auto_floral", showLyrics = true, showClock = true) }
        val keep = lastPlaying!!
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(300)
        MediaHub.setStateForTest(keep.copy(updateTime = SystemClock.elapsedRealtime()))
        compose.mainClock.advanceTimeBy(2300)
        compose.onRoot().performTouchInput { click(Offset(400f, 500f)) }
        compose.mainClock.advanceTimeBy(800)
        grab("phone_controls")
        compose.onNodeWithContentDescription("Lyrics").performClick(); compose.mainClock.advanceTimeBy(150)
        assertTrue("lyrics button 1", !Prefs.settings.value.showLyrics)
        compose.onNodeWithContentDescription("Lyrics").performClick(); compose.mainClock.advanceTimeBy(150)
        assertTrue("lyrics button 2 (quick)", Prefs.settings.value.showLyrics)
        // a real finger wobbles a little between down and up: the button must still react
        compose.onNodeWithTag("bar_Anordnen").performTouchInput { down(center); moveBy(Offset(3f, 2f)); moveBy(Offset(-2f, 3f)); up() }
        compose.mainClock.advanceTimeBy(700)
        grab("phone_arrange")
        compose.onNodeWithText("Fertig").assertExists()
        // portrait: pull the lyrics box up - more room for lyrics, the record moves up
        val h0 = Prefs.settings.value.lyricsHeight
        compose.onRoot().performTouchInput { swipe(Offset(400f, 1100f), Offset(400f, 800f), 400) }
        compose.mainClock.advanceTimeBy(700)
        assertTrue("lyrics box taller", Prefs.settings.value.lyricsHeight > h0 + 0.1f)
        grab("phone_lyrics_taller")
        compose.onNodeWithText("Lyrics", substring = false).performTouchInput { down(center); moveBy(Offset(2f, -2f)); up() }
        compose.mainClock.advanceTimeBy(700)
        grab("phone_arrange_lyrics")
        compose.onNodeWithText("Ansicht").assertExists()
        Prefs.update { Settings() }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsSwipeAside() {
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { Settings().copy(bgMode = app.vynl.data.BgMode.AURORA, selectedDesignId = "preset_auto_floral", showLyrics = true) }
        val keep = lastPlaying!!
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(300)
        MediaHub.setStateForTest(keep.copy(updateTime = SystemClock.elapsedRealtime()))
        compose.mainClock.advanceTimeBy(2300)
        // swipe the record to the right: lyrics go, record grows
        compose.onRoot().performTouchInput { swipe(Offset(330f, 400f), Offset(620f, 410f), 250) }
        compose.mainClock.advanceTimeBy(300)
        grab("lyrics_aside_mid")
        compose.mainClock.advanceTimeBy(1200)
        assertTrue("swipe right -> lyrics hidden", !Prefs.settings.value.showLyrics)
        grab("lyrics_aside_big")
        // and to the left: lyrics are back
        compose.onRoot().performTouchInput { swipe(Offset(640f, 400f), Offset(330f, 410f), 250) }
        compose.mainClock.advanceTimeBy(1500)
        assertTrue("swipe left -> lyrics back", Prefs.settings.value.showLyrics)
        Prefs.update { Settings() }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun doubleTapSeek() {
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { Settings().copy(bgMode = app.vynl.data.BgMode.AURORA, selectedDesignId = "preset_auto_floral", showLyrics = true, lyricsOnly = true) }
        val keep = lastPlaying!!
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(300)
        MediaHub.setStateForTest(keep.copy(updateTime = SystemClock.elapsedRealtime()))
        compose.mainClock.advanceTimeBy(2300)
        compose.onRoot().performTouchInput { click(Offset(1150f, 400f)); advanceEventTime(120); click(Offset(1152f, 402f)); advanceEventTime(150); click(Offset(1150f, 400f)) }
        compose.mainClock.advanceTimeBy(200)
        compose.onNodeWithText("+10 s").assertExists()
        shootRaw("double_tap_seek")
        Prefs.update { Settings() }
    }

    @Test
    fun photosPhone() {
        app.vynl.data.PhotoBg.add(fakePhoto())
        app.vynl.data.PhotoBg.add(pinkArt())
        app.vynl.data.PhotoBg.setFrame(2f, 0.6f, 0f)
        playingWith(greenArt(), "Green Hours", "Mira")
        Prefs.update { Settings().copy(bgMode = app.vynl.data.BgMode.PHOTO, glassFx = app.vynl.data.GlassFx.RAIN, selectedDesignId = "preset_auto_floral") }
        manualShot("photos_phone", listOf("Hintergrund"))
        assertTrue(app.vynl.data.PhotoBg.count() >= 2)
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun glassOverPhoto() {
        app.vynl.data.PhotoBg.set(fakePhoto())
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { Settings().copy(bgMode = app.vynl.data.BgMode.PHOTO, photoBlur = 0.6f, photoDim = 0.15f, selectedDesignId = "preset_auto_floral",
            glassFx = app.vynl.data.GlassFx.RAIN) }
        manualShot("glass_over_photo")
    }

    @Test
    fun photoPanelPhone() {
        app.vynl.data.PhotoBg.set(fakePhoto())
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { Settings().copy(bgMode = app.vynl.data.BgMode.PHOTO, photoBlur = 0f, photoDim = 0.1f, selectedDesignId = "preset_auto_floral") }
        val keep = lastPlaying ?: MediaHub.state.value
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(300)
        MediaHub.setStateForTest(keep.copy(updateTime = SystemClock.elapsedRealtime()))
        compose.mainClock.advanceTimeBy(2300)
        compose.onRoot().performTouchInput { click(Offset(200f, 300f)) }
        compose.mainClock.advanceTimeBy(800)
        compose.onRoot().performTouchInput { click(Offset(78f, 1644f)) } // the background colour dot
        compose.mainClock.advanceTimeBy(900)
        Thread.sleep(2500); compose.mainClock.advanceTimeBy(900)
        shootRaw("photo_panel_phone")
        Prefs.update { Settings() }
    }

    @Test
    fun clockPanelPhone() {
        playingWith(blueArt(), "Edlarean Moonrise", "Barry Walker Jr.")
        Prefs.update { Settings().copy(bgMode = app.vynl.data.BgMode.STARS, selectedDesignId = "preset_lily_night", showClock = true, clockScale = 0.2f,
            clockEffect = app.vynl.data.ClockEffect.NEON, clockColorMode = app.vynl.data.ClockColor.CUSTOM, clockColor = 0xFF22E6FF.toInt()) }
        manualShot("clock_small_phone")
    }


    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun arrangePinch() {
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { Settings().copy(bgMode = app.vynl.data.BgMode.AURORA, selectedDesignId = "preset_auto_floral", showLyrics = true, showClock = true,
            clockScale = 0.5f, visualizer = app.vynl.data.Visualizer.BARS, vizColorMode = app.vynl.data.LyricsColorMode.CUSTOM, vizColor = 0xFF22E6FF.toInt()) }
        val keep = lastPlaying!!
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(300)
        MediaHub.setStateForTest(keep.copy(updateTime = SystemClock.elapsedRealtime()))
        compose.mainClock.advanceTimeBy(2300)
        compose.onRoot().performTouchInput { click(Offset(300f, 150f)) }
        compose.mainClock.advanceTimeBy(800)
        compose.onNodeWithTag("bar_Anordnen").performClick()
        compose.mainClock.advanceTimeBy(600)
        val before = Prefs.settings.value
        // two fingers on empty space, moving apart: the whole scene gets bigger
        compose.onRoot().performTouchInput {
            pinch(Offset(440f, 120f), Offset(380f, 150f), Offset(480f, 100f), Offset(560f, 60f), 400)
        }
        compose.mainClock.advanceTimeBy(800)
        val after = Prefs.settings.value
        val grew = after.sceneZoom > before.sceneZoom * 1.2f || after.coverScale > before.coverScale * 1.2f || after.discScale > before.discScale * 1.2f
        assertTrue("pinch should resize: zoom ${after.sceneZoom} cover ${after.coverScale} disc ${after.discScale}", grew)
        Thread.sleep(2000); compose.mainClock.advanceTimeBy(800)
        shootRaw("arrange_mode")
        Prefs.update { Settings() }
    }


    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun songInfoTablet() {
        playingWith(purpleArt(), "Midnight Rain", "Nova & The Lights")
        Prefs.update { Settings().copy(bgMode = app.vynl.data.BgMode.GRADIENT, selectedDesignId = "preset_auto_galaxy", showLyrics = true, showClock = true,
            clockPos = app.vynl.data.ClockPos.TOP_CENTER, clockScale = 0.5f, coverFrame = app.vynl.data.CoverFrame.METAL, tonearmStyle = app.vynl.data.TonearmStyle.BLACK_GOLD) }
        manualShot("song_info")
    }

    @Test
    fun songInfoPhone() {
        playingWith(greenArt(), "Green Hours", "Mira")
        Prefs.update { Settings().copy(bgMode = app.vynl.data.BgMode.COVER_DARK, selectedDesignId = "preset_auto_floral", songInfo = app.vynl.data.SongInfo.PLAIN) }
        manualShot("song_info_phone")
    }


    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun lyricsLeftArrange() {
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { Settings().copy(bgMode = app.vynl.data.BgMode.AURORA, selectedDesignId = "preset_auto_floral", showLyrics = true, showClock = true,
            clockScale = 0.5f, lyricsLeft = true) }
        val keep = lastPlaying!!
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(300)
        MediaHub.setStateForTest(keep.copy(updateTime = SystemClock.elapsedRealtime()))
        compose.mainClock.advanceTimeBy(2300)
        compose.onRoot().performTouchInput { click(Offset(1000f, 60f)) }
        compose.mainClock.advanceTimeBy(800)
        compose.onNodeWithTag("bar_Anordnen").performClick()
        compose.mainClock.advanceTimeBy(600)
        Thread.sleep(2000); compose.mainClock.advanceTimeBy(800)
        shootRaw("arrange_lyrics_left")
        // one button plays with record and cover
        val before = Prefs.settings.value
        compose.onNodeWithTag("shuffleArrange").performClick()
        compose.mainClock.advanceTimeBy(1200)
        val after = Prefs.settings.value
        assertTrue("shuffle changes the arrangement", before.discOut != after.discOut || before.discOnTop != after.discOnTop || before.discScale != after.discScale)
        Thread.sleep(800); compose.mainClock.advanceTimeBy(600)
        shootRaw("arrange_shuffled")
        // quick chip opens the clock style, with a way back
        compose.onNodeWithText("Uhr").performClick()
        compose.mainClock.advanceTimeBy(800)
        compose.onNodeWithText("Zurück zum Anordnen").assertExists()
        Thread.sleep(1500); compose.mainClock.advanceTimeBy(800)
        shootRaw("arrange_clock_colors")
        Prefs.update { Settings() }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun clockAutoPerSong() {
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { Settings().copy(showClock = true, clockAuto = true, clockFont = app.vynl.data.ClockFont.MODERN, clockEffect = app.vynl.data.ClockEffect.PLAIN,
            bgMode = app.vynl.data.BgMode.COVER_LIGHT, selectedDesignId = "preset_auto_floral") }
        manualShot("clock_auto")
        // the clock got a style picked for this song, with colours from the cover
        val s = lastSettings!!
        assertTrue(s.clockColorMode == app.vynl.data.ClockColor.AUTO) // "Alles passt sich an" is on by default
    }

    @Test fun discs() {
        val art = fakeArt()
        Presets.all.forEach { d ->
            val disc = VinylRenderer.renderDisc(500, d, art, "Midnight Drive")
            save(VinylRenderer.renderFrame(disc, VinylRenderer.renderSheen(500), 0f), "disc_${d.id}")
        }
    }

    private fun playing() {
        MediaHub.setStateForTest(
            PlayerState(
                track = Track("Midnight Drive", "The Neon Lights", "City Nights", 215_000, fakeArt()),
                isPlaying = true, positionMs = 72_000, updateTime = SystemClock.elapsedRealtime(),
                packageName = "com.example.music", appLabel = "Spotify", hasPermission = true, canSeek = true,
            ),
        )
    }

    private fun shoot(name: String, content: @androidx.compose.runtime.Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { content() } }
        compose.mainClock.advanceTimeBy(2500)
        Thread.sleep(500) // let background disc rendering finish
        compose.mainClock.advanceTimeBy(600)
        compose.activityRule.scenario.onActivity { a ->
            val v = a.window.decorView
            val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            v.draw(Canvas(b))
            save(b, name)
        }
    }

    @Test fun nowPlaying() { playing(); shoot("screen_now_playing") { NowPlayingScreen(false) {} } }

    // --- Liquid Glass console (phase 1) ---
    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun nowPlayingTablet() { playing(); shoot("screen_now_playing_tablet") { NowPlayingScreen(false) {} } }

    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun nowPlayingTv() { playing(); shoot("screen_now_playing_tv") { NowPlayingScreen(false) {} } }

    @Test fun nowPlayingPaused() {
        playing()
        MediaHub.setStateForTest(MediaHub.state.value.copy(isPlaying = false))
        shoot("screen_now_playing_paused") { NowPlayingScreen(false) {} }
    }

    @Test fun sleepTimerSheet() {
        playing()
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { NowPlayingScreen(false) {} } }
        compose.mainClock.advanceTimeBy(1500)
        compose.onNodeWithTag("btn_Schlaf-Timer").performClick()
        compose.mainClock.advanceTimeBy(1200)
        shootRaw("screen_sleep_timer")
        // start it: the ring shows the time left, the button in the dock lights up
        compose.onNodeWithTag("sleep45").performClick()
        compose.mainClock.advanceTimeBy(300)
        compose.onNodeWithTag("sleepStart").performClick()
        compose.mainClock.advanceTimeBy(1500)
        assertTrue(app.vynl.music.SleepTimer.endAt.value != null)
        shootRaw("screen_sleep_timer_running")
        app.vynl.music.SleepTimer.cancel()
    }

    @Test fun scrubberGrabbed() {
        playing()
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { NowPlayingScreen(false) {} } }
        compose.mainClock.advanceTimeBy(1500)
        compose.onNodeWithTag("scrubber").performTouchInput { down(Offset(width * 0.62f, height / 2f)) }
        compose.mainClock.advanceTimeBy(700)
        shootRaw("screen_scrubber_grabbed")
        compose.onNodeWithTag("scrubber").performTouchInput { up() }
        compose.mainClock.advanceTimeBy(300)
    }
    @Test fun nowPlayingSplatter() {
        playing(); Prefs.update { it.copy(selectedDesignId = "preset_neon") }
        shoot("screen_now_playing_neon") { NowPlayingScreen(false) {} }
    }
    @Test fun noPermission() { MediaHub.setStateForTest(PlayerState(hasPermission = false)); shoot("screen_onboarding") { NowPlayingScreen(false) {} } }
    @Test fun designs() { playing(); shoot("screen_designs") { DesignScreen() } }
    @Test fun stats() {
        repeat(5) { StatsStore.countPlay("Midnight Drive", "The Neon Lights") }
        StatsStore.countPlay("Sunrise", "Aurora"); StatsStore.addListening("Sunrise", "Aurora", 3_600_000)
        shoot("screen_stats") { StatsScreen() }
    }
    @Test fun widgets() {
        playingWith(blueArt(), "Edlarean Moonrise", "Barry Walker Jr.")
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val dens = ctx.resources.displayMetrics.density
        listOf(Triple(0, 160, 160), Triple(1, 340, 160), Triple(2, 340, 340), Triple(3, 340, 175), Triple(5, 170, 170)).forEach { (k, wdp, hdp) ->
            widgetShot(k, wdp, hdp, "widget_$k")
        }
    }

    private fun widgetShot(k: Int, wdp: Int, hdp: Int, name: String): android.view.View {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val dens = ctx.resources.displayMetrics.density
        val w = (wdp * dens).toInt(); val h = (hdp * dens).toInt()
        val parent = android.widget.FrameLayout(ctx)
        val v = app.vynl.widget.WidgetUpdater.buildPreview(ctx, k, wdp, hdp).apply(ctx, parent)
        v.measure(android.view.View.MeasureSpec.makeMeasureSpec(w, android.view.View.MeasureSpec.EXACTLY),
            android.view.View.MeasureSpec.makeMeasureSpec(h, android.view.View.MeasureSpec.EXACTLY))
        v.layout(0, 0, w, h)
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(b).apply { drawColor(0xFF33507A.toInt()) }.also { v.draw(it) }
        save(b, name)
        return v
    }

    @Test fun lyricsWidget() {
        playingWith(blueArt(), "Get Lucky", "Daft Punk")
        app.vynl.lyrics.LyricsRepo.setForTest("daft punk|get lucky", lyricsSample())
        MediaHub.setStateForTest(MediaHub.state.value.copy(positionMs = 75_000, updateTime = SystemClock.elapsedRealtime()))
        val st = MediaHub.state.value
        val (_, line, _) = app.vynl.widget.WidgetUpdater.lyricLines(st)
        assertTrue("a sung line at 1:15", !line.isNullOrBlank())
        val v = widgetShot(4, 340, 175, "widget_lyrics")
        assertTrue(v.findViewById<android.widget.TextView>(app.vynl.R.id.line).text.toString() == line)
        widgetShot(4, 170, 120, "widget_lyrics_small")
        widgetShot(4, 340, 340, "widget_lyrics_big")
        app.vynl.data.PhotoBg.set(fakePhoto())
        Prefs.update { it.copy(lyricsWidgetBg = 2) }
        widgetShot(4, 340, 175, "widget_lyrics_photo")
        // paused: the last heard line stays
        MediaHub.setStateForTest(st.copy(isPlaying = false, positionMs = 75_000))
        assertTrue(app.vynl.widget.WidgetUpdater.lyricLines(MediaHub.state.value).second == line)
    }

    @Test fun settings() {
        playing()
        shoot("screen_settings") { SettingsScreen() }
        compose.onNodeWithTag("settingsPreview").assertExists()
        // the whole row switches (capsule switch), the preview follows at once
        val before = Prefs.settings.value.showTonearm
        compose.onNodeWithText("Tonarm").performSemanticsAction(SemanticsActions.OnClick)
        compose.mainClock.advanceTimeBy(600)
        assertTrue("tonearm toggled", Prefs.settings.value.showTonearm != before)
        compose.onNodeWithText("Chill").performSemanticsAction(SemanticsActions.OnClick)
        compose.mainClock.advanceTimeBy(600)
        shootRaw("screen_settings_platte")
        Prefs.update { Settings() }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun settingsTablet() { playing(); shoot("screen_settings_tablet") { SettingsScreen() } }

    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun settingsTv() { playing(); shoot("screen_settings_tv") { SettingsScreen() } }

    // ---------------------------------------------------------------- "Geräte verbinden"

    private fun fakeDevices(chosen: String = "Vinyla – Laptop") {
        val t = app.vynl.data.TvLink
        t.resetForTest()
        t.found("Vinyla – Wohnzimmer", "10.0.0.7", 4002, "tv", "tv1")
        t.found("Vinyla – Laptop", "10.0.0.8", 4003, "pc", "pc1")
        t.found("Vinyla – Galaxy Tab S9", "10.0.0.6", 4004, "tablet", "tab1")
        t.found("Vinyla – Saras Handy", "10.0.0.5", 4001, "phone", "ph1")
        t.choose(chosen)
        val jpeg = java.io.ByteArrayOutputStream().also { pinkArt().compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
        t.take(org.json.JSONObject().put("playing", true).put("title", "Blossom").put("artist", "Lena Rose").put("app", "Spotify")
            .put("pos", 83_000).put("dur", 214_000).put("artKey", "lena rose|blossom").put("kind", "pc").put("name", "Laptop")
            .put("art", android.util.Base64.encodeToString(jpeg, android.util.Base64.NO_WRAP)))
    }

    @androidx.compose.runtime.Composable
    private fun DevicesPage(wide: Boolean = false) {
        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black)) {
            androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())
                .align(androidx.compose.ui.Alignment.TopCenter).widthIn(max = if (wide) 1000.dp else 640.dp).padding(14.dp)) { app.vynl.ui.DevicesCard() }
        }
    }

    /** Phone: list of every Vinyla in the Wi-Fi, the connected PC with its song and cover, swipe remote, style, "Musik überall". */
    @Test fun devicesPhone() {
        fakeDevices()
        shoot("devices_phone") { DevicesPage() }
        compose.onNodeWithTag("remoteSwipe").assertExists()
        compose.onNodeWithTag("followDevice").assertExists()
        compose.onNodeWithText("Laptop").assertExists()
        compose.onNodeWithText("Blossom").assertExists()
        app.vynl.data.TvLink.resetForTest()
    }

    /** Tablet: the "Geräte" window from the cast button. */
    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun devicesDialogTablet() {
        fakeDevices("Vinyla – Wohnzimmer")
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.DevicesDialog {} } }
        compose.mainClock.advanceTimeBy(1500)
        grabDialog("devices_dialog_tablet")
        app.vynl.data.TvLink.resetForTest()
    }

    /** TV: the same page with the remote - the play key has the focus ring. */
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun devicesTv() {
        fakeDevices()
        shoot("devices_tv") { DevicesPage(wide = true) }
        compose.onNodeWithTag("remotePlay").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.RequestFocus)
        compose.mainClock.advanceTimeBy(400)
        shootRaw("devices_tv_focus")
        app.vynl.data.TvLink.resetForTest()
    }

    /** Someone connects: a short glow along the edges and "Laptop ist verbunden". */
    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun devicesConnectGlow() {
        playingWith(pinkArt(), "Blossom", "Lena Rose")
        Prefs.update { it.withDefaultLayout().copy(showLyrics = false, bgMode = app.vynl.data.BgMode.COVER_DARK) }
        app.vynl.data.TvLink.handle(org.json.JSONObject().put("type", "hello").put("glow", true).put("from", "Laptop").put("kind", "pc"))
        compose.mainClock.autoAdvance = false
        compose.setContent { VynlTheme { app.vynl.ui.ShowcaseScreen() } }
        compose.mainClock.advanceTimeBy(1100)
        Thread.sleep(400); compose.mainClock.advanceTimeBy(100)
        compose.onNodeWithTag("connectGlow").assertExists()
        shootNow("devices_connect_glow")
        app.vynl.data.TvLink.resetForTest()
    }

    /** TV: the link window from the main screens; the code can be pasted into the field (spaces are dropped). */
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvYoutubeLinkDialog() {
        compose.setContent { VynlTheme { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier) { app.vynl.ui.YoutubeLinkCard() } } }
        compose.waitForIdle()
        compose.onNodeWithTag("ytCodeField").performTextInput("123 456 789 012")
        compose.onNodeWithTag("ytCode").assertTextEquals("TV-Code: 123 456 789 012")
        shootRaw("tv_youtube_link_card")
    }

    /** TV settings: the "Mit YouTube verbinden" card, typed with the on-screen digits, then scrolled into view and shot. */
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvYoutubeLink() {
        compose.setContent { VynlTheme { SettingsScreen() } }
        compose.waitForIdle()
        compose.onNodeWithTag("youtubeLink").performScrollTo()
        "123456789012".forEach { compose.onNodeWithTag("digit_$it").performScrollTo().performClick() }
        compose.onNodeWithTag("ytCode").assertTextEquals("TV-Code: 123 456 789 012")
        compose.onNodeWithTag("youtubeLink").performScrollTo()
        shootRaw("tv_youtube_link")
    }
}

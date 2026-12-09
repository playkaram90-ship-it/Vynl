package app.vynl

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.SystemClock
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.geometry.Offset
import app.vynl.data.Presets
import app.vynl.data.Prefs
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
import org.junit.Test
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

    private fun playingWith(art: Bitmap, title: String, artist: String) {
        MediaHub.setStateForTest(
            PlayerState(
                track = Track(title, artist, "", 240_000, art),
                isPlaying = true, positionMs = 30_000, updateTime = SystemClock.elapsedRealtime(),
                packageName = "x", appLabel = "YouTube Music", hasPermission = true, canSeek = true,
            ),
        )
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
        compose.onNodeWithText("Auto Marmor", substring = true).performClick()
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
        compose.onNodeWithText("Farben", substring = true).performClick()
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
        compose.onNodeWithText(" Lyrics").performClick()
        compose.mainClock.advanceTimeBy(800)
        shootRaw("lyrics_panel")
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

    private fun save(b: Bitmap, name: String) = File(out, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }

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
        listOf(Triple(0, 160, 160), Triple(1, 340, 160), Triple(2, 340, 340), Triple(3, 340, 175)).forEach { (k, wdp, hdp) ->
            val w = (wdp * dens).toInt(); val h = (hdp * dens).toInt()
            val parent = android.widget.FrameLayout(ctx)
            val v = app.vynl.widget.WidgetUpdater.buildPreview(ctx, k).apply(ctx, parent)
            v.measure(android.view.View.MeasureSpec.makeMeasureSpec(w, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(h, android.view.View.MeasureSpec.EXACTLY))
            v.layout(0, 0, w, h)
            val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            Canvas(b).apply { drawColor(0xFF33507A.toInt()) }.also { v.draw(it) }
            save(b, "widget_$k")
        }
    }

    @Test fun settings() { shoot("screen_settings") { SettingsScreen() } }
}

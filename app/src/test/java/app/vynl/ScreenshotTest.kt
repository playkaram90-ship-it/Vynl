package app.vynl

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
        playing()
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val dens = ctx.resources.displayMetrics.density
        listOf(Triple(0, 160, 160), Triple(1, 340, 160), Triple(2, 340, 340)).forEach { (k, wdp, hdp) ->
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

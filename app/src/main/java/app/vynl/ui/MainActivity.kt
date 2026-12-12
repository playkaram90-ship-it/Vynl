package app.vynl.ui

import androidx.compose.animation.togetherWith
import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.vynl.data.Orientation
import app.vynl.data.Prefs
import app.vynl.data.StatsStore
import app.vynl.music.MediaHub

class MainActivity : ComponentActivity() {

    private data class Tab(val label: String, val icon: ImageVector)

    private val tabs = listOf(
        Tab("Player", Icons.Rounded.Album),
        Tab("Designs", Icons.Rounded.Palette),
        Tab("Statistik", Icons.Rounded.BarChart),
        Tab("Einstellungen", Icons.Rounded.Settings),
    )

    companion object {
        /** Open straight into the record (from the quick settings tile or the notification). */
        const val EXTRA_SHOWCASE = "app.vynl.SHOWCASE"
    }

    private val showcaseAsk = kotlinx.coroutines.flow.MutableStateFlow(0)

    /**
     * S Pen / stylus: Android reports it as a different tool, and some touch handling treats it differently
     * (side button held, tiny pen movements, hover). Here every pen touch is handed on as a plain finger touch,
     * so buttons, sliders, swipes and scrolling react to the pen exactly like to a finger.
     */
    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        if (!penAsFinger(ev)) return super.dispatchTouchEvent(ev)
        val n = ev.pointerCount
        val props = Array(n) { i -> android.view.MotionEvent.PointerProperties().also { ev.getPointerProperties(i, it); it.toolType = android.view.MotionEvent.TOOL_TYPE_FINGER } }
        val coords = Array(n) { i -> android.view.MotionEvent.PointerCoords().also { ev.getPointerCoords(i, it) } }
        val copy = android.view.MotionEvent.obtain(
            ev.downTime, ev.eventTime, ev.action, n, props, coords, ev.metaState, 0,
            ev.xPrecision, ev.yPrecision, ev.deviceId, ev.edgeFlags, android.view.InputDevice.SOURCE_TOUCHSCREEN, ev.flags,
        )
        return try { super.dispatchTouchEvent(copy) } finally { copy.recycle() }
    }

    private fun penAsFinger(ev: android.view.MotionEvent): Boolean {
        for (i in 0 until ev.pointerCount) {
            val t = ev.getToolType(i)
            if (t == android.view.MotionEvent.TOOL_TYPE_STYLUS || t == android.view.MotionEvent.TOOL_TYPE_ERASER) return true
        }
        return false
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_SHOWCASE, false)) showcaseAsk.value++
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val askShowcase = intent?.getBooleanExtra(EXTRA_SHOWCASE, false) == true
        enableEdgeToEdge()
        setContent {
            // Vinyla speaks German: on a phone/TV set to Arabic the menus would otherwise be mirrored
            // (punctuation at the start of lines, buttons swapped)
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
            VynlTheme {
                val settings by Prefs.settings.collectAsStateWithLifecycle()
                var tab by rememberSaveable { mutableIntStateOf(0) }
                val isTv = remember { Tv.isTv(this@MainActivity) }
                // TV: always straight to the record - the menu is one press of OK (then the grid button) away
                var showcase by rememberSaveable { mutableStateOf(Prefs.settings.value.showcaseOnStart || askShowcase || isTv) }
                val ask by showcaseAsk.collectAsStateWithLifecycle()
                LaunchedEffect(ask) { if (ask > 0) showcase = true }
                val view = LocalView.current

                LaunchedEffect(showcase, settings.orientation) {
                    val c = WindowCompat.getInsetsController(window, window.decorView)
                    if (showcase) {
                        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        c.hide(WindowInsetsCompat.Type.systemBars())
                    } else {
                        c.show(WindowInsetsCompat.Type.systemBars())
                    }
                    view.keepScreenOn = showcase
                    requestedOrientation = when {
                        isTv || !showcase -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                        settings.orientation == Orientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        settings.orientation == Orientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                        else -> ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                    }
                }
                BackHandler(enabled = !showcase) { if (tab != 0) tab = 0 else showcase = true }

                // menu <-> Deko: a soft zoom (the record grows into the full screen, the menu sinks back) with springs
                androidx.compose.animation.AnimatedContent(
                    showcase,
                    transitionSpec = {
                        val sp = androidx.compose.animation.core.spring<Float>(dampingRatio = 0.9f, stiffness = 320f)
                        if (targetState) (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(280)) +
                            androidx.compose.animation.scaleIn(sp, initialScale = 0.9f)) togetherWith
                            (androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(200)) + androidx.compose.animation.scaleOut(sp, targetScale = 1.04f))
                        else (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(280)) +
                            androidx.compose.animation.scaleIn(sp, initialScale = 1.04f)) togetherWith
                            (androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(200)) + androidx.compose.animation.scaleOut(sp, targetScale = 0.9f))
                    },
                    label = "showcase",
                ) { deko ->
                if (deko) {
                    ShowcaseScreen(onOpenMenu = { showcase = false })
                } else {
                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                        bottomBar = {
                            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                                tabs.forEachIndexed { i, t ->
                                    NavigationBarItem(
                                        selected = tab == i,
                                        onClick = { tab = i },
                                        icon = { Icon(t.icon, null) },
                                        label = { Text(t.label) },
                                    )
                                }
                            }
                        },
                    ) { pad ->
                        Box(Modifier.fillMaxSize().padding(bottom = pad.calculateBottomPadding())) {
                            when (tab) {
                                0 -> NowPlayingScreen(false) { showcase = true }
                                1 -> DesignScreen()
                                2 -> StatsScreen()
                                else -> SettingsScreen()
                            }
                        }
                    }
                }
                }
            }
            }
        }
    }

    private val tvCheck = Runnable { TvOverlay.takeOverIfMusicStopped(this, resumedAt) }
    private var resumedAt = 0L

    override fun onResume() {
        super.onResume()
        MediaHub.refresh()
        // TV: if YouTube stopped because Vinyla came to the front, put YouTube back and lie on top of it
        TvOverlay.hide()
        TvOverlay.appInFront = true
        app.vynl.music.TvKeepAlive.start(this) // allowed for sure while Vinyla is in front
        resumedAt = android.os.SystemClock.elapsedRealtime()
        if (Tv.isTv(this)) {
            window.decorView.removeCallbacks(tvCheck)
            window.decorView.postDelayed(tvCheck, 1_200)
            window.decorView.postDelayed({ MediaHub.refresh(); TvOverlay.takeOverIfMusicStopped(this, resumedAt) }, 3_000)
        }
    }

    override fun onPause() {
        super.onPause()
        TvOverlay.appInFront = false
        StatsStore.persist()
    }
}

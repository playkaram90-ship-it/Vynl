package app.vynl.ui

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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import app.vynl.music.MediaHub

class MainActivity : ComponentActivity() {

    private data class Tab(val label: String, val icon: ImageVector)

    private val tabs = listOf(
        Tab("Spielt", Icons.Rounded.Album),
        Tab("Designs", Icons.Rounded.Palette),
        Tab("Statistik", Icons.Rounded.BarChart),
        Tab("Einstellungen", Icons.Rounded.Settings),
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VynlTheme {
                var tab by rememberSaveable { mutableIntStateOf(0) }
                var fullscreen by rememberSaveable { mutableStateOf(false) }

                LaunchedEffect(fullscreen) {
                    val c = WindowCompat.getInsetsController(window, window.decorView)
                    if (fullscreen) {
                        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        c.hide(WindowInsetsCompat.Type.systemBars())
                    } else {
                        c.show(WindowInsetsCompat.Type.systemBars())
                    }
                }
                BackHandler(enabled = fullscreen) { fullscreen = false }
                BackHandler(enabled = !fullscreen && tab != 0) { tab = 0 }

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    bottomBar = {
                        if (!fullscreen) {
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
                        }
                    },
                ) { pad ->
                    Box(Modifier.fillMaxSize().padding(bottom = pad.calculateBottomPadding())) {
                        when (if (fullscreen) 0 else tab) {
                            0 -> NowPlayingScreen(fullscreen) { fullscreen = !fullscreen }
                            1 -> DesignScreen()
                            2 -> StatsScreen()
                            else -> SettingsScreen()
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        MediaHub.refresh()
    }

    override fun onPause() {
        super.onPause()
        app.vynl.data.StatsStore.persist()
    }
}

package app.vynl.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class SpinSpeed(val label: String, val rpm: Float) {
    SLOW("Gemütlich", 12f),
    RPM33("33⅓ U/min", 33.333f),
    RPM45("45 U/min", 45f),
}

enum class BgMode(val label: String) {
    COVER_LIGHT("Cover hell"), COVER_DARK("Cover dunkel"), BLUR("Cover unscharf"), BLACK("Schwarz"), WHITE("Weiß"),
}

enum class Orientation(val label: String) { AUTO("Automatisch"), LANDSCAPE("Querformat"), PORTRAIT("Hochformat") }

data class Settings(
    val speed: SpinSpeed = SpinSpeed.RPM33,
    val showTonearm: Boolean = true,
    val keepScreenOn: Boolean = false,
    val animateWidgets: Boolean = true,
    val coverBackground: Boolean = true,
    val swipeToSkip: Boolean = true,
    val selectedDesignId: String = Presets.AUTO_ID,
    val bgMode: BgMode = BgMode.COVER_LIGHT,
    val orientation: Orientation = Orientation.AUTO,
    val showcaseOnStart: Boolean = true,
    val showTitle: Boolean = false,
    val burnInShift: Boolean = true,
)

object Prefs {
    private lateinit var sp: SharedPreferences
    private val _settings = MutableStateFlow(Settings())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    fun init(context: Context) {
        sp = context.getSharedPreferences("vynl_settings", Context.MODE_PRIVATE)
        val d = Settings()
        _settings.value = Settings(
            speed = runCatching { SpinSpeed.valueOf(sp.getString("speed", d.speed.name)!!) }.getOrDefault(d.speed),
            showTonearm = sp.getBoolean("tonearm", d.showTonearm),
            keepScreenOn = sp.getBoolean("screenOn", d.keepScreenOn),
            animateWidgets = sp.getBoolean("animWidgets", d.animateWidgets),
            coverBackground = sp.getBoolean("coverBg", d.coverBackground),
            swipeToSkip = sp.getBoolean("swipe", d.swipeToSkip),
            selectedDesignId = sp.getString("design", d.selectedDesignId) ?: d.selectedDesignId,
            bgMode = runCatching { BgMode.valueOf(sp.getString("bg", d.bgMode.name)!!) }.getOrDefault(d.bgMode),
            orientation = runCatching { Orientation.valueOf(sp.getString("orient", d.orientation.name)!!) }.getOrDefault(d.orientation),
            showcaseOnStart = sp.getBoolean("showcaseStart", d.showcaseOnStart),
            showTitle = sp.getBoolean("showTitle", d.showTitle),
            burnInShift = sp.getBoolean("burnIn", d.burnInShift),
        )
    }

    fun update(block: (Settings) -> Settings) {
        val n = block(_settings.value)
        _settings.value = n
        sp.edit()
            .putString("speed", n.speed.name)
            .putBoolean("tonearm", n.showTonearm)
            .putBoolean("screenOn", n.keepScreenOn)
            .putBoolean("animWidgets", n.animateWidgets)
            .putBoolean("coverBg", n.coverBackground)
            .putBoolean("swipe", n.swipeToSkip)
            .putString("design", n.selectedDesignId)
            .putString("bg", n.bgMode.name)
            .putString("orient", n.orientation.name)
            .putBoolean("showcaseStart", n.showcaseOnStart)
            .putBoolean("showTitle", n.showTitle)
            .putBoolean("burnIn", n.burnInShift)
            .apply()
    }
}

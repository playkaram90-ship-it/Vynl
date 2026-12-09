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

data class Settings(
    val speed: SpinSpeed = SpinSpeed.RPM33,
    val showTonearm: Boolean = true,
    val keepScreenOn: Boolean = false,
    val animateWidgets: Boolean = true,
    val coverBackground: Boolean = true,
    val swipeToSkip: Boolean = true,
    val selectedDesignId: String = Presets.CLASSIC_ID,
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
            .apply()
    }
}

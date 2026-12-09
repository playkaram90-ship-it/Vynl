package app.vynl.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Speed presets shown as quick buttons next to the speed slider. */
enum class SpinSpeed(val label: String, val rpm: Float) {
    SLOW("Chill", 16f),
    RPM33("33⅓", 33.333f),
    RPM45("45", 45f),
    RPM78("78", 78f),
}

const val MIN_RPM = 5f
const val MAX_RPM = 90f

enum class BgMode(val label: String) {
    COVER_LIGHT("Cover hell"), COVER_DARK("Cover dunkel"), BLUR("Cover unscharf"), BLACK("Schwarz"), WHITE("Weiß"),
}

enum class TonearmStyle(val label: String) { WHITE("Weiß"), CHROME("Metall"), WOOD("Holz"), BLACK_GOLD("Schwarz-Gold") }

/** Where the lyrics colours come from. */
enum class LyricsColorMode(val label: String) { AUTO("Vom Cover"), WHITE("Schlicht"), CUSTOM("Eigene") }

/** Font pairs: one for Latin text, one for Arabic. */
enum class LyricsFont(val label: String) {
    CLASSIC("Klassisch"), MODERN("Modern"), POSTER("Plakat"), ELEGANT("Elegant"), HAND("Handschrift"), MARKER("Marker"),
}

/** How the lyrics move: scrolling list, or one big line at a time with words popping in. */
enum class LyricsMode(val label: String) { LIST("Liste"), FOCUS("Fokus") }

enum class LyricsAlign(val label: String) { AUTO("Auto"), START("Seite"), CENTER("Mitte") }

enum class Orientation(val label: String) { AUTO("Automatisch"), LANDSCAPE("Quer"), PORTRAIT("Hoch") }

data class Settings(
    val rpm: Float = 33.333f,
    val showTonearm: Boolean = true,
    val animateWidgets: Boolean = true,
    val selectedDesignId: String = Presets.AUTO_ID,
    val bgMode: BgMode = BgMode.COVER_LIGHT,
    val orientation: Orientation = Orientation.AUTO,
    val showcaseOnStart: Boolean = true,
    val showTitle: Boolean = false,
    val showLyrics: Boolean = false,
    val tonearmStyle: TonearmStyle = TonearmStyle.WHITE,
    val lyricsColorMode: LyricsColorMode = LyricsColorMode.AUTO,
    val lyricsColor: Int = 0xFFFF5A8A.toInt(),
    val lyricsFont: LyricsFont = LyricsFont.CLASSIC,
    val lyricsAlign: LyricsAlign = LyricsAlign.AUTO,
    /** Strength of the light reflection on the record, 0 = off. */
    val sheen: Float = 0.55f,
    val lyricsMode: LyricsMode = LyricsMode.LIST,
    /** Lyrics over the whole screen, only a small spinning record in the corner. */
    val lyricsOnly: Boolean = false,
) {
    fun rpmLabel(): String = SpinSpeed.entries.firstOrNull { kotlin.math.abs(it.rpm - rpm) < 0.5f }?.label ?: rpm.toInt().toString()
}

object Prefs {
    private lateinit var sp: SharedPreferences
    private val _settings = MutableStateFlow(Settings())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    fun init(context: Context) {
        sp = context.getSharedPreferences("vynl_settings", Context.MODE_PRIVATE)
        val d = Settings()
        // migrate the old speed enum (v1.0/1.1)
        val legacy = sp.getString("speed", null)?.let { runCatching { SpinSpeed.valueOf(it).rpm }.getOrNull() }
        _settings.value = Settings(
            rpm = sp.getFloat("rpm", legacy ?: d.rpm),
            showTonearm = sp.getBoolean("tonearm", d.showTonearm),
            animateWidgets = sp.getBoolean("animWidgets", d.animateWidgets),
            selectedDesignId = sp.getString("design", d.selectedDesignId) ?: d.selectedDesignId,
            bgMode = runCatching { BgMode.valueOf(sp.getString("bg", d.bgMode.name)!!) }.getOrDefault(d.bgMode),
            orientation = runCatching { Orientation.valueOf(sp.getString("orient", d.orientation.name)!!) }.getOrDefault(d.orientation),
            showcaseOnStart = sp.getBoolean("showcaseStart", d.showcaseOnStart),
            showTitle = sp.getBoolean("showTitle", d.showTitle),
            showLyrics = sp.getBoolean("lyrics", d.showLyrics),
            tonearmStyle = enumOr(sp.getString("armStyle", null), d.tonearmStyle),
            lyricsColorMode = enumOr(sp.getString("lyColorMode", null), d.lyricsColorMode),
            lyricsColor = sp.getInt("lyColor", d.lyricsColor),
            lyricsFont = enumOr(sp.getString("lyFont", null), d.lyricsFont),
            lyricsAlign = enumOr(sp.getString("lyAlign", null), d.lyricsAlign),
            sheen = sp.getFloat("sheen", d.sheen),
            lyricsMode = enumOr(sp.getString("lyMode", null), d.lyricsMode),
            lyricsOnly = sp.getBoolean("lyOnly", d.lyricsOnly),
        )
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, fallback: E): E =
        if (name == null) fallback else runCatching { enumValueOf<E>(name) }.getOrDefault(fallback)

    fun update(block: (Settings) -> Settings) {
        val n = block(_settings.value)
        _settings.value = n
        if (!::sp.isInitialized) return
        sp.edit()
            .putFloat("rpm", n.rpm)
            .putBoolean("tonearm", n.showTonearm)
            .putBoolean("animWidgets", n.animateWidgets)
            .putString("design", n.selectedDesignId)
            .putString("bg", n.bgMode.name)
            .putString("orient", n.orientation.name)
            .putBoolean("showcaseStart", n.showcaseOnStart)
            .putBoolean("showTitle", n.showTitle)
            .putBoolean("lyrics", n.showLyrics)
            .putString("armStyle", n.tonearmStyle.name)
            .putString("lyColorMode", n.lyricsColorMode.name)
            .putInt("lyColor", n.lyricsColor)
            .putString("lyFont", n.lyricsFont.name)
            .putString("lyAlign", n.lyricsAlign.name)
            .putFloat("sheen", n.sheen)
            .putString("lyMode", n.lyricsMode.name)
            .putBoolean("lyOnly", n.lyricsOnly)
            .apply()
    }
}

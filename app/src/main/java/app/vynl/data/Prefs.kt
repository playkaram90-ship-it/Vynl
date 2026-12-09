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
    GRADIENT("Verlauf"), AURORA("Aurora"), SPOTLIGHT("Spotlight"), STARS("Sternenhimmel"),
    WOOD("Holztisch"), CONCRETE("Beton"), LINEN("Leinen"), MARBLE("Marmor");

    /** Drawn as a picture (texture / gradient) rather than one flat colour. */
    val textured get() = ordinal >= GRADIENT.ordinal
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

/** Frame around the album cover. */
enum class CoverFrame(val label: String) {
    NONE("Ohne"), WOOD("Holz"), METAL("Metall"), GOLD("Gold"), MOSAIC("Mosaik"), GALLERY("Galerie"), COLOR("Farbig"),
}

/** How the sung part of a lyrics line fills: clean edge in one colour, or the soft glowing gradient. */
enum class LyricsFill(val label: String) { CLEAN("Klar"), SOFT("Weich") }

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
    // --- layout of the deco scene (all adjustable in the "Layout" panel) ---
    val discScale: Float = 1f,
    val coverScale: Float = 1f,
    /** Cover rotation in degrees (slightly crooked looks nice). */
    val coverTilt: Float = 0f,
    /** Record drawn over the cover instead of behind it. */
    val discOnTop: Boolean = false,
    /** How far the record comes out of the sleeve (0.3 = mostly inside, 1 = fully out). */
    val discOut: Float = 0.72f,
    /** Moves the whole scene, as fraction of the screen. */
    val sceneX: Float = 0f,
    val sceneY: Float = 0f,
    val coverFrame: CoverFrame = CoverFrame.NONE,
    val frameColor: Int = 0xFF2B2B2B.toInt(),
    val lyricsScale: Float = 1f,
    /** Share of the screen used by the lyrics next to the record (landscape). */
    val lyricsWidth: Float = 0.44f,
    val lyricsFill: LyricsFill = LyricsFill.CLEAN,
    /** Built-in designs the user removed from the quick picker. */
    val hiddenDesigns: Set<String> = emptySet(),
) {
    /** Reset only the scene layout. */
    fun withDefaultLayout(): Settings {
        val d = Settings()
        return copy(discScale = d.discScale, coverScale = d.coverScale, coverTilt = d.coverTilt, discOnTop = d.discOnTop,
            discOut = d.discOut, sceneX = d.sceneX, sceneY = d.sceneY, lyricsScale = d.lyricsScale, lyricsWidth = d.lyricsWidth)
    }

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
            discScale = sp.getFloat("discScale", d.discScale),
            coverScale = sp.getFloat("coverScale", d.coverScale),
            coverTilt = sp.getFloat("coverTilt", d.coverTilt),
            discOnTop = sp.getBoolean("discOnTop", d.discOnTop),
            discOut = sp.getFloat("discOut", d.discOut),
            sceneX = sp.getFloat("sceneX", d.sceneX),
            sceneY = sp.getFloat("sceneY", d.sceneY),
            coverFrame = enumOr(sp.getString("frame", null), d.coverFrame),
            frameColor = sp.getInt("frameColor", d.frameColor),
            lyricsScale = sp.getFloat("lyScale", d.lyricsScale),
            lyricsWidth = sp.getFloat("lyWidth", d.lyricsWidth),
            lyricsFill = enumOr(sp.getString("lyFill", null), d.lyricsFill),
            hiddenDesigns = sp.getStringSet("hidden", null)?.toSet() ?: d.hiddenDesigns,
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
            .putFloat("discScale", n.discScale)
            .putFloat("coverScale", n.coverScale)
            .putFloat("coverTilt", n.coverTilt)
            .putBoolean("discOnTop", n.discOnTop)
            .putFloat("discOut", n.discOut)
            .putFloat("sceneX", n.sceneX)
            .putFloat("sceneY", n.sceneY)
            .putString("frame", n.coverFrame.name)
            .putInt("frameColor", n.frameColor)
            .putFloat("lyScale", n.lyricsScale)
            .putFloat("lyWidth", n.lyricsWidth)
            .putString("lyFill", n.lyricsFill.name)
            .putStringSet("hidden", n.hiddenDesigns)
            .apply()
    }
}

package app.vynl.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Speed presets shown as quick buttons next to the speed slider. */
enum class SpinSpeed(val label: String, val rpm: Float) {
    SLOWER("Sanft", 9f),
    SLOW("Chill", 13f),
    EASY("Locker", 20f),
    RPM33("33⅓", 33.333f),
    RPM45("45", 45f),
    RPM78("78", 78f),
}

const val MIN_RPM = 5f
const val MAX_RPM = 90f

enum class BgMode(val label: String) {
    COVER_LIGHT("Cover hell"), COVER_DARK("Dunkel"), BLUR("Cover unscharf"), BLACK("Schwarz"), WHITE("Weiß"),
    GRADIENT("Verlauf"), AURORA("Aurora"), SPOTLIGHT("Spotlight"), STARS("Sternenhimmel"),
    WOOD("Holztisch"), CONCRETE("Beton"), LINEN("Leinen"), MARBLE("Marmor"),
    VELVET("Samt"), NEON("Neon"), SUNSET("Sonnenuntergang"), RAIN("Regenfenster"), WINTER("Winterfenster"),
    PHOTO("Eigenes Bild"), VIDEO("Video / GIF"), MESH("Farbfluss");

    /** Painted in code (texture / gradient) rather than one flat colour. */
    val textured get() = ordinal >= GRADIENT.ordinal && this != PHOTO && this != VIDEO && this != MESH

    /** Moves by itself (video, GIF, flowing colours). */
    val live get() = this == VIDEO || this == MESH

    /** Has moving drops on the glass. */
    val animated get() = this == RAIN || this == WINTER
}

/** Font of the clock. */
enum class ClockFont(val label: String) {
    MODERN("Modern"), THIN("Dünn"), CLASSIC("Klassisch"), ELEGANT("Elegant"), POSTER("Plakat"), HAND("Handschrift"), MARKER("Marker"), DIGITAL("Digital"),
}

/** Where the clock colour comes from. "Cover dunkel" = deep, dark tones of the cover. */
enum class ClockColor(val label: String) { AUTO("Passend"), DARK("Dunkel"), WHITE("Schlicht"), CUSTOM("Eigene") }

/** How the clock is drawn. */
enum class ClockEffect(val label: String) {
    PLAIN("Schlicht"), SHADOW("Schatten"), NEON("Neon"), REFLECT("Spiegelung"), OUTLINE("Umriss"), GRADIENT("Verlauf"),
}

enum class ClockPos(val label: String) {
    TOP_LEFT("Oben links"), TOP_CENTER("Oben Mitte"), TOP_RIGHT("Oben rechts"), BOTTOM_LEFT("Unten links"), BOTTOM_RIGHT("Unten rechts"),
}

/** Small song title + artist under the cover. */
enum class SongInfo(val label: String) { OFF("Aus"), PLAIN("Schlicht"), GRADIENT("Farbverlauf"), CUSTOM("Eigene") }

/** Font of the song title + artist ("Standard" = the app's font, the others = the lyrics fonts). */
enum class TitleFont(val label: String, val lyrics: LyricsFont?) {
    APP("Standard", null), CLASSIC("Klassisch", LyricsFont.CLASSIC), MODERN("Modern", LyricsFont.MODERN), POSTER("Plakat", LyricsFont.POSTER),
    ELEGANT("Elegant", LyricsFont.ELEGANT), HAND("Hand", LyricsFont.HAND), MARKER("Marker", LyricsFont.MARKER),
}

/** Wet window glass in front of any background (also your own photo). */
enum class GlassFx(val label: String) { OFF("Aus"), RAIN("Regen"), SNOW("Schnee") }

/** Light that moves with the music around the record. */
enum class Visualizer(val label: String) { OFF("Aus"), GLOW("Leuchtring"), BARS("Balken"), WAVE("Welle"), HAIRLINE("Haarlinie") }

enum class TonearmStyle(val label: String) { WHITE("Weiß"), CHROME("Metall"), WOOD("Holz"), BLACK_GOLD("Schwarz-Gold") }

/** Where the lyrics colours come from. */
enum class LyricsColorMode(val label: String) { AUTO("Passend"), WHITE("Schlicht"), CUSTOM("Eigene") }

/** Font pairs: one for Latin text, one for Arabic. */
enum class LyricsFont(val label: String) {
    CLASSIC("Klassisch"), MODERN("Modern"), POSTER("Plakat"), ELEGANT("Elegant"), HAND("Handschrift"), MARKER("Marker"),
}

/** How the lyrics move: scrolling list, or one big line at a time with words popping in. */
enum class LyricsMode(val label: String) { LIST("Liste"), FOCUS("Fokus"), POP("Wort-Pop"), WAVE("Farbwelle"), STORY("Story"), TYPE("Tippen"), KARAOKE("Karaoke"), KINO("Kino"), FALL("Fallen"), DECODE("Decode"), COLLAGE("Collage") }

enum class LyricsAlign(val label: String) { AUTO("Auto"), START("Seite"), CENTER("Mitte") }

/**
 * Where the lyrics stand: next to the record, alone over the whole screen, as film subtitles at the bottom
 * (the record keeps its full size) or as one big editorial quote.
 */
enum class LyricsStage(val label: String) { SIDE("Mit Platte"), FULL("Nur Lyrics"), SUBTITLE("Untertitel"), POSTER("Poster") }

/** Font for Arabic / Persian lyrics. "Passend" = the partner of the chosen Latin font. */
enum class ArabicFont(val label: String) { AUTO("Passend"), AMIRI("Amiri"), RUQAA("Ruqaa"), LALEZAR("Lalezar"), RAKKAS("Rakkas") }

/** Frame around the album cover. */
enum class CoverFrame(val label: String) {
    NONE("Ohne"), WOOD("Holz"), METAL("Metall"), GOLD("Gold"), MOSAIC("Mosaik"), GALLERY("Galerie"), COLOR("Farbig"),
}

/** How the sung part of a lyrics line fills: clean edge in one colour, or the soft glowing gradient. */
enum class LyricsFill(val label: String) { CLEAN("Klar"), SOFT("Weich") }

enum class Orientation(val label: String) { AUTO("Automatisch"), LANDSCAPE("Quer"), PORTRAIT("Hoch") }

/** How a video background moves with the music. */
enum class VideoSync(val label: String) {
    LOOP("Läuft immer"), MUSIC("Mit der Musik"), SONG("Neu bei jedem Lied")
}

/** How the buttons in the Deko-Modus show up. */
enum class DecoConsole(val label: String, val tv: Boolean) {
    CLASSIC("Klassisch", true), PILL("Mini-Pille", true), FREE("Frei", false), HIDDEN("Unsichtbar", false)
}

data class Settings(
    val rpm: Float = 33.333f,
    val showTonearm: Boolean = true,
    val animateWidgets: Boolean = true,
    /** Small Vinyla notification while music plays (current lyric line, tap opens the record). */
    val nowPlayingNotif: Boolean = true,
    /** Background of the lyrics widget: 0 = like the app, 1 = blurred cover, 2 = own photo. */
    val lyricsWidgetBg: Int = 0,
    val selectedDesignId: String = Presets.AUTO_ID,
    val bgMode: BgMode = BgMode.COVER_LIGHT,
    val orientation: Orientation = Orientation.AUTO,
    val showcaseOnStart: Boolean = true,
    /** TV: when YouTube stops because Vinyla came to the front, bring it back and lie on top of it. */
    val tvOverlay: Boolean = true,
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
    /** Whole scene bigger / smaller (pinch with two fingers). */
    val sceneZoom: Float = 1f,
    val coverFrame: CoverFrame = CoverFrame.NONE,
    val frameColor: Int = 0xFF2B2B2B.toInt(),
    val lyricsScale: Float = 1f,
    /** Share of the screen used by the lyrics next to the record (landscape). */
    val lyricsWidth: Float = 0.44f,
    /** Portrait: share of the screen height the lyrics get (the record sits above). */
    val lyricsHeight: Float = 0.5f,
    /** With a gallery photo behind: colours from the cover instead of the photo. */
    val colorFromCover: Boolean = false,
    val lyricsFill: LyricsFill = LyricsFill.CLEAN,
    /** Lyrics on the left, record on the right (landscape). */
    val lyricsLeft: Boolean = false,
    /** Built-in designs the user removed from the quick picker. */
    val hiddenDesigns: Set<String> = emptySet(),
    // --- clock ---
    val showClock: Boolean = false,
    val clockFont: ClockFont = ClockFont.THIN,
    val clockEffect: ClockEffect = ClockEffect.SHADOW,
    val clockColorMode: ClockColor = ClockColor.WHITE,
    val clockColor: Int = 0xFFFF4FD8.toInt(),
    val clockPos: ClockPos = ClockPos.TOP_LEFT,
    val clockScale: Float = 1f,
    val clock24h: Boolean = true,
    val clockSeconds: Boolean = false,
    val clockDate: Boolean = true,
    /** Clock moved by hand, as fraction of the screen. */
    /** With every new song the clock gets its own matching style (font, effect, colours from the cover). */
    val clockAuto: Boolean = false,
    val clockDX: Float = 0f,
    val clockDY: Float = 0f,
    // --- effects ---
    val visualizer: Visualizer = Visualizer.OFF,
    val vizStrength: Float = 0.7f,
    /** Use the real sound (needs the audio permission) instead of a gentle simulated pulse. */
    val realBeat: Boolean = false,
    /** Colour of the music light: from the cover (changes with every song), plain white, or own. */
    val vizColorMode: LyricsColorMode = LyricsColorMode.AUTO,
    val vizColor: Int = 0xFF22E6FF.toInt(),
    /** Dust and scratches on the record, 0 = clean. */
    val dust: Float = 0f,
    /** Every song gets its own look (always the same one for the same song). */
    val autoLook: Boolean = false,
    val songInfo: SongInfo = SongInfo.GRADIENT,
    val glassFx: GlassFx = GlassFx.OFF,
    /** Own background photo: how blurry (0 = sharp) and how much darker. */
    val photoBlur: Float = 0.25f,
    val photoDim: Float = 0.15f,
    /** Several own photos: a different one for every song. */
    val photoRotate: Boolean = false,
    /**
     * "Alles passt sich an": lyrics, music light, clock and cover frame take their colours from the leading
     * picture - your own photo when it is the background, otherwise the cover of the song - new with every song.
     */
    val autoMatch: Boolean = true,
    /** Where "Überrasch mich" takes backgrounds from: 0 = mixed, 1 = only the app's, 2 = only my photos. */
    val surpriseBg: Int = 0,
    /** Nachtuhr comes by itself when the device charges and nobody touches it for a while. */
    val standAuto: Boolean = false,
    /** "Echtes Milchglas": live blur behind the glass bars (Android 12+, not on TVs). Off = tinted glass, saves battery. */
    val glassBlur: Boolean = true,
    /** Deko-Modus console: classic buttons on tap, always-there mini pill, free floating console or only gestures. */
    val decoConsole: DecoConsole = DecoConsole.CLASSIC,
    /** Size and see-through of the mini pill / free console. */
    val consoleScale: Float = 1f,
    val consoleAlpha: Float = 1f,
    /** Where the free console sits (0..1 of the screen, centre of the console). */
    val consoleX: Float = 0.5f,
    val consoleY: Float = 0.86f,
    /** A soft light streak on the record that follows how the phone is tilted. */
    val tiltSheen: Boolean = true,
    /** Video / GIF background: how it follows the music, darker, softer, darker edges. */
    val videoSync: VideoSync = VideoSync.MUSIC,
    val videoDim: Float = 0.25f,
    val videoBlur: Float = 0f,
    val vignette: Float = 0.35f,
    /** Lyrics list: lines around the sung one go soft and blurry (depth of field), sharp again while scrolling. */
    val lyricsDepth: Boolean = true,
    val arabicFont: ArabicFont = ArabicFont.AUTO,
    /** Untertitel / Poster (Neben Platte and Nur Lyrics still come from [lyricsOnly]). */
    val lyricsStage: LyricsStage = LyricsStage.SIDE,
    /** "Eigene" song title: colour (two = gradient), font and size. */
    val songColorA: Int = 0xFFFFC2D6.toInt(),
    val songColorB: Int = 0xFF9D8CFF.toInt(),
    val songGradient: Boolean = true,
    val songFont: TitleFont = TitleFont.APP,
    val songScale: Float = 1f,
) {
    /** Where the lyrics stand right now. */
    val stage: LyricsStage get() = if (lyricsOnly) LyricsStage.FULL else if (lyricsStage == LyricsStage.FULL) LyricsStage.SIDE else lyricsStage

    /** Choose where the lyrics stand (keeps [lyricsOnly] in step). */
    fun withStage(st: LyricsStage): Settings = copy(lyricsOnly = st == LyricsStage.FULL, lyricsStage = st)

    /** Reset only the scene layout. */
    fun withDefaultLayout(): Settings {
        val d = Settings()
        return copy(discScale = d.discScale, coverScale = d.coverScale, coverTilt = d.coverTilt, discOnTop = d.discOnTop,
            discOut = d.discOut, sceneX = d.sceneX, sceneY = d.sceneY, sceneZoom = d.sceneZoom, lyricsScale = d.lyricsScale, lyricsWidth = d.lyricsWidth, lyricsHeight = d.lyricsHeight)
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
            nowPlayingNotif = sp.getBoolean("npNotif", d.nowPlayingNotif),
            lyricsWidgetBg = sp.getInt("lyWidgetBg", d.lyricsWidgetBg),
            selectedDesignId = sp.getString("design", d.selectedDesignId) ?: d.selectedDesignId,
            bgMode = runCatching { BgMode.valueOf(sp.getString("bg", d.bgMode.name)!!) }.getOrDefault(d.bgMode),
            orientation = runCatching { Orientation.valueOf(sp.getString("orient", d.orientation.name)!!) }.getOrDefault(d.orientation),
            showcaseOnStart = sp.getBoolean("showcaseStart", d.showcaseOnStart),
            tvOverlay = sp.getBoolean("tvOverlay", d.tvOverlay),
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
            sceneZoom = sp.getFloat("sceneZoom", d.sceneZoom),
            coverFrame = enumOr(sp.getString("frame", null), d.coverFrame),
            frameColor = sp.getInt("frameColor", d.frameColor),
            lyricsScale = sp.getFloat("lyScale", d.lyricsScale),
            lyricsWidth = sp.getFloat("lyWidth", d.lyricsWidth),
            lyricsHeight = sp.getFloat("lyHeight", d.lyricsHeight),
            colorFromCover = sp.getBoolean("colorCover", d.colorFromCover),
            lyricsFill = enumOr(sp.getString("lyFill", null), d.lyricsFill),
            lyricsLeft = sp.getBoolean("lyLeft", d.lyricsLeft),
            hiddenDesigns = sp.getStringSet("hidden", null)?.toSet() ?: d.hiddenDesigns,
            showClock = sp.getBoolean("clock", d.showClock),
            clockFont = enumOr(sp.getString("clFont", null), d.clockFont),
            clockEffect = enumOr(sp.getString("clFx", null), d.clockEffect),
            clockColorMode = enumOr(sp.getString("clColorMode", null), d.clockColorMode),
            clockColor = sp.getInt("clColor", d.clockColor),
            clockPos = enumOr(sp.getString("clPos", null), d.clockPos),
            clockScale = sp.getFloat("clScale", d.clockScale),
            clock24h = sp.getBoolean("cl24", d.clock24h),
            clockSeconds = sp.getBoolean("clSec", d.clockSeconds),
            clockDate = sp.getBoolean("clDate", d.clockDate),
            clockAuto = sp.getBoolean("clAuto", d.clockAuto),
            clockDX = sp.getFloat("clDX", d.clockDX),
            clockDY = sp.getFloat("clDY", d.clockDY),
            visualizer = enumOr(sp.getString("viz", null), d.visualizer),
            vizStrength = sp.getFloat("vizStr", d.vizStrength),
            realBeat = sp.getBoolean("realBeat", d.realBeat),
            vizColorMode = enumOr(sp.getString("vizColorMode", null), d.vizColorMode),
            vizColor = sp.getInt("vizColor", d.vizColor),
            dust = sp.getFloat("dust", d.dust),
            autoLook = sp.getBoolean("autoLook", d.autoLook),
            songInfo = enumOr(sp.getString("songInfo", null), d.songInfo),
            glassFx = enumOr(sp.getString("glassFx", null), d.glassFx),
            photoBlur = sp.getFloat("photoBlur", d.photoBlur),
            photoDim = sp.getFloat("photoDim", d.photoDim),
            photoRotate = sp.getBoolean("photoRotate", d.photoRotate),
            autoMatch = sp.getBoolean("autoMatch", d.autoMatch),
            surpriseBg = sp.getInt("surpriseBg", d.surpriseBg),
            standAuto = sp.getBoolean("standAuto", d.standAuto),
            glassBlur = sp.getBoolean("glassBlur", d.glassBlur),
            decoConsole = runCatching { DecoConsole.valueOf(sp.getString("decoConsole", d.decoConsole.name)!!) }.getOrDefault(d.decoConsole),
            consoleScale = sp.getFloat("consoleScale", d.consoleScale),
            consoleAlpha = sp.getFloat("consoleAlpha", d.consoleAlpha),
            consoleX = sp.getFloat("consoleX", d.consoleX),
            consoleY = sp.getFloat("consoleY", d.consoleY),
            tiltSheen = sp.getBoolean("tiltSheen", d.tiltSheen),
            videoSync = runCatching { VideoSync.valueOf(sp.getString("videoSync", d.videoSync.name)!!) }.getOrDefault(d.videoSync),
            videoDim = sp.getFloat("videoDim", d.videoDim),
            videoBlur = sp.getFloat("videoBlur", d.videoBlur),
            vignette = sp.getFloat("vignette", d.vignette),
            lyricsDepth = sp.getBoolean("lyDepth", d.lyricsDepth),
            arabicFont = enumOr(sp.getString("arFont", null), d.arabicFont),
            lyricsStage = enumOr(sp.getString("lyStage", null), d.lyricsStage),
            songColorA = sp.getInt("songCA", d.songColorA),
            songColorB = sp.getInt("songCB", d.songColorB),
            songGradient = sp.getBoolean("songGrad", d.songGradient),
            songFont = enumOr(sp.getString("songFont", null), d.songFont),
            songScale = sp.getFloat("songScale", d.songScale),
        )
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, fallback: E): E =
        if (name == null) fallback else runCatching { enumValueOf<E>(name) }.getOrDefault(fallback)

    // ---- saved arrangements: record + sleeve + frame + lyrics + clock placement, 5 slots ----

    private val memSlots = HashMap<Int, String>()
    private val _slotsVersion = MutableStateFlow(0)
    val slotsVersion: StateFlow<Int> = _slotsVersion.asStateFlow()

    private fun slotJson(i: Int): String? = if (::sp.isInitialized) sp.getString("slot$i", null) else memSlots[i]

    fun hasSlot(i: Int) = slotJson(i) != null

    fun saveSlot(i: Int) {
        val s = _settings.value
        val o = org.json.JSONObject()
            .put("discScale", s.discScale.toDouble()).put("coverScale", s.coverScale.toDouble()).put("coverTilt", s.coverTilt.toDouble())
            .put("discOnTop", s.discOnTop).put("discOut", s.discOut.toDouble()).put("sceneX", s.sceneX.toDouble()).put("sceneY", s.sceneY.toDouble())
            .put("sceneZoom", s.sceneZoom.toDouble()).put("lyricsScale", s.lyricsScale.toDouble()).put("lyricsWidth", s.lyricsWidth.toDouble())
            .put("lyricsLeft", s.lyricsLeft).put("coverFrame", s.coverFrame.name).put("frameColor", s.frameColor)
            .put("clockPos", s.clockPos.name).put("clockDX", s.clockDX.toDouble()).put("clockDY", s.clockDY.toDouble()).put("clockScale", s.clockScale.toDouble())
            .toString()
        if (::sp.isInitialized) sp.edit().putString("slot$i", o).apply() else memSlots[i] = o
        _slotsVersion.value++
    }

    fun loadSlot(i: Int): Boolean {
        val o = slotJson(i)?.let { runCatching { org.json.JSONObject(it) }.getOrNull() } ?: return false
        fun f(k: String, d: Float) = o.optDouble(k, d.toDouble()).toFloat()
        update { s ->
            s.copy(
                discScale = f("discScale", s.discScale), coverScale = f("coverScale", s.coverScale), coverTilt = f("coverTilt", s.coverTilt),
                discOnTop = o.optBoolean("discOnTop", s.discOnTop), discOut = f("discOut", s.discOut), sceneX = f("sceneX", s.sceneX),
                sceneY = f("sceneY", s.sceneY), sceneZoom = f("sceneZoom", s.sceneZoom), lyricsScale = f("lyricsScale", s.lyricsScale),
                lyricsWidth = f("lyricsWidth", s.lyricsWidth), lyricsLeft = o.optBoolean("lyricsLeft", s.lyricsLeft),
                coverFrame = enumOr(o.optString("coverFrame", null), s.coverFrame), frameColor = o.optInt("frameColor", s.frameColor),
                clockPos = enumOr(o.optString("clockPos", null), s.clockPos), clockDX = f("clockDX", s.clockDX), clockDY = f("clockDY", s.clockDY),
                clockScale = f("clockScale", s.clockScale),
            )
        }
        return true
    }

    fun update(block: (Settings) -> Settings) {
        val n = block(_settings.value)
        _settings.value = n
        if (!::sp.isInitialized) return
        sp.edit()
            .putFloat("rpm", n.rpm)
            .putBoolean("tonearm", n.showTonearm)
            .putBoolean("animWidgets", n.animateWidgets)
            .putBoolean("npNotif", n.nowPlayingNotif)
            .putInt("lyWidgetBg", n.lyricsWidgetBg)
            .putString("design", n.selectedDesignId)
            .putString("bg", n.bgMode.name)
            .putString("orient", n.orientation.name)
            .putBoolean("showcaseStart", n.showcaseOnStart)
            .putBoolean("tvOverlay", n.tvOverlay)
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
            .putFloat("sceneZoom", n.sceneZoom)
            .putString("frame", n.coverFrame.name)
            .putInt("frameColor", n.frameColor)
            .putFloat("lyScale", n.lyricsScale)
            .putFloat("lyWidth", n.lyricsWidth)
            .putFloat("lyHeight", n.lyricsHeight)
            .putBoolean("colorCover", n.colorFromCover)
            .putString("lyFill", n.lyricsFill.name)
            .putBoolean("lyLeft", n.lyricsLeft)
            .putStringSet("hidden", n.hiddenDesigns)
            .putBoolean("clock", n.showClock)
            .putString("clFont", n.clockFont.name)
            .putString("clFx", n.clockEffect.name)
            .putString("clColorMode", n.clockColorMode.name)
            .putInt("clColor", n.clockColor)
            .putString("clPos", n.clockPos.name)
            .putFloat("clScale", n.clockScale)
            .putBoolean("cl24", n.clock24h)
            .putBoolean("clSec", n.clockSeconds)
            .putBoolean("clDate", n.clockDate)
            .putBoolean("clAuto", n.clockAuto)
            .putFloat("clDX", n.clockDX)
            .putFloat("clDY", n.clockDY)
            .putString("viz", n.visualizer.name)
            .putFloat("vizStr", n.vizStrength)
            .putBoolean("realBeat", n.realBeat)
            .putString("vizColorMode", n.vizColorMode.name)
            .putInt("vizColor", n.vizColor)
            .putFloat("dust", n.dust)
            .putBoolean("autoLook", n.autoLook)
            .putString("songInfo", n.songInfo.name)
            .putString("glassFx", n.glassFx.name)
            .putFloat("photoBlur", n.photoBlur)
            .putFloat("photoDim", n.photoDim)
            .putBoolean("photoRotate", n.photoRotate)
            .putBoolean("autoMatch", n.autoMatch)
            .putInt("surpriseBg", n.surpriseBg)
            .putBoolean("standAuto", n.standAuto)
            .putBoolean("glassBlur", n.glassBlur)
            .putString("decoConsole", n.decoConsole.name)
            .putFloat("consoleScale", n.consoleScale)
            .putFloat("consoleAlpha", n.consoleAlpha)
            .putFloat("consoleX", n.consoleX)
            .putFloat("consoleY", n.consoleY)
            .putBoolean("tiltSheen", n.tiltSheen)
            .putString("videoSync", n.videoSync.name)
            .putFloat("videoDim", n.videoDim)
            .putFloat("videoBlur", n.videoBlur)
            .putFloat("vignette", n.vignette)
            .putBoolean("lyDepth", n.lyricsDepth)
            .putString("arFont", n.arabicFont.name)
            .putString("lyStage", n.lyricsStage.name)
            .putInt("songCA", n.songColorA)
            .putInt("songCB", n.songColorB)
            .putBoolean("songGrad", n.songGradient)
            .putString("songFont", n.songFont.name)
            .putFloat("songScale", n.songScale)
            .apply()
    }
}

/** Turns "Alles passt sich an" on: every colour follows the leading picture again. */
fun Settings.matchAll(): Settings = copy(
    autoMatch = true,
    lyricsColorMode = LyricsColorMode.AUTO,
    vizColorMode = LyricsColorMode.AUTO,
    clockColorMode = ClockColor.AUTO,
)

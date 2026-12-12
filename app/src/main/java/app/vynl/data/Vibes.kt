package app.vynl.data

/**
 * Four finished moods, one tap each: record, background, lyrics, clock, music light and title in one go.
 * They are just settings - so Google sync takes them to every device by itself, and the PC has the same four
 * (desktop/web/js/vibes.js, same names and values).
 */
enum class Vibe(val label: String, val sub: String, val colors: List<Long>, val apply: (Settings) -> Settings) {
    LIQUID_NIGHT("Liquid Night", "Galaxie-Platte, Farbfluss, Haarlinie", listOf(0xFF1B1F5E, 0xFF6A3DE8, 0xFF00D1FF), {
        it.copy(
            selectedDesignId = "preset_galaxy", bgMode = BgMode.MESH, showLyrics = true, lyricsMode = LyricsMode.LIST, lyricsFont = LyricsFont.MODERN,
            lyricsColorMode = LyricsColorMode.AUTO, lyricsDepth = true, visualizer = Visualizer.HAIRLINE, vizStrength = 0.8f,
            vizColorMode = LyricsColorMode.AUTO, tonearmStyle = TonearmStyle.CHROME, sheen = 0.7f, dust = 0f, coverFrame = CoverFrame.NONE,
            showClock = true, clockFont = ClockFont.THIN, clockEffect = ClockEffect.NEON, clockColorMode = ClockColor.AUTO,
            songInfo = SongInfo.GRADIENT, glassFx = GlassFx.OFF,
        )
    }),
    WARM_VINYL("Warm Vinyl", "Holztisch, Espresso-Platte, Staub", listOf(0xFF3B2416, 0xFFA8652F, 0xFFF2C38B), {
        it.copy(
            selectedDesignId = "preset_espresso", bgMode = BgMode.WOOD, showLyrics = true, lyricsMode = LyricsMode.FOCUS, lyricsFont = LyricsFont.ELEGANT,
            lyricsColorMode = LyricsColorMode.AUTO, visualizer = Visualizer.GLOW, vizStrength = 0.5f, vizColorMode = LyricsColorMode.AUTO,
            tonearmStyle = TonearmStyle.WOOD, sheen = 0.45f, dust = 0.35f, coverFrame = CoverFrame.WOOD,
            showClock = true, clockFont = ClockFont.CLASSIC, clockEffect = ClockEffect.SHADOW, clockColorMode = ClockColor.AUTO,
            songInfo = SongInfo.PLAIN, glassFx = GlassFx.OFF,
        )
    }),
    ARABIC("Kalligrafie", "Gold, Samt, arabische Schrift", listOf(0xFF2A0F2E, 0xFF7A2E4F, 0xFFE9C46A), {
        it.copy(
            selectedDesignId = "preset_gold_metal", bgMode = BgMode.VELVET, showLyrics = true, lyricsMode = LyricsMode.FOCUS, lyricsFont = LyricsFont.ELEGANT,
            arabicFont = ArabicFont.RUQAA, lyricsColorMode = LyricsColorMode.CUSTOM, lyricsColor = 0xFFE9C46A.toInt(),
            visualizer = Visualizer.WAVE, vizStrength = 0.55f, vizColorMode = LyricsColorMode.CUSTOM, vizColor = 0xFFE9C46A.toInt(),
            tonearmStyle = TonearmStyle.BLACK_GOLD, sheen = 0.6f, dust = 0.1f, coverFrame = CoverFrame.GOLD,
            showClock = true, clockFont = ClockFont.ELEGANT, clockEffect = ClockEffect.GRADIENT, clockColorMode = ClockColor.CUSTOM, clockColor = 0xFFE9C46A.toInt(),
            songInfo = SongInfo.CUSTOM, songFont = TitleFont.ELEGANT, songGradient = true,
            songColorA = 0xFFFFE29A.toInt(), songColorB = 0xFFD4A24C.toInt(), glassFx = GlassFx.OFF,
        )
    }),
    MINIMAL_GLASS("Minimal Glass", "Klare Platte, unscharf, ruhig", listOf(0xFF20262E, 0xFF8FA3B8, 0xFFF4F7FA), {
        it.copy(
            selectedDesignId = "preset_clear_glass", bgMode = BgMode.BLUR, showLyrics = true, lyricsMode = LyricsMode.LIST, lyricsFont = LyricsFont.MODERN,
            lyricsColorMode = LyricsColorMode.WHITE, lyricsDepth = true, visualizer = Visualizer.HAIRLINE, vizStrength = 0.6f,
            vizColorMode = LyricsColorMode.WHITE, tonearmStyle = TonearmStyle.WHITE, sheen = 0.4f, dust = 0f, coverFrame = CoverFrame.NONE,
            showClock = false, songInfo = SongInfo.PLAIN, glassBlur = true, glassFx = GlassFx.OFF,
        )
    });

    companion object {
        /** The mood the current settings match, if any (for the tick on its tile). */
        fun of(s: Settings): Vibe? = entries.firstOrNull { v -> v.apply(s) == s }
    }
}

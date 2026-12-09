package app.vynl.data

/**
 * Awards like real records get: the more often you hear a song, the shinier its sleeve on the shelf.
 * Gold from 10 plays, Platin from 25, Diamant from 50.
 */
enum class Award(val label: String, val from: Int, val colors: List<Long>) {
    GOLD("Gold-Platte", 10, listOf(0xFFFFE7A3, 0xFFD4A33B, 0xFF8C6418, 0xFFF6D27A)),
    PLATIN("Platin-Platte", 25, listOf(0xFFFFFFFF, 0xFFC9D1DC, 0xFF7D8896, 0xFFEFF3F8)),
    DIAMANT("Diamant-Platte", 50, listOf(0xFFE9FBFF, 0xFF9EE7FF, 0xFFB79CFF, 0xFFFFFFFF));

    companion object {
        fun of(plays: Int): Award? = entries.lastOrNull { plays >= it.from }
        /** The award a song just reached with this play, if any. */
        fun reached(before: Int, after: Int): Award? = of(after)?.takeIf { it != of(before) }
    }
}

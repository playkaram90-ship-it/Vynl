package app.vynl.lyrics

import java.text.Normalizer

/** Cleans up song/artist names as reported by players (YouTube Music, Spotify, ...). */
object Names {
    private val noise = listOf(
        "official", "video", "music video", "audio", "lyric", "lyrics", "visualizer", "visualiser", "hd", "4k", "hq",
        "remaster", "remastered", "live", "version", "edit", "mix", "explicit", "clean", "clip", "mv", "performance",
        "فيديو", "كليب", "حصري", "اوديو", "أوديو", "رسمي", "الرسمي", "كلمات", "بالكلمات", "لايف",
    )
    private val bracket = Regex("""\s*[(\[【「]([^)\]】」]*)[)\]】」]""")
    private val feat = Regex("""\s+(feat\.?|ft\.?|featuring|prod\.?)\s.*$""", RegexOption.IGNORE_CASE)
    private val artistNoise = Regex("""(\s*-\s*topic$)|(vevo$)|(\s+official$)|(\s+music$)|(\s+tv$)""", RegexOption.IGNORE_CASE)

    fun clean(rawTitle: String, rawArtist: String): Pair<String, String> {
        var title = rawTitle.trim()
        var artist = rawArtist.trim().replace(artistNoise, "").trim()
        // drop bracketed parts that are only noise: "(Official Video)", "[Lyrics]", "(فيديو كليب)"
        title = bracket.replace(title) { m ->
            val inner = m.groupValues[1].lowercase()
            if (noise.any { inner.contains(it) } || inner.startsWith("feat") || inner.startsWith("ft")) "" else m.value
        }.trim()
        // "Title | Album" / "Title || something"
        title = title.substringBefore(" | ").substringBefore(" || ").trim()
        // "Artist - Title" (typical for videos)
        val parts = title.split(" - ", " – ", " — ").map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size >= 2) {
            val first = parts.first()
            title = when {
                artist.isBlank() || similarity(first, artist) > 0.5 || first.contains(artist, true) || artist.contains(first, true) -> {
                    if (artist.isBlank()) artist = first
                    parts.drop(1).joinToString(" - ")
                }
                noise.any { parts.last().lowercase().contains(it) } -> parts.dropLast(1).joinToString(" - ")
                else -> title
            }
        }
        title = title.replace(feat, "").trim().trim('-', '–', '|', ' ')
        artist = artist.replace(feat, "").split(",", " & ", " x ", " و ").first().trim()
        return (title.ifBlank { rawTitle.trim() }) to artist
    }

    /**
     * Ways to write the same title: as given, each half of "Song / أغنية", without any brackets,
     * without "- Remastered 2011" style endings.
     */
    fun titleVariants(title: String): List<String> {
        val out = LinkedHashSet<String>()
        out += title
        title.split(" / ", " ／ ", "/").map { it.trim() }.filter { it.length > 1 }.takeIf { it.size > 1 }?.let { out.addAll(it) }
        out += bracket.replace(title, "").trim()
        out += title.substringBefore(" - ").trim()
        return out.filter { it.isNotBlank() }.take(4)
    }

    private fun norm(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("[^\\p{L}\\p{N} ]"), " ").replace(Regex("\\s+"), " ").trim()

    /** 0..1, word overlap of two names (works for Latin and Arabic script). */
    fun similarity(a: String, b: String): Double {
        val x = norm(a)
        val y = norm(b)
        if (x.isEmpty() || y.isEmpty()) return 0.0
        if (x == y) return 1.0
        if (x.contains(y) || y.contains(x)) return 0.85
        val wa = x.split(" ").toSet()
        val wb = y.split(" ").toSet()
        return (wa intersect wb).size.toDouble() / maxOf(wa.size, wb.size)
    }
}

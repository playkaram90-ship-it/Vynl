package app.vynl.data

import org.json.JSONObject
import java.util.UUID

enum class VinylStyle(val label: String, val usesAccents: Boolean, val usesOpacity: Boolean, val auto: Boolean = false) {
    AUTO("Auto Marmor", false, false, true),
    AUTO_SPLATTER("Auto Splatter", false, false, true),
    AUTO_SOLID("Auto Uni", false, false, true),
    AUTO_SPLIT("Auto Zweifarbig", false, false, true),
    AUTO_GALAXY("Auto Galaxie", false, false, true),
    AUTO_FLORAL("Auto Blumen", false, false, true),
    AUTO_SMOKE("Auto Rauchglas", false, false, true),
    CLASSIC("Klassisch", false, false),
    COLOR("Farbig", false, true),
    SPLATTER("Splatter", true, true),
    MARBLE("Marmor", true, true),
    SPLIT("Zweifarbig", true, true),
    GALAXY("Galaxie", true, false),
    PICTURE("Bild-Vinyl", false, false),
    FLORAL("Blumen", true, false),
    SMOKE("Rauchglas", true, true),
    CLEAR("Klarglas", false, true),
    FROSTED("Milchglas", false, true),
    METAL("Metallic", false, false),
    CD("Retro-CD", false, false),
}

enum class LabelMode(val label: String) { TEXT("Songtitel"), COVER("Cover"), COLOR("Farbig"), BIG_COVER("Cover XL") }

data class VinylDesign(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Mein Vinyl",
    val style: VinylStyle = VinylStyle.CLASSIC,
    val baseColor: Int = 0xFF151515.toInt(),
    val accent1: Int = 0xFFFF4F8B.toInt(),
    val accent2: Int = 0xFF3FD0FF.toInt(),
    val opacity: Float = 0.9f,
    val labelMode: LabelMode = LabelMode.COVER,
    val labelColor: Int = 0xFFFFB547.toInt(),
    val labelTextColor: Int = 0xFF1A1A1A.toInt(),
    val seed: Int = 7,
    val builtIn: Boolean = false,
    /** Own picture printed on the record (file in the app), on the whole record or only the label. */
    val image: String? = null,
    val imageOnLabel: Boolean = false,
    val imageAlpha: Float = 1f,
    /** Own drawing on top (transparent PNG in the app). */
    val drawing: String? = null,
    /** 0..1: glitter specks / rainbow holo shimmer - both sparkle as the record turns. */
    val glitter: Float = 0f,
    val holo: Float = 0f,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("style", style.name)
        .put("base", baseColor).put("a1", accent1).put("a2", accent2)
        .put("opacity", opacity.toDouble()).put("label", labelMode.name)
        .put("labelColor", labelColor).put("labelText", labelTextColor).put("seed", seed)
        .put("image", image ?: "").put("imageOnLabel", imageOnLabel).put("imageAlpha", imageAlpha.toDouble())
        .put("drawing", drawing ?: "").put("glitter", glitter.toDouble()).put("holo", holo.toDouble())

    companion object {
        fun fromJson(o: JSONObject) = VinylDesign(
            id = o.getString("id"),
            name = o.optString("name", "Vinyl"),
            style = runCatching { VinylStyle.valueOf(o.getString("style")) }.getOrDefault(VinylStyle.CLASSIC),
            baseColor = o.optInt("base"),
            accent1 = o.optInt("a1"),
            accent2 = o.optInt("a2"),
            opacity = o.optDouble("opacity", 0.9).toFloat(),
            labelMode = runCatching { LabelMode.valueOf(o.getString("label")) }.getOrDefault(LabelMode.COVER),
            labelColor = o.optInt("labelColor"),
            labelTextColor = o.optInt("labelText"),
            seed = o.optInt("seed", 7),
            image = o.optString("image", "").ifBlank { null },
            imageOnLabel = o.optBoolean("imageOnLabel", false),
            imageAlpha = o.optDouble("imageAlpha", 1.0).toFloat(),
            drawing = o.optString("drawing", "").ifBlank { null },
            glitter = o.optDouble("glitter", 0.0).toFloat(),
            holo = o.optDouble("holo", 0.0).toFloat(),
        )
    }
}

object Presets {
    const val CLASSIC_ID = "preset_classic"
    const val AUTO_ID = "preset_auto"

    /** The prettiest designs first in the quick picker. */
    val featured = listOf(
        "preset_auto_floral", "preset_auto_lily", "preset_floral", "preset_lily", "preset_floral_cream", "preset_lily_night",
        "preset_clear_glass", "preset_gold_metal", "preset_cd", "preset_frosted",
        "preset_auto_smoke", "preset_auto", "preset_rose", "preset_espresso", "preset_auto_galaxy", "preset_auto_splatter",
        "preset_ocean", "preset_neon", "preset_sunset",
    )

    /** The "Auto" design that matches a design's look - used by "Farben zurücksetzen". */
    fun autoFor(d: VinylDesign): String = when (d.style) {
        VinylStyle.FLORAL, VinylStyle.AUTO_FLORAL -> if (d.seed % 2 == 1) "preset_auto_lily" else "preset_auto_floral"
        VinylStyle.SMOKE, VinylStyle.AUTO_SMOKE -> "preset_auto_smoke"
        VinylStyle.SPLATTER, VinylStyle.AUTO_SPLATTER -> "preset_auto_splatter"
        VinylStyle.SPLIT, VinylStyle.AUTO_SPLIT -> "preset_auto_split"
        VinylStyle.GALAXY, VinylStyle.AUTO_GALAXY -> "preset_auto_galaxy"
        VinylStyle.COLOR, VinylStyle.CLASSIC, VinylStyle.AUTO_SOLID -> "preset_auto_solid"
        else -> AUTO_ID
    }

    /** Picker order: featured, then your own designs, then the rest (auto first). */
    fun sorted(list: List<VinylDesign>): List<VinylDesign> = list.sortedWith(
        compareBy<VinylDesign> { d -> featured.indexOf(d.id).let { if (it >= 0) it else if (!d.builtIn) 100 else if (d.style.auto) 200 else 300 } },
    )
    val all = listOf(
        VinylDesign(AUTO_ID, "Auto Marmor", VinylStyle.AUTO, labelMode = LabelMode.TEXT, seed = 5, builtIn = true),
        VinylDesign("preset_auto_splatter", "Auto Splatter", VinylStyle.AUTO_SPLATTER, labelMode = LabelMode.TEXT, seed = 9, builtIn = true),
        VinylDesign("preset_auto_solid", "Auto Uni", VinylStyle.AUTO_SOLID, labelMode = LabelMode.TEXT, builtIn = true),
        VinylDesign("preset_auto_split", "Auto Zweifarbig", VinylStyle.AUTO_SPLIT, labelMode = LabelMode.TEXT, builtIn = true),
        VinylDesign("preset_auto_galaxy", "Auto Galaxie", VinylStyle.AUTO_GALAXY, labelMode = LabelMode.TEXT, seed = 21, builtIn = true),
        VinylDesign("preset_auto_floral", "Auto Blumen", VinylStyle.AUTO_FLORAL, labelMode = LabelMode.TEXT, seed = 8, builtIn = true),
        VinylDesign("preset_auto_lily", "Auto Lilien", VinylStyle.AUTO_FLORAL, labelMode = LabelMode.TEXT, seed = 7, builtIn = true),
        VinylDesign("preset_auto_smoke", "Auto Rauchglas", VinylStyle.AUTO_SMOKE, labelMode = LabelMode.BIG_COVER, builtIn = true),
        VinylDesign("preset_clear", "Klar mit Splatter", VinylStyle.SPLATTER, baseColor = 0xFFE6E6E6.toInt(),
            accent1 = 0xFF111111.toInt(), accent2 = 0xFFFFFFFF.toInt(), opacity = 0.5f, labelMode = LabelMode.TEXT,
            labelColor = 0xFF161616.toInt(), labelTextColor = 0xFFF2F2F2.toInt(), seed = 3, builtIn = true),
        VinylDesign(CLASSIC_ID, "Klassisch Schwarz", VinylStyle.CLASSIC, builtIn = true),
        VinylDesign("preset_cherry", "Kirschrot", VinylStyle.COLOR, baseColor = 0xFFC8102E.toInt(), opacity = 0.82f, builtIn = true),
        VinylDesign("preset_neon", "Neon Splatter", VinylStyle.SPLATTER, baseColor = 0xFF111111.toInt(),
            accent1 = 0xFFFF3D9A.toInt(), accent2 = 0xFF2CE6FF.toInt(), opacity = 1f, seed = 11, builtIn = true),
        VinylDesign("preset_ocean", "Ozean Marmor", VinylStyle.MARBLE, baseColor = 0xFF0B3D63.toInt(),
            accent1 = 0xFF5FD3E8.toInt(), accent2 = 0xFFF2F2F2.toInt(), opacity = 0.95f, seed = 4, builtIn = true),
        VinylDesign("preset_sunset", "Sonnenuntergang", VinylStyle.SPLIT, baseColor = 0xFFFF7A2F.toInt(),
            accent1 = 0xFF7B2CBF.toInt(), accent2 = 0xFFFFD166.toInt(), opacity = 0.9f, builtIn = true),
        VinylDesign("preset_galaxy", "Galaxie", VinylStyle.GALAXY, baseColor = 0xFF090A1F.toInt(),
            accent1 = 0xFF8E5CFF.toInt(), accent2 = 0xFF29B6F6.toInt(), seed = 21, builtIn = true),
        VinylDesign("preset_picture", "Bild-Vinyl", VinylStyle.PICTURE, labelMode = LabelMode.COLOR,
            labelColor = 0xFF111111.toInt(), labelTextColor = 0xFFFFFFFF.toInt(), builtIn = true),
        VinylDesign("preset_espresso", "Espresso", VinylStyle.COLOR, baseColor = 0xFF5A3216.toInt(), opacity = 0.88f,
            labelMode = LabelMode.TEXT, labelColor = 0xFFF1E6D3.toInt(), labelTextColor = 0xFF3B2414.toInt(), builtIn = true),
        VinylDesign("preset_rose", "Rosé", VinylStyle.COLOR, baseColor = 0xFFC2566F.toInt(), opacity = 0.8f,
            labelMode = LabelMode.TEXT, labelColor = 0xFFF4EDE4.toInt(), labelTextColor = 0xFF6B2236.toInt(), builtIn = true),
        VinylDesign("preset_floral", "Blumen Vintage", VinylStyle.FLORAL, baseColor = 0xFF121110.toInt(),
            accent1 = 0xFFF2E1BE.toInt(), accent2 = 0xFF8E1F33.toInt(), labelMode = LabelMode.TEXT,
            labelColor = 0xFFF1E3C8.toInt(), labelTextColor = 0xFF3A2A1E.toInt(), seed = 8, builtIn = true),
        VinylDesign("preset_lily", "Lilien", VinylStyle.FLORAL, baseColor = 0xFF0E0E0F.toInt(),
            accent1 = 0xFFE0577F.toInt(), accent2 = 0xFFE7A08C.toInt(), labelMode = LabelMode.TEXT,
            labelColor = 0xFFE7AFC0.toInt(), labelTextColor = 0xFF3A1A24.toInt(), seed = 7, builtIn = true),
        VinylDesign("preset_floral_cream", "Blumen Creme", VinylStyle.FLORAL, baseColor = 0xFFE9E1D3.toInt(),
            accent1 = 0xFFE58FAB.toInt(), accent2 = 0xFFB8445F.toInt(), labelMode = LabelMode.TEXT,
            labelColor = 0xFF3B2A2E.toInt(), labelTextColor = 0xFFF4E9E2.toInt(), seed = 10, builtIn = true),
        VinylDesign("preset_lily_night", "Lilien Nachtblau", VinylStyle.FLORAL, baseColor = 0xFF0D1B2E.toInt(),
            accent1 = 0xFF9CCBFF.toInt(), accent2 = 0xFFF4EFE6.toInt(), labelMode = LabelMode.TEXT,
            labelColor = 0xFFDCE9F7.toInt(), labelTextColor = 0xFF14263D.toInt(), seed = 9, builtIn = true),
        VinylDesign("preset_gold", "Goldene Schallplatte", VinylStyle.COLOR, baseColor = 0xFFD4A537.toInt(),
            opacity = 1f, labelMode = LabelMode.COLOR, labelColor = 0xFF7A0019.toInt(),
            labelTextColor = 0xFFF5D67B.toInt(), builtIn = true),
        // new materials: see-through glass, frosted glass, real metal, a shiny old CD
        VinylDesign("preset_clear_glass", "Klarglas", VinylStyle.CLEAR, baseColor = 0xFFBFDCEB.toInt(), opacity = 0.28f,
            labelMode = LabelMode.TEXT, labelColor = 0xFFF4F7FA.toInt(), labelTextColor = 0xFF22303A.toInt(), builtIn = true),
        VinylDesign("preset_frosted", "Milchglas", VinylStyle.FROSTED, baseColor = 0xFFF1F3F6.toInt(), opacity = 0.62f,
            labelMode = LabelMode.COVER, seed = 12, builtIn = true),
        VinylDesign("preset_gold_metal", "Echtes Gold", VinylStyle.METAL, baseColor = 0xFFD4A537.toInt(),
            labelMode = LabelMode.COLOR, labelColor = 0xFF161412.toInt(), labelTextColor = 0xFFF0CF78.toInt(), builtIn = true),
        VinylDesign("preset_silver", "Silber", VinylStyle.METAL, baseColor = 0xFFC9CED6.toInt(),
            labelMode = LabelMode.TEXT, labelColor = 0xFF1B1D21.toInt(), labelTextColor = 0xFFE6E9EE.toInt(), builtIn = true),
        VinylDesign("preset_cd", "Retro-CD", VinylStyle.CD, baseColor = 0xFFD9DDE3.toInt(),
            labelMode = LabelMode.COVER, builtIn = true),
    )
}

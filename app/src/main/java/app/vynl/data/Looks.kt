package app.vynl.data

import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/** One saved look: the whole style of the showcase (record, colours, lyrics, clock, light, layout) under a name. */
data class Look(val id: String, val name: String, val at: Long, val settings: JSONObject, val design: JSONObject?) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("name", name).put("at", at).put("settings", settings)
        .apply { if (design != null) put("design", design) }

    /** Short description for the list, e.g. "Karaoke · Uhr · Glitzer". */
    fun summary(): String = buildList {
        settings.optJSONObject("lyMode")?.optString("v")?.let { m -> runCatching { LyricsMode.valueOf(m).label }.getOrNull()?.let { add(it) } }
        if (settings.optJSONObject("clock")?.optBoolean("v") == true) add("Uhr")
        settings.optJSONObject("viz")?.optString("v")?.takeIf { it != "OFF" && it != "NONE" }?.let { add("Effekte") }
        if (design != null) add("eigene Platte")
    }.joinToString(" · ").ifEmpty { "Stil" }

    fun designOrNull(): VinylDesign? = design?.let { runCatching { VinylDesign.fromJson(it) }.getOrNull() }

    companion object {
        fun fromJson(o: JSONObject) = Look(
            o.optString("id", UUID.randomUUID().toString()), o.optString("name", "Look"), o.optLong("at"),
            o.optJSONObject("settings") ?: JSONObject(), o.optJSONObject("design"),
        )
    }
}

/**
 * Own looks: save the current style under a name, put it back with one tap, and pass it on to friends -
 * as a short code to paste, or as a .vinyla file that also carries the own pictures and drawings on the record.
 * The list lives in the settings ("looks"), so Google sync takes it to every device by itself.
 */
object Looks {
    private const val KEY = "looks"
    const val PREFIX = "VINYLA1:"
    private const val PHOTO = "_photo"

    /** Things that belong to this device and not to a look. */
    private val deviceKeys = setOf("orient", "npNotif", "lyWidgetBg", "showcaseStart", "animWidgets", "hidden", KEY, "surpriseBg")
    private fun isDeviceKey(k: String) = k in deviceKeys || k.startsWith("slot")

    private val _looks = MutableStateFlow<List<Look>>(emptyList())
    val looks: StateFlow<List<Look>> = _looks.asStateFlow()

    private fun prefs(context: Context) = context.getSharedPreferences("vynl_settings", Context.MODE_PRIVATE)

    fun reload(context: Context) {
        val arr = runCatching { JSONArray(prefs(context).getString(KEY, "[]")) }.getOrDefault(JSONArray())
        _looks.value = (0 until arr.length()).mapNotNull { runCatching { Look.fromJson(arr.getJSONObject(it)) }.getOrNull() }
    }

    private fun persist(context: Context, list: List<Look>) {
        _looks.value = list
        prefs(context).edit().putString(KEY, JSONArray().apply { list.forEach { put(it.toJson()) } }.toString()).apply()
    }

    /** The current style as a look (not stored yet). */
    fun snapshot(context: Context, name: String, freezeLive: Boolean = true): Look {
        val s = JSONObject()
        prefs(context).all.toSortedMap().forEach { (k, v) ->
            if (isDeviceKey(k)) return@forEach
            val e = when (v) {
                is Boolean -> JSONObject().put("t", "b").put("v", v)
                is Int -> JSONObject().put("t", "i").put("v", v)
                is Long -> JSONObject().put("t", "l").put("v", v)
                is Float -> JSONObject().put("t", "f").put("v", v.toDouble())
                is String -> JSONObject().put("t", "s").put("v", v)
                is Set<*> -> JSONObject().put("t", "set").put("v", JSONArray(v.map { it.toString() }))
                else -> null
            }
            if (e != null) s.put(k, e)
        }
        val design = DesignStore.current().takeIf { !it.builtIn }?.let { d ->
            // the live sketch keeps changing - the look gets its own frozen copy
            if (freezeLive && d.id == DesignStore.LIVE_ID) d.copy(id = "look_" + UUID.randomUUID(), name = name) else d
        }
        design?.let { s.put("design", JSONObject().put("t", "s").put("v", it.id)) }
        // which of the own background photos is up (only means something on this device - left out when shared)
        if (PhotoBg.has()) s.put(PHOTO, JSONObject().put("t", "i").put("v", PhotoBg.current))
        return Look(UUID.randomUUID().toString(), name.trim().ifEmpty { "Mein Stil" }, System.currentTimeMillis(), s, design?.toJson())
    }

    fun save(context: Context, name: String): Look {
        val look = snapshot(context, name)
        look.designOrNull()?.let { DesignStore.save(it) }
        persist(context, listOf(look) + _looks.value)
        return look
    }

    /** Puts the current style into a saved look (same name, same place in the list). */
    fun update(context: Context, id: String): Look? {
        val old = _looks.value.firstOrNull { it.id == id } ?: return null
        val fresh = snapshot(context, old.name).copy(id = old.id)
        fresh.designOrNull()?.let { DesignStore.save(it) }
        persist(context, _looks.value.map { if (it.id == id) fresh else it })
        return fresh
    }

    fun delete(context: Context, id: String) = persist(context, _looks.value.filterNot { it.id == id })

    fun rename(context: Context, id: String, name: String) =
        persist(context, _looks.value.map { if (it.id == id) it.copy(name = name.trim().ifEmpty { it.name }) else it })

    /** Puts a look on: its settings are written over the current ones, device things stay as they are. */
    fun apply(context: Context, look: Look) {
        look.designOrNull()?.let { DesignStore.save(it) }
        val e = prefs(context).edit()
        look.settings.keys().forEach { k ->
            if (isDeviceKey(k) || k == PHOTO) return@forEach
            val o = look.settings.optJSONObject(k) ?: return@forEach
            when (o.optString("t")) {
                "b" -> e.putBoolean(k, o.optBoolean("v"))
                "i" -> e.putInt(k, o.optInt("v"))
                "l" -> e.putLong(k, o.optLong("v"))
                "f" -> e.putFloat(k, o.optDouble("v").toFloat())
                "s" -> e.putString(k, o.optString("v"))
                "set" -> o.optJSONArray("v")?.let { a -> e.putStringSet(k, (0 until a.length()).map { a.getString(it) }.toSet()) }
            }
        }
        e.commit()
        if (look.settings.has(PHOTO)) look.settings.optJSONObject(PHOTO)?.optInt("v")?.let { PhotoBg.select(it) }
        Prefs.init(context)
    }

    // ---- passing looks on ----

    /** The share code: the look plus its pictures (made small), zipped and written as text. */
    fun encode(look: Look, withPictures: Boolean = true): String {
        // the photo number points at a picture on this device only (copy, the saved look keeps it)
        val o = look.toJson().put("settings", JSONObject(look.settings.toString()).apply { remove(PHOTO) })
        if (withPictures) {
            val pics = JSONObject()
            look.designOrNull()?.let { d ->
                d.image?.let { n -> VinylAssets.load(n)?.let { pics.put("image", pic(it, png = false)) } }
                d.drawing?.let { n -> VinylAssets.load(n)?.let { pics.put("drawing", pic(it, png = true)) } }
            }
            if (pics.length() > 0) o.put("pics", pics)
        }
        val bytes = ByteArrayOutputStream().also { b -> GZIPOutputStream(b).use { it.write(o.toString().toByteArray()) } }.toByteArray()
        return PREFIX + Base64.encodeToString(bytes, Base64.NO_WRAP or Base64.URL_SAFE)
    }

    private fun pic(bmp: Bitmap, png: Boolean): String {
        val side = 720
        val f = side.toFloat() / maxOf(bmp.width, bmp.height)
        val small = if (f < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * f).toInt().coerceAtLeast(1), (bmp.height * f).toInt().coerceAtLeast(1), true) else bmp
        val out = ByteArrayOutputStream()
        // drawings need their see-through parts: WebP keeps them and is much smaller than PNG
        @Suppress("DEPRECATION")
        val fmt = if (png) (if (android.os.Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP) else Bitmap.CompressFormat.JPEG
        small.compress(fmt, 82, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    /** Finds a look code anywhere in a text (a chat message, a note...). Null if there is none or it is broken. */
    fun decode(text: String): Look? = runCatching {
        val m = Regex("""VINYLA1:([A-Za-z0-9_\-=]+)""").find(text) ?: return null
        val bytes = Base64.decode(m.groupValues[1], Base64.URL_SAFE)
        val json = GZIPInputStream(ByteArrayInputStream(bytes)).use { it.readBytes().toString(Charsets.UTF_8) }
        val o = JSONObject(json)
        // pictures come along: store them as own files and point the record at them
        o.optJSONObject("pics")?.let { pics ->
            val d = o.optJSONObject("design")
            if (d != null) {
                fun store(key: String, png: Boolean): String? = pics.optString(key).takeIf { it.isNotEmpty() }?.let { b ->
                    val raw = Base64.decode(b, Base64.NO_WRAP)
                    android.graphics.BitmapFactory.decodeByteArray(raw, 0, raw.size)?.let { VinylAssets.store(it, png) }
                }
                store("image", false)?.let { d.put("image", it) }
                store("drawing", true)?.let { d.put("drawing", it) }
            }
            o.remove("pics")
        }
        Look.fromJson(o).copy(id = UUID.randomUUID().toString(), at = System.currentTimeMillis())
    }.getOrNull()

    /** Keeps a look someone sent (put on top of the list). */
    fun addReceived(context: Context, look: Look) {
        look.designOrNull()?.let { DesignStore.save(it) }
        persist(context, listOf(look) + _looks.value.filterNot { it.id == look.id })
    }
}

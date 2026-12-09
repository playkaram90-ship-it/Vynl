package app.vynl.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.io.File

object DesignStore {
    private lateinit var file: File
    private val _designs = MutableStateFlow(Presets.all)
    val designs: StateFlow<List<VinylDesign>> = _designs.asStateFlow()

    fun init(context: Context) {
        file = File(context.filesDir, "designs.json")
        val custom = runCatching {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).map { VinylDesign.fromJson(arr.getJSONObject(it)) }
        }.getOrDefault(emptyList())
        _designs.value = Presets.all + custom
    }

    fun find(id: String): VinylDesign = _designs.value.firstOrNull { it.id == id } ?: Presets.all.first()

    fun current(): VinylDesign = find(Prefs.settings.value.selectedDesignId)

    fun save(design: VinylDesign) {
        val d = design.copy(builtIn = false)
        val list = _designs.value.toMutableList()
        val idx = list.indexOfFirst { it.id == d.id }
        if (idx >= 0) list[idx] = d else list.add(d)
        _designs.value = list
        persist()
    }

    fun delete(id: String) {
        _designs.value = _designs.value.filterNot { it.id == id && !it.builtIn }
        if (Prefs.settings.value.selectedDesignId == id) Prefs.update { it.copy(selectedDesignId = Presets.AUTO_ID) }
        persist()
    }

    const val LIVE_ID = "custom_live"
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)
    private var pendingPersist: kotlinx.coroutines.Job? = null

    /** Fast update while the user drags a colour slider: state now, file write a moment later. */
    fun saveLive(design: VinylDesign) {
        val d = design.copy(builtIn = false)
        val list = _designs.value.toMutableList()
        val idx = list.indexOfFirst { it.id == d.id }
        if (idx >= 0) list[idx] = d else list.add(Presets.all.size, d)
        _designs.value = list
        pendingPersist?.cancel()
        pendingPersist = scope.launch { kotlinx.coroutines.delay(600); persist() }
    }

    private fun persist() {
        val arr = JSONArray()
        _designs.value.filterNot { it.builtIn }.forEach { arr.put(it.toJson()) }
        runCatching { file.writeText(arr.toString()) }
    }
}

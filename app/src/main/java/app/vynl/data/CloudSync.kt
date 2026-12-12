package app.vynl.data

import android.app.Activity
import app.vynl.R
import app.vynl.widget.WidgetUpdater
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.UUID

/**
 * Keeps photos, designs, record pictures, settings and stats the same on every device you sign in on
 * with Google. Everything lives in your own corner of the database (users/<your id>/…), nobody else can read it.
 *
 * Files are stored in pieces of < 1 MB ("blobs", named after their content), so an unchanged photo is never
 * uploaded twice. A small main document lists which file belongs where; when another device changes it,
 * this device takes over the new state within seconds.
 */
object CloudSync {
    data class State(
        val available: Boolean = false,
        val email: String? = null,
        val busy: Boolean = false,
        val lastSync: Long = 0,
        val message: String? = null,
    ) { val signedIn get() = email != null }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private const val CHUNK = 700_000
    /** Settings that belong to one device (a phone and a tablet may want them differently). */
    private val localOnlyKeys = setOf("orient")

    private lateinit var app: Context
    private lateinit var sp: SharedPreferences
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()
    private var listener: ListenerRegistration? = null
    private var watchJob: Job? = null
    private val hashCache = HashMap<String, Triple<Long, Long, String>>()

    private val deviceId: String
        get() = sp.getString("device", null) ?: UUID.randomUUID().toString().also { sp.edit().putString("device", it).apply() }

    private fun auth() = FirebaseAuth.getInstance()
    private fun db() = FirebaseFirestore.getInstance()
    private fun root(uid: String) = db().collection("users").document(uid)
    private fun main(uid: String) = root(uid).collection("sync").document("main")
    private fun blob(uid: String, hash: String) = root(uid).collection("blobs").document(hash)

    fun init(context: Context) {
        if (Build.FINGERPRINT == "robolectric") return // no Google in tests
        app = context.applicationContext
        sp = app.getSharedPreferences("cloud", Context.MODE_PRIVATE)
        val ok = runCatching { FirebaseApp.getApps(app).isNotEmpty() || FirebaseApp.initializeApp(app) != null }.getOrDefault(false)
        if (!ok) return
        _state.value = State(available = true, lastSync = sp.getLong("lastSync", 0))
        auth().currentUser?.let { started(it.uid, it.email ?: "Google-Konto", firstTime = false) }
    }

    // ---------------------------------------------------------------- sign in / out

    /** Shows Google's account picker, signs in and brings both sides together. */
    suspend fun signIn(activity: Activity): Boolean {
        if (!_state.value.available) { msg("Sync ist auf diesem Gerät nicht verfügbar"); return false }
        return runCatching {
            val clientId = activity.getString(R.string.default_web_client_id)
            val req = GetCredentialRequest.Builder()
                .addCredentialOption(GetSignInWithGoogleOption.Builder(clientId).build())
                .build()
            val cred = CredentialManager.create(activity).getCredential(activity, req).credential
            require(cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) { "Unerwartete Anmeldung" }
            val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
            val user = auth().signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await().user!!
            started(user.uid, user.email ?: "Google-Konto", firstTime = true)
            true
        }.getOrElse { e ->
            val cancelled = e is androidx.credentials.exceptions.GetCredentialCancellationException
            msg(if (cancelled) null else "Anmeldung fehlgeschlagen: ${e.message ?: e.javaClass.simpleName}")
            false
        }
    }

    suspend fun signOut(context: Context) {
        listener?.remove(); listener = null
        watchJob?.cancel(); watchJob = null
        runCatching { auth().signOut() }
        runCatching { CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest()) }
        sp.edit().remove("lastApplied").remove("synced").apply()
        _state.value = State(available = true, message = "Abgemeldet. Deine Sachen bleiben auf diesem Gerät.")
    }

    /** "Jetzt synchronisieren": take in what's new from the cloud, then send this device's state. */
    fun syncNow() {
        val u = auth().currentUser ?: return
        scope.launch { pull(u.uid, merge = true, force = true); push(u.uid, force = true) }
    }

    private fun started(uid: String, email: String, firstTime: Boolean) {
        _state.value = _state.value.copy(email = email, message = null)
        scope.launch {
            if (firstTime) { pull(uid, merge = true, force = true); push(uid, force = true) }
            listen(uid)
            watch(uid)
        }
    }

    // ---------------------------------------------------------------- watching both sides

    private fun listen(uid: String) {
        listener?.remove()
        listener = main(uid).addSnapshotListener { snap, _ ->
            if (snap == null || !snap.exists() || snap.metadata.hasPendingWrites()) return@addSnapshotListener
            val at = snap.getLong("at") ?: 0
            if (snap.getString("device") == deviceId || at <= sp.getLong("lastApplied", 0)) return@addSnapshotListener
            scope.launch { pull(uid, merge = localDirty(), force = false) }
        }
    }

    @OptIn(FlowPreview::class)
    private fun watch(uid: String) {
        watchJob?.cancel()
        watchJob = scope.launch {
            launch {
                combine(Prefs.settings, DesignStore.designs, PhotoBg.version) { a, b, c -> Triple(a, b, c) }
                    .drop(1).debounce(5_000).collect { push(uid) }
            }
            // listening stats change all the time - send them now and then
            while (isActive) { delay(10 * 60_000L); StatsStore.persist(); push(uid) }
        }
    }

    // ---------------------------------------------------------------- what this device has

    private fun prefsJson(p: SharedPreferences?, skip: Set<String> = emptySet()): JSONObject {
        val o = JSONObject()
        p?.all?.toSortedMap()?.forEach { (k, v) ->
            if (k in skip) return@forEach
            val e = when (v) {
                is Boolean -> JSONObject().put("t", "b").put("v", v)
                is Int -> JSONObject().put("t", "i").put("v", v)
                is Long -> JSONObject().put("t", "l").put("v", v)
                is Float -> JSONObject().put("t", "f").put("v", v.toDouble())
                is String -> JSONObject().put("t", "s").put("v", v)
                is Set<*> -> JSONObject().put("t", "set").put("v", JSONArray(v.map { it.toString() }.sorted()))
                else -> null
            }
            if (e != null) o.put(k, e)
        }
        return o
    }

    private fun writePrefs(p: SharedPreferences?, o: JSONObject, keep: Set<String> = emptySet()) {
        p ?: return
        val e = p.edit()
        p.all.keys.filter { it !in keep }.forEach { e.remove(it) }
        o.keys().forEach { k ->
            if (k in keep) return@forEach
            val x = o.getJSONObject(k)
            when (x.getString("t")) {
                "b" -> e.putBoolean(k, x.getBoolean("v"))
                "i" -> e.putInt(k, x.getInt("v"))
                "l" -> e.putLong(k, x.getLong("v"))
                "f" -> e.putFloat(k, x.getDouble("v").toFloat())
                "s" -> e.putString(k, x.getString("v"))
                "set" -> { val a = x.getJSONArray("v"); e.putStringSet(k, (0 until a.length()).map { a.getString(it) }.toSet()) }
            }
        }
        e.commit()
    }

    private fun settingsPrefs() = app.getSharedPreferences("vynl_settings", Context.MODE_PRIVATE)

    /** Every file that travels, by its place in the cloud ("photo/3", "vinyl/<name>", "data/designs.json"). */
    private fun localFiles(): Map<String, File> {
        val m = linkedMapOf<String, File>()
        PhotoBg.files().forEach { (i, f) -> m["photo/$i"] = f }
        VinylAssets.dir()?.listFiles()?.filter { it.isFile && !it.name.endsWith(".tmp") }?.forEach { m["vinyl/${it.name}"] = it }
        File(app.filesDir, "designs.json").takeIf { it.exists() }?.let { m["data/designs.json"] = it }
        StatsStore.dataFile()?.takeIf { it.exists() }?.let { m["data/stats.json"] = it }
        return m
    }

    private fun hashOf(f: File): String {
        val c = hashCache[f.path]
        if (c != null && c.first == f.length() && c.second == f.lastModified()) return c.third
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { s -> val b = ByteArray(64 * 1024); while (true) { val n = s.read(b); if (n < 0) break; md.update(b, 0, n) } }
        val h = md.digest().joinToString("") { "%02x".format(it) }.take(40)
        hashCache[f.path] = Triple(f.length(), f.lastModified(), h)
        return h
    }

    private fun fingerprint(files: Map<String, String>, settings: String, photo: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(settings.toByteArray()); md.update(photo.toByteArray())
        files.toSortedMap().forEach { (k, v) -> md.update("$k=$v;".toByteArray()) }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun localSnapshot(): Triple<Map<String, String>, String, String> {
        val files = localFiles().mapValues { hashOf(it.value) }
        return Triple(files, prefsJson(settingsPrefs(), localOnlyKeys).toString(), prefsJson(PhotoBg.prefs()).toString())
    }

    /** True when this device changed something that isn't in the cloud yet. */
    private fun localDirty(): Boolean {
        val (f, s, p) = localSnapshot()
        return fingerprint(f, s, p) != sp.getString("synced", null)
    }

    // ---------------------------------------------------------------- sending

    private suspend fun push(uid: String, force: Boolean = false) = lock.withLock {
        runCatching {
            withContext(Dispatchers.Main) { StatsStore.persist() }
            val (hashes, settings, photo) = localSnapshot()
            val fp = fingerprint(hashes, settings, photo)
            if (!force && fp == sp.getString("synced", null)) return@runCatching
            busy(true)
            val files = localFiles()
            val remote = main(uid).get(Source.SERVER).await()
            @Suppress("UNCHECKED_CAST")
            val known = ((remote.get("files") as? Map<String, String>)?.values ?: emptyList()).toSet()
            for ((path, h) in hashes) {
                if (h in known) continue
                if (blob(uid, h).get(Source.SERVER).await().exists()) continue
                upload(uid, h, files.getValue(path))
            }
            val at = System.currentTimeMillis()
            main(uid).set(mapOf(
                "v" to 1, "at" to at, "device" to deviceId, "model" to Build.MODEL,
                "files" to hashes, "settings" to settings, "photo" to photo,
            )).await()
            sp.edit().putString("synced", fp).putLong("lastApplied", at).putLong("lastSync", at).apply()
            cleanUp(uid, hashes.values.toSet())
            _state.value = _state.value.copy(lastSync = at, message = null)
        }.onFailure { msg("Hochladen klappt gerade nicht – ich versuche es später nochmal") }
        busy(false)
    }

    private suspend fun upload(uid: String, hash: String, f: File) {
        val bytes = f.readBytes()
        val n = (bytes.size + CHUNK - 1) / CHUNK
        for (i in 0 until maxOf(n, 1)) {
            val part = bytes.copyOfRange(i * CHUNK, minOf(bytes.size, (i + 1) * CHUNK))
            blob(uid, hash).collection("c").document(String.format(java.util.Locale.ROOT, "%04d", i)).set(mapOf("d" to Blob.fromBytes(part))).await()
        }
        // written last: a blob counts as there only when all its pieces are
        blob(uid, hash).set(mapOf("n" to maxOf(n, 1), "size" to bytes.size)).await()
    }

    /** Removes files from the cloud that nothing points to any more (deleted photos, old stats). */
    private suspend fun cleanUp(uid: String, used: Set<String>) {
        val all = root(uid).collection("blobs").get(Source.SERVER).await()
        for (d in all.documents) {
            if (d.id in used) continue
            d.reference.collection("c").get(Source.SERVER).await().documents.forEach { it.reference.delete().await() }
            d.reference.delete().await()
        }
    }

    // ---------------------------------------------------------------- receiving

    private suspend fun download(uid: String, hash: String, to: File): Boolean {
        val ref: DocumentReference = blob(uid, hash)
        val head = ref.get(Source.SERVER).await()
        if (!head.exists()) return false
        val parts = ref.collection("c").get(Source.SERVER).await().documents.sortedBy { it.id }
        if (parts.size != (head.getLong("n") ?: 0L).toInt()) return false
        val tmp = File(to.parentFile, to.name + ".dl")
        tmp.outputStream().use { out -> parts.forEach { p -> out.write(p.getBlob("d")!!.toBytes()) } }
        to.delete()
        return tmp.renameTo(to)
    }

    /**
     * Takes over the cloud state. With [merge] (first sign-in, or this device changed things while away),
     * nothing of this device is lost: its photos and designs are added to the ones from the cloud.
     */
    private suspend fun pull(uid: String, merge: Boolean, force: Boolean) = lock.withLock {
        runCatching {
            val snap: DocumentSnapshot = main(uid).get(Source.SERVER).await()
            if (!snap.exists()) return@runCatching
            val at = snap.getLong("at") ?: 0
            if (!force && at <= sp.getLong("lastApplied", 0)) return@runCatching
            busy(true)
            @Suppress("UNCHECKED_CAST")
            val remote = (snap.get("files") as? Map<String, String>) ?: emptyMap()
            val local = localFiles()
            val localHash = local.mapValues { hashOf(it.value) }

            // photos this device has but the cloud doesn't: keep them aside when merging
            val keep = mutableListOf<File>()
            if (merge) {
                val remoteHashes = remote.filterKeys { it.startsWith("photo/") }.values.toSet()
                local.filterKeys { it.startsWith("photo/") }.forEach { (p, f) ->
                    if (localHash[p] !in remoteHashes) {
                        val t = File(app.cacheDir, "keep_${System.nanoTime()}.jpg"); f.copyTo(t, overwrite = true); keep += t
                    }
                }
            }
            val localDesigns = File(app.filesDir, "designs.json").takeIf { it.exists() }?.readText()
            val settingsBefore = prefsJson(settingsPrefs(), localOnlyKeys).toString()
            val photoBefore = prefsJson(PhotoBg.prefs()).toString()
            val photosBefore = localHash.filterKeys { it.startsWith("photo/") }
            val localStats = StatsStore.dataFile()?.takeIf { it.exists() }?.readText()

            // photos and record pictures
            for ((path, h) in remote) {
                val target = when {
                    path.startsWith("photo/") -> PhotoBg.fileFor(path.removePrefix("photo/").toIntOrNull() ?: continue)
                    path.startsWith("vinyl/") -> File(VinylAssets.dir() ?: continue, path.removePrefix("vinyl/"))
                    path == "data/designs.json" -> File(app.filesDir, "designs.json")
                    path == "data/stats.json" -> File(app.cacheDir, "cloud_stats.json")
                    else -> continue
                }
                if (path != "data/stats.json" && localHash[path] == h) continue
                download(uid, h, target)
            }
            // photos removed elsewhere
            local.keys.filter { it.startsWith("photo/") && it !in remote }.forEach { local.getValue(it).delete() }
            for (t in keep) {
                val free = (0 until PhotoBg.MAX).firstOrNull { !PhotoBg.fileFor(it).exists() } ?: break
                t.copyTo(PhotoBg.fileFor(free), overwrite = true)
            }
            keep.forEach { it.delete() }

            // designs: in merge mode, own designs the cloud doesn't know stay
            if (merge && localDesigns != null) {
                val f = File(app.filesDir, "designs.json")
                val cloud = runCatching { JSONArray(f.readText()) }.getOrDefault(JSONArray())
                val ids = (0 until cloud.length()).map { cloud.getJSONObject(it).optString("id") }.toSet()
                val mine = runCatching { JSONArray(localDesigns) }.getOrDefault(JSONArray())
                for (i in 0 until mine.length()) if (mine.getJSONObject(i).optString("id") !in ids) cloud.put(mine.getJSONObject(i))
                f.writeText(cloud.toString())
            }

            snap.getString("settings")?.let { s ->
                val keepKeys = localOnlyKeys + settingsPrefs().all.keys.filter { it in localOnlyKeys }
                writePrefs(settingsPrefs(), JSONObject(s), keepKeys)
            }
            snap.getString("photo")?.let { writePrefs(PhotoBg.prefs(), JSONObject(it)) }

            // reload only what really changed - a new photo set means decoding pictures again, that's not free
            val settingsChanged = prefsJson(settingsPrefs(), localOnlyKeys).toString() != settingsBefore
            val designsChanged = File(app.filesDir, "designs.json").takeIf { it.exists() }?.readText() != localDesigns
            val photosNow = PhotoBg.files().map { (i, f) -> "photo/$i" to hashOf(f) }.toMap()
            val photosChanged = photosNow != photosBefore || prefsJson(PhotoBg.prefs()).toString() != photoBefore
            withContext(Dispatchers.Main) {
                if (settingsChanged) { Prefs.init(app); Looks.reload(app) }
                if (designsChanged) DesignStore.init(app)
                if (localStats != null) StatsStore.dataFile()?.writeText(localStats)
                StatsStore.init(app)
                File(app.cacheDir, "cloud_stats.json").takeIf { it.exists() }?.let { StatsStore.mergeJson(it.readText()); it.delete() }
                if (photosChanged) PhotoBg.reloadFromDisk()
                if (settingsChanged || designsChanged || photosChanged) WidgetUpdater.requestUpdate(app)
            }
            val (f, s, p) = localSnapshot()
            val dirty = merge && (keep.isNotEmpty() || f.filterKeys { it != "data/stats.json" } != remote.filterKeys { it != "data/stats.json" })
            sp.edit().putLong("lastApplied", at).putLong("lastSync", System.currentTimeMillis())
                .putString("synced", if (dirty) "" else fingerprint(f, s, p)).apply()
            _state.value = _state.value.copy(lastSync = System.currentTimeMillis(), message = null)
        }.onFailure { msg("Abgleich klappt gerade nicht – prüf das Internet") }
        busy(false)
    }

    private fun busy(b: Boolean) { _state.value = _state.value.copy(busy = b) }
    private fun msg(m: String?) { _state.value = _state.value.copy(message = m) }
}

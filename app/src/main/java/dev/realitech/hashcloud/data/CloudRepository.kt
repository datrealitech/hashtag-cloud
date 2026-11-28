package dev.realitech.hashcloud.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * On-device store for the profile, hashtags and file blobs. Everything lives
 * under [root]; a cloud backend would replace this class behind the same API.
 */
class CloudRepository(
    private val root: File,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val stateFile = File(root, "state.json")
    private val blobs = File(root, "blobs")
    private val lock = Any()

    private val _state = MutableStateFlow(load())
    val state: StateFlow<AppState> = _state.asStateFlow()

    fun signIn(name: String, email: String?) = mutate { state ->
        val user = User(id = email ?: UUID.randomUUID().toString(), name = name.trim(), email = email)
        val hashtags = if (state.hashtag(Hashtag.PERSONAL_ID) != null) state.hashtags
        else state.hashtags + Hashtag(Hashtag.PERSONAL_ID, "personal", now())
        state.copy(user = user, hashtags = hashtags)
    }

    fun signOut() = mutate { it.copy(user = null) }

    fun deleteAccount() {
        synchronized(lock) {
            blobs.deleteRecursively()
            persist(AppState())
            _state.value = AppState()
        }
    }

    fun rename(name: String) = mutate { it.copy(user = it.user?.copy(name = name.trim())) }

    fun setPlus(plus: Boolean) = mutate { it.copy(user = it.user?.copy(plus = plus)) }

    fun createHashtag(rawName: String): CreateResult = synchronized(lock) {
        val name = normalizeName(rawName) ?: return CreateResult.Invalid
        if (_state.value.hashtags.any { it.name == name }) return CreateResult.Duplicate
        val hashtag = Hashtag(UUID.randomUUID().toString(), name, now())
        mutate { it.copy(hashtags = it.hashtags + hashtag) }
        CreateResult.Created(hashtag.id)
    }

    fun deleteHashtag(id: String) {
        if (id == Hashtag.PERSONAL_ID) return
        mutate { state -> state.copy(hashtags = state.hashtags.filterNot { it.id == id }) }
        File(blobs, id).deleteRecursively()
    }

    /** A null or empty [password] removes the lock. */
    fun setPassword(id: String, password: String?) {
        val salt = if (password.isNullOrEmpty()) null else ByteArray(16).also(SecureRandom()::nextBytes).toHex()
        val hash = salt?.let { hashPassword(password!!, it) }
        update(id) { it.copy(passwordSalt = salt, passwordHash = hash) }
    }

    fun checkPassword(id: String, password: String): Boolean {
        val hashtag = _state.value.hashtag(id) ?: return false
        val salt = hashtag.passwordSalt ?: return true
        return MessageDigest.isEqual(
            hashPassword(password, salt).toByteArray(),
            hashtag.passwordHash.orEmpty().toByteArray(),
        )
    }

    /** Copies each file in, skipping any that would push usage past the quota. Blocking. */
    fun addFiles(hashtagId: String, incoming: List<IncomingFile>): AddResult {
        var added = 0
        var overQuota = 0
        var failed = 0
        for (file in incoming) {
            val state = _state.value
            val uploader = state.user?.name ?: break
            if (state.hashtag(hashtagId) == null) break
            val id = UUID.randomUUID().toString()
            val name = file.name.replace(Regex("[/\\\\\\u0000]"), "_").ifBlank { "file" }
            val target = File(File(File(blobs, hashtagId), id), name)
            val size = try {
                target.parentFile!!.mkdirs()
                copyLimited(file, target, state.quotaBytes - state.usedBytes)
            } catch (e: Exception) {
                -2L
            }
            if (size < 0) {
                target.parentFile!!.deleteRecursively()
                if (size == -1L) overQuota++ else failed++
                continue
            }
            val cloudFile = CloudFile(id, name, file.mime, size, uploader, now())
            update(hashtagId) { it.copy(files = it.files + cloudFile) }
            added++
        }
        return AddResult(added, overQuota, failed)
    }

    fun deleteFile(hashtagId: String, fileId: String) {
        update(hashtagId) { h -> h.copy(files = h.files.filterNot { it.id == fileId }) }
        File(File(blobs, hashtagId), fileId).deleteRecursively()
    }

    fun blob(hashtagId: String, file: CloudFile): File =
        File(File(File(blobs, hashtagId), file.id), file.name)

    /** Returns bytes written, or -1 if the file is larger than [limit]. */
    private fun copyLimited(file: IncomingFile, target: File, limit: Long): Long {
        var total = 0L
        file.open().use { input ->
            target.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > limit) return -1
                    output.write(buffer, 0, read)
                }
            }
        }
        return total
    }

    private fun update(id: String, transform: (Hashtag) -> Hashtag) = mutate { state ->
        state.copy(hashtags = state.hashtags.map { if (it.id == id) transform(it) else it })
    }

    private fun mutate(transform: (AppState) -> AppState) = synchronized(lock) {
        val next = transform(_state.value)
        persist(next)
        _state.value = next
    }

    private fun persist(state: AppState) {
        root.mkdirs()
        val tmp = File(root, "state.json.tmp")
        tmp.writeText(state.toJson().toString())
        if (!tmp.renameTo(stateFile)) {
            stateFile.delete()
            tmp.renameTo(stateFile)
        }
    }

    private fun load(): AppState = try {
        if (stateFile.exists()) appStateFromJson(JSONObject(stateFile.readText())) else AppState()
    } catch (e: Exception) {
        AppState()
    }

    companion object {
        private val NAME = Regex("^[\\p{L}\\p{N}_]{2,30}$")

        fun normalizeName(raw: String): String? =
            raw.trim().removePrefix("#").lowercase().takeIf { NAME.matches(it) }

        private fun hashPassword(password: String, saltHex: String): String {
            val spec = PBEKeySpec(password.toCharArray(), saltHex.toByteArray(), 20_000, 256)
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded.toHex()
        }

        private fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }
    }
}

private fun AppState.toJson() = JSONObject().apply {
    user?.let {
        put("user", JSONObject().put("id", it.id).put("name", it.name).putOpt("email", it.email).put("plus", it.plus))
    }
    put("hashtags", JSONArray(hashtags.map { h ->
        JSONObject().put("id", h.id).put("name", h.name).put("createdAt", h.createdAt)
            .putOpt("salt", h.passwordSalt).putOpt("hash", h.passwordHash)
            .put("files", JSONArray(h.files.map { f ->
                JSONObject().put("id", f.id).put("name", f.name).put("mime", f.mime)
                    .put("size", f.size).put("uploader", f.uploader).put("addedAt", f.addedAt)
            }))
    }))
}

private fun appStateFromJson(json: JSONObject): AppState {
    val user = json.optJSONObject("user")?.let {
        User(it.getString("id"), it.getString("name"), it.optString("email").ifEmpty { null }, it.optBoolean("plus"))
    }
    val array = json.optJSONArray("hashtags") ?: JSONArray()
    val hashtags = (0 until array.length()).map { i ->
        val h = array.getJSONObject(i)
        val files = h.getJSONArray("files")
        Hashtag(
            id = h.getString("id"),
            name = h.getString("name"),
            createdAt = h.getLong("createdAt"),
            passwordSalt = h.optString("salt").ifEmpty { null },
            passwordHash = h.optString("hash").ifEmpty { null },
            files = (0 until files.length()).map { j ->
                val f = files.getJSONObject(j)
                CloudFile(
                    f.getString("id"), f.getString("name"), f.getString("mime"),
                    f.getLong("size"), f.getString("uploader"), f.getLong("addedAt"),
                )
            },
        )
    }
    return AppState(user, hashtags)
}

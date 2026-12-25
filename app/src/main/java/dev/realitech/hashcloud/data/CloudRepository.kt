package dev.realitech.hashcloud.data

import dev.realitech.hashcloud.data.CloudException.Reason
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.time.OffsetDateTime
import java.util.UUID

/**
 * The app's view of the Supabase backend. Every call blocks on the network and
 * throws [CloudException]; [state] is replaced after each successful change.
 */
class CloudRepository(private val api: SupabaseApi, private val cacheDir: File) {
    private val _state = MutableStateFlow(AppState())
    val state: StateFlow<AppState> = _state.asStateFlow()

    /** True when a saved session exists, even before [refresh] has loaded the profile. */
    val hasSession: Boolean get() = api.userId != null

    /** [nonce] is the raw value whose SHA-256 was sent to Google. */
    fun signInWithGoogle(idToken: String, nonce: String, name: String) = signIn(name) {
        api.signIn("id_token", JSONObject().put("provider", "google").put("id_token", idToken).put("nonce", nonce))
    }

    fun signInAsGuest(name: String) = signIn(name) { api.signInAnonymously() }

    fun signInWithPassword(email: String, password: String, name: String) = signIn(name) {
        api.signIn("password", JSONObject().put("email", email).put("password", password))
    }

    private fun signIn(name: String, authenticate: () -> Unit) = guarded {
        try {
            authenticate()
        } catch (e: ApiException) {
            throw CloudException(
                if (e.code == "anonymous_provider_disabled") Reason.GUEST_DISABLED else Reason.SIGN_IN_FAILED, e,
            )
        }
        api.rpc("ensure_profile", JSONObject().put("p_name", name))
        load()
    }

    fun refresh() = guarded { load() }

    fun signOut() {
        api.signOut()
        reset()
    }

    /** Removes this user's stored files, then the account and everything it owns. */
    fun deleteAccount() = guarded {
        eraseObjects(null)
        api.rpc("delete_account")
        api.clearSession()
        reset()
    }

    /**
     * Deletes the stored objects of one owned hashtag, or everything this user must erase when
     * [hashtagId] is null. The server lists them, since [state] leaves out blocked people's files
     * and hashtags the user has left. Throws when something can't be deleted, so that callers
     * don't drop the rows that point to it.
     */
    private fun eraseObjects(hashtagId: String?) {
        var previous = emptySet<String>()
        while (true) {
            // The server may cap one answer, so ask again until nothing is left.
            val rows = JSONArray(api.rpc("erasable_objects", JSONObject().put("p_hashtag", hashtagId ?: JSONObject.NULL)))
            val paths = (0 until rows.length()).mapTo(HashSet()) { rows.getString(it) }
            if (paths.isEmpty()) return
            if (paths == previous) throw CloudException(Reason.UNKNOWN)
            for (path in paths) {
                try {
                    api.deleteObject(BUCKET, path)
                } catch (e: ApiException) {
                    if (e.status == 401) throw e
                }
            }
            previous = paths
        }
    }

    fun rename(name: String) = guarded {
        api.rpc("set_profile_name", JSONObject().put("p_name", name))
        load()
    }

    /** Returns the new hashtag's id. */
    fun createHashtag(rawName: String): String = guarded {
        val name = normalizeName(rawName) ?: throw CloudException(Reason.INVALID_NAME)
        val rows = try {
            api.post("/rest/v1/hashtags", JSONObject().put("name", name), returnRows = true)
        } catch (e: ApiException) {
            throw when (e.code) {
                "23505" -> CloudException(Reason.DUPLICATE, e)
                "23514" -> CloudException(Reason.INVALID_NAME, e)
                else -> e
            }
        }
        load()
        JSONArray(rows).getJSONObject(0).getString("id")
    }

    /** Returns the joined hashtag's id. */
    fun joinHashtag(rawName: String, password: String?): String = guarded {
        val name = normalizeName(rawName) ?: throw CloudException(Reason.INVALID_NAME)
        val args = JSONObject().put("p_name", name).put("p_password", password.orEmpty())
        val result = JSONObject(api.rpc("try_join_hashtag", args))
        when (result.optString("error")) {
            "" -> {}
            "hashtag_not_found" -> throw CloudException(Reason.NOT_FOUND)
            "password_required" -> throw CloudException(Reason.PASSWORD_REQUIRED)
            "wrong_password" -> throw CloudException(Reason.WRONG_PASSWORD)
            "too_many_attempts" -> throw CloudException(Reason.TOO_MANY_ATTEMPTS)
            else -> throw CloudException(Reason.UNKNOWN)
        }
        load()
        result.getString("id")
    }

    /** Deletes the hashtag when the user owns it, otherwise leaves it. */
    fun removeHashtag(id: String) = guarded {
        val hashtag = _state.value.hashtag(id) ?: return@guarded
        if (hashtag.personal) return@guarded
        if (hashtag.ownerId == api.userId) {
            eraseObjects(id)
            api.delete("/rest/v1/hashtags?id=eq.$id")
        } else {
            api.delete("/rest/v1/hashtag_members?hashtag_id=eq.$id&user_id=eq.${api.userId}")
        }
        File(blobs, id).deleteRecursively()
        load()
    }

    /** A null or empty [password] lets anyone who knows the name join again. */
    fun setPassword(id: String, password: String?) = guarded {
        api.rpc("set_hashtag_password", JSONObject().put("p_hashtag", id).put("p_password", password.orEmpty()))
        load()
    }

    fun addFiles(hashtagId: String, incoming: List<IncomingFile>): AddResult = guarded {
        class Staged(val id: String, val name: String, val mime: String, val local: File)

        var added = 0
        var tooLarge = 0
        var failed = 0
        var room = _state.value.run { quotaBytes - usedBytes }
        // Copy everything before the first upload: the right to read files shared by another app
        // ends when the user goes back to it.
        val staged = ArrayList<Staged>()
        for (file in incoming) {
            val id = UUID.randomUUID().toString()
            val name = localFileName(file.name)
            val local = File(File(File(blobs, hashtagId), id), name)
            val fits = try {
                local.parentFile!!.mkdirs()
                copyLimited(file, local, minOf(room, MAX_FILE_BYTES))
            } catch (e: Exception) {
                null
            }
            if (fits == true) {
                room -= local.length()
                staged += Staged(id, name, file.mime, local)
            } else {
                if (fits == null) failed++ else tooLarge++
                local.parentFile!!.deleteRecursively()
            }
        }
        for (file in staged) {
            val key = "$hashtagId/${file.id}"
            try {
                api.upload(BUCKET, key, file.mime, file.local)
                try {
                    val row = JSONObject().put("id", file.id).put("hashtag_id", hashtagId).put("name", file.name).put("path", key)
                    api.post("/rest/v1/files", row)
                } catch (e: Exception) {
                    runCatching { api.deleteObject(BUCKET, key) }
                    throw e
                }
                // The local copy stays as the file's download cache.
                added++
            } catch (e: Exception) {
                failed++
                file.local.parentFile!!.deleteRecursively()
            }
        }
        load()
        AddResult(added, tooLarge, failed)
    }

    fun deleteFile(file: CloudFile) = guarded {
        runCatching { api.deleteObject(BUCKET, file.path) }
        api.delete("/rest/v1/files?id=eq.${file.id}")
        cacheFile(file).parentFile?.deleteRecursively()
        load()
    }

    fun reportFile(file: CloudFile, reason: ReportReason) = guarded {
        api.rpc("report_file", JSONObject().put("p_file", file.id).put("p_reason", reason.code))
        Unit
    }

    /** Hides every file [file]'s uploader has added, in all hashtags, for this user only. */
    fun blockUploader(file: CloudFile) = guarded {
        if (file.uploaderId == api.userId) return@guarded
        try {
            api.post("/rest/v1/user_blocks", JSONObject().put("blocked", file.uploaderId).put("blocked_name", file.uploader.take(40)))
        } catch (e: ApiException) {
            if (e.code != "23505") throw e // already blocked
        }
        load()
    }

    fun unblock(userId: String) = guarded {
        api.delete("/rest/v1/user_blocks?blocker=eq.${api.userId}&blocked=eq.$userId")
        load()
    }

    /** Owner first, then by join date. Empty when this user is not in the hashtag. */
    fun members(hashtagId: String): List<Member> = guarded {
        val rows = JSONArray(api.rpc("hashtag_member_list", JSONObject().put("p_hashtag", hashtagId)))
        (0 until rows.length()).map {
            val row = rows.getJSONObject(it)
            Member(
                id = row.getString("user_id"),
                name = row.getString("name"),
                joinedAt = OffsetDateTime.parse(row.getString("joined_at")).toInstant().toEpochMilli(),
                owner = row.getBoolean("is_owner"),
            )
        }
    }

    /** Owner only. The removed person's files stay in the hashtag. */
    fun removeMember(hashtagId: String, userId: String) = guarded {
        api.rpc("remove_hashtag_member", JSONObject().put("p_hashtag", hashtagId).put("p_user", userId))
        Unit
    }

    /** The file's bytes on disk, downloaded on first use. [onProgress] gets the bytes received so far. */
    fun blob(file: CloudFile, onProgress: (Long) -> Unit = {}): File = guarded {
        val local = cacheFile(file)
        // A thumbnail and "open" may ask for the same file at once; download it only once.
        synchronized(downloads.computeIfAbsent(file.path) { Any() }) {
            if (!local.exists() || local.length() != file.size) api.download(BUCKET, file.path, local, onProgress)
        }
        local
    }

    private val downloads = java.util.concurrent.ConcurrentHashMap<String, Any>()

    private val blobs get() = File(cacheDir, "blobs")

    private fun cacheFile(file: CloudFile) = File(File(blobs, file.path), localFileName(file.name))

    /** Copies into [target]; false when the source is larger than [limit]. */
    private fun copyLimited(file: IncomingFile, target: File, limit: Long): Boolean {
        var total = 0L
        file.open().use { input ->
            target.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > limit) return false
                    output.write(buffer, 0, read)
                }
            }
        }
        return true
    }

    private fun load() {
        val me = api.userId ?: throw CloudException(Reason.SESSION_EXPIRED)
        val profiles = JSONArray(api.get("/rest/v1/profiles?id=eq.$me&select=id,name,plus"))
        if (profiles.length() == 0) {
            // Signed in but never finished setup, or the account was deleted elsewhere.
            api.clearSession()
            reset()
            throw CloudException(Reason.SESSION_EXPIRED)
        }
        val profile = profiles.getJSONObject(0)
        val rows = JSONArray(
            api.get(
                "/rest/v1/hashtags?select=id,name,owner,personal,has_password," +
                    "files(id,name,mime,size,uploader,uploader_name,path,created_at)&order=created_at.desc",
            ),
        )
        val usage = JSONObject(api.rpc("storage_usage"))
        val blocks = JSONArray(api.get("/rest/v1/user_blocks?select=blocked,blocked_name&order=created_at"))
        val blocked = (0 until blocks.length()).map {
            val row = blocks.getJSONObject(it)
            BlockedUser(row.getString("blocked"), row.getString("blocked_name"))
        }
        val hidden = blocked.mapTo(HashSet()) { it.id }
        // Signed out during a background refresh: don't bring the old account back.
        if (api.userId != me) throw CloudException(Reason.SESSION_EXPIRED)
        _state.value = AppState(
            user = User(profile.getString("id"), profile.getString("name"), profile.getBoolean("plus")),
            hashtags = (0 until rows.length()).map { i ->
                hashtag(rows.getJSONObject(i)).let { h -> h.copy(files = h.files.filterNot { it.uploaderId in hidden }) }
            },
            usedBytes = usage.getLong("used"),
            quotaBytes = usage.getLong("quota"),
            blocked = blocked,
        )
    }

    private fun hashtag(json: JSONObject): Hashtag {
        val files = json.getJSONArray("files")
        return Hashtag(
            id = json.getString("id"),
            name = if (json.isNull("name")) "" else json.getString("name"),
            ownerId = json.getString("owner"),
            personal = json.getBoolean("personal"),
            hasPassword = json.getBoolean("has_password"),
            files = (0 until files.length()).map { i ->
                val f = files.getJSONObject(i)
                CloudFile(
                    id = f.getString("id"),
                    name = f.getString("name"),
                    mime = f.getString("mime"),
                    size = f.getLong("size"),
                    uploader = f.getString("uploader_name"),
                    uploaderId = f.getString("uploader"),
                    addedAt = OffsetDateTime.parse(f.getString("created_at")).toInstant().toEpochMilli(),
                    path = f.getString("path"),
                )
            },
        )
    }

    private fun reset() {
        _state.value = AppState()
        blobs.deleteRecursively()
    }

    /** Translates transport and server failures into [CloudException]. */
    private fun <T> guarded(block: () -> T): T = try {
        block()
    } catch (e: CloudException) {
        throw e
    } catch (e: ApiException) {
        if (e.status == 401) {
            reset()
            throw CloudException(Reason.SESSION_EXPIRED, e)
        }
        throw CloudException(Reason.UNKNOWN, e)
    } catch (e: IOException) {
        throw CloudException(Reason.NETWORK, e)
    }

    companion object {
        const val BUCKET = "files"
        /** Per-file ceiling of the storage bucket. */
        const val MAX_FILE_BYTES = 50L * 1024 * 1024
        private val NAME = Regex("^[\\p{L}\\p{N}_]{2,30}$")

        fun normalizeName(raw: String): String? =
            raw.trim().removePrefix("#").lowercase().takeIf { NAME.matches(it) }
    }
}

// Android file systems allow 255 bytes, and downloads add a suffix.
private const val MAX_NAME_BYTES = 200

/** [name] made safe to use on disk: no path parts, and short enough even in accented Vietnamese. */
fun localFileName(name: String): String {
    val clean = name.replace(Regex("[/\\\\\\p{Cntrl}]"), "_").ifBlank { "file" }
    if (clean == "." || clean == "..") return "file"
    if (clean.toByteArray().size <= MAX_NAME_BYTES) return clean
    val extension = clean.substringAfterLast('.', "").takeIf { it.length in 1..10 }?.let { ".$it" }.orEmpty()
    var base = clean.removeSuffix(extension)
    while ((base + extension).toByteArray().size > MAX_NAME_BYTES) {
        base = base.dropLast(if (base.last().isLowSurrogate()) 2 else 1)
    }
    return base + extension
}

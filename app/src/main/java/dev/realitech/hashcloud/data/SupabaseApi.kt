package dev.realitech.hashcloud.data

import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class ApiException(val status: Int, val code: String, message: String) : IOException("$status $code: $message")

interface SessionStore {
    fun load(): String?
    fun save(json: String?)
}

class FileSessionStore(private val file: File) : SessionStore {
    override fun load(): String? = runCatching { file.takeIf { it.exists() }?.readText() }.getOrNull()
    override fun save(json: String?) {
        if (json == null) file.delete() else file.writeText(json)
    }
}

/** Minimal blocking client for Supabase Auth, PostgREST and Storage. */
class SupabaseApi(
    baseUrl: String,
    private val apiKey: String,
    private val store: SessionStore,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val baseUrl = baseUrl.trimEnd('/')
    private val lock = Any()

    private class Session(val access: String, val refresh: String, val expiresAt: Long, val userId: String)

    @Volatile
    private var session: Session? = store.load()?.let { runCatching { parseSession(JSONObject(it)) }.getOrNull() }

    val userId: String? get() = session?.userId

    /** [grantType] is `id_token` (Google) or `password`. */
    fun signIn(grantType: String, body: JSONObject) =
        setSession(JSONObject(call("POST", "/auth/v1/token?grant_type=$grantType", body.toString(), auth = false)))

    fun signInAnonymously() = setSession(JSONObject(call("POST", "/auth/v1/signup", "{}", auth = false)))

    fun signOut() {
        runCatching { call("POST", "/auth/v1/logout?scope=local", null) }
        clearSession()
    }

    fun clearSession() = synchronized(lock) {
        session = null
        store.save(null)
    }

    fun get(path: String): String = call("GET", path, null)

    fun post(path: String, body: JSONObject, returnRows: Boolean = false): String =
        call("POST", path, body.toString(), prefer = if (returnRows) "return=representation" else null)

    fun delete(path: String): String = call("DELETE", path, null)

    fun rpc(name: String, args: JSONObject = JSONObject()): String = post("/rest/v1/rpc/$name", args)

    fun upload(bucket: String, key: String, mime: String, file: File) {
        val connection = open("POST", "/storage/v1/object/$bucket/$key", auth = true)
        connection.setRequestProperty("Content-Type", mime)
        connection.doOutput = true
        connection.setFixedLengthStreamingMode(file.length())
        try {
            file.inputStream().use { input -> connection.outputStream.use { input.copyTo(it, 64 * 1024) } }
            finish(connection)
        } finally {
            connection.disconnect()
        }
    }

    fun download(bucket: String, key: String, target: File, onProgress: (Long) -> Unit = {}) {
        val connection = open("GET", "/storage/v1/object/authenticated/$bucket/$key", auth = true)
        try {
            if (connection.responseCode !in 200..299) finish(connection)
            target.parentFile?.mkdirs()
            val partial = File(target.path + ".part")
            connection.inputStream.use { input ->
                partial.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        total += read
                        onProgress(total)
                    }
                }
            }
            if (!partial.renameTo(target)) throw IOException("Could not store ${target.name}")
        } finally {
            connection.disconnect()
        }
    }

    fun deleteObject(bucket: String, key: String) {
        call("DELETE", "/storage/v1/object/$bucket/$key", null)
    }

    private fun call(method: String, path: String, body: String?, auth: Boolean = true, prefer: String? = null): String {
        val connection = open(method, path, auth)
        try {
            prefer?.let { connection.setRequestProperty("Prefer", it) }
            if (body != null) {
                connection.setRequestProperty("Content-Type", "application/json")
                connection.doOutput = true
                connection.outputStream.use { it.write(body.toByteArray()) }
            }
            return finish(connection)
        } finally {
            connection.disconnect()
        }
    }

    private fun open(method: String, path: String, auth: Boolean): HttpURLConnection {
        val connection = URL(baseUrl + path).openConnection() as HttpURLConnection
        connection.requestMethod = method
        connection.connectTimeout = 15_000
        connection.readTimeout = 60_000
        connection.setRequestProperty("apikey", apiKey)
        if (auth) connection.setRequestProperty("Authorization", "Bearer ${accessToken()}")
        return connection
    }

    /** Returns the response body, or throws [ApiException] carrying the server's error code. */
    private fun finish(connection: HttpURLConnection): String {
        val status = connection.responseCode
        val text = (if (status in 200..299) connection.inputStream else connection.errorStream)
            ?.use { it.readBytes().decodeToString() }.orEmpty()
        if (status in 200..299) return text
        val json = runCatching { JSONObject(text) }.getOrNull()
        fun field(vararg names: String) = names.firstNotNullOfOrNull { n -> json?.optString(n)?.takeIf { it.isNotEmpty() } }
        throw ApiException(
            status,
            field("error_code", "code", "error").orEmpty(),
            field("message", "msg", "error_description") ?: text.take(200),
        )
    }

    private fun accessToken(): String = synchronized(lock) {
        val current = session ?: throw ApiException(401, "no_session", "Not signed in")
        if (current.expiresAt - now() > 60_000) return current.access
        try {
            val body = JSONObject().put("refresh_token", current.refresh).toString()
            setSession(JSONObject(call("POST", "/auth/v1/token?grant_type=refresh_token", body, auth = false)))
        } catch (e: ApiException) {
            // A busy or failing server (429, 5xx) says nothing about the session; keep it.
            if (e.status !in setOf(400, 401, 403)) throw e
            // The refresh token was revoked or already used; only a new sign-in helps.
            clearSession()
            throw ApiException(401, "session_expired", e.message.orEmpty())
        }
        session!!.access
    }

    private fun setSession(json: JSONObject) = synchronized(lock) {
        val stored = JSONObject()
            .put("access_token", json.getString("access_token"))
            .put("refresh_token", json.getString("refresh_token"))
            .put("expires_at", now() / 1000 + json.optLong("expires_in", 3600))
            .put("user_id", json.getJSONObject("user").getString("id"))
        session = parseSession(stored)
        store.save(stored.toString())
    }

    private fun parseSession(json: JSONObject) = Session(
        json.getString("access_token"),
        json.getString("refresh_token"),
        json.getLong("expires_at") * 1000,
        json.getString("user_id"),
    )
}

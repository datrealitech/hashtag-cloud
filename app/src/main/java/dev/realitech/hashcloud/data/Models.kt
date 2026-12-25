package dev.realitech.hashcloud.data

data class User(val id: String, val name: String, val plus: Boolean = false)

data class CloudFile(
    val id: String,
    val name: String,
    val mime: String,
    val size: Long,
    val uploader: String,
    val uploaderId: String,
    val addedAt: Long,
    /** Object key in the storage bucket: "<hashtag id>/<file id>". */
    val path: String,
) {
    val extension: String get() = name.substringAfterLast('.', "").lowercase().take(5)
    val baseName: String get() = if (extension.isEmpty()) name else name.substringBeforeLast('.')
    val isImage: Boolean get() = mime.startsWith("image/")
}

data class Hashtag(
    val id: String,
    /** Empty for personal storage. */
    val name: String,
    val ownerId: String,
    val personal: Boolean = false,
    val hasPassword: Boolean = false,
    val files: List<CloudFile> = emptyList(),
) {
    val size: Long get() = files.sumOf { it.size }
}

data class AppState(
    val user: User? = null,
    val hashtags: List<Hashtag> = emptyList(),
    /** Bytes this user has uploaded, across every hashtag. */
    val usedBytes: Long = 0,
    val quotaBytes: Long = FREE_QUOTA,
    /** People whose files this user chose to hide. */
    val blocked: List<BlockedUser> = emptyList(),
) {
    /** Hashtags shown on the home list; personal storage has its own entry point. */
    val sharedHashtags: List<Hashtag> get() = hashtags.filterNot { it.personal }
    val personal: Hashtag? get() = hashtags.firstOrNull { it.personal }

    fun hashtag(id: String): Hashtag? = hashtags.firstOrNull { it.id == id }

    companion object {
        const val FREE_QUOTA = 1L shl 30
    }
}

data class BlockedUser(val id: String, val name: String)

/** Someone in a hashtag; [owner] marks the person who created it. */
data class Member(val id: String, val name: String, val joinedAt: Long, val owner: Boolean)

/** Why a file is being reported; [code] is the value the server stores. */
enum class ReportReason(val code: String) {
    ILLEGAL("illegal"), SEXUAL("sexual"), HATE("hate"), MALWARE("malware"), OTHER("other"),
}

class CloudException(val reason: Reason, cause: Throwable? = null) : Exception(reason.name, cause) {
    enum class Reason {
        INVALID_NAME, DUPLICATE, NOT_FOUND, PASSWORD_REQUIRED, WRONG_PASSWORD, TOO_MANY_ATTEMPTS,
        GUEST_DISABLED, SIGN_IN_FAILED, SESSION_EXPIRED, NETWORK, UNKNOWN,
    }
}

/** A file handed to the repository; [open] is called once, off the main thread. */
class IncomingFile(val name: String, val mime: String, val open: () -> java.io.InputStream)

/** [tooLarge] counts files over the per-file limit or the remaining quota. */
data class AddResult(val added: Int, val tooLarge: Int, val failed: Int)

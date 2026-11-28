package dev.realitech.hashcloud.data

data class User(
    val id: String,
    val name: String,
    val email: String? = null,
    val plus: Boolean = false,
)

data class CloudFile(
    val id: String,
    val name: String,
    val mime: String,
    val size: Long,
    val uploader: String,
    val addedAt: Long,
) {
    val extension: String get() = name.substringAfterLast('.', "").lowercase().take(5)
    val baseName: String get() = if (extension.isEmpty()) name else name.substringBeforeLast('.')
    val isImage: Boolean get() = mime.startsWith("image/")
}

data class Hashtag(
    val id: String,
    val name: String,
    val createdAt: Long,
    val passwordSalt: String? = null,
    val passwordHash: String? = null,
    val files: List<CloudFile> = emptyList(),
) {
    val isPersonal: Boolean get() = id == PERSONAL_ID
    val hasPassword: Boolean get() = passwordHash != null
    val size: Long get() = files.sumOf { it.size }

    companion object {
        const val PERSONAL_ID = "personal"
    }
}

data class AppState(
    val user: User? = null,
    val hashtags: List<Hashtag> = emptyList(),
) {
    val usedBytes: Long get() = hashtags.sumOf { it.size }
    val quotaBytes: Long get() = if (user?.plus == true) PLUS_QUOTA else FREE_QUOTA

    /** Hashtags shown on the home list; personal storage has its own entry point. */
    val sharedHashtags: List<Hashtag> get() = hashtags.filterNot { it.isPersonal }

    fun hashtag(id: String): Hashtag? = hashtags.firstOrNull { it.id == id }

    companion object {
        const val FREE_QUOTA = 1L shl 30
        const val PLUS_QUOTA = 1000L shl 30
    }
}

sealed interface CreateResult {
    data class Created(val id: String) : CreateResult
    data object Invalid : CreateResult
    data object Duplicate : CreateResult
}

/** A file handed to the repository; [open] is called once, off the main thread. */
class IncomingFile(val name: String, val mime: String, val open: () -> java.io.InputStream)

data class AddResult(val added: Int, val overQuota: Int, val failed: Int)

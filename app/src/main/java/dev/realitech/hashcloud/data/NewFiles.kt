package dev.realitech.hashcloud.data

/**
 * What one user has already been shown, by file id. Ids need no clock, so neither the device's
 * time nor two files with the same timestamp can hide or repeat one.
 */
data class SeenFiles(
    val userId: String,
    /** File ids per hashtag. A hashtag missing here was not known yet. */
    val files: Map<String, Set<String>>,
    /** Who was blocked at the time; their files were hidden, so they are not in [files]. */
    val blocked: Set<String>,
)

data class NewFiles(val hashtag: Hashtag, val files: List<CloudFile>)

/** Everything visible in this state, or null while no profile is loaded. */
fun AppState.seenFiles(): SeenFiles? = user?.let { user ->
    SeenFiles(
        user.id,
        sharedHashtags.associate { h -> h.id to h.files.mapTo(HashSet()) { it.id } },
        blocked.mapTo(HashSet()) { it.id },
    )
}

/**
 * Files other people added since [seen]. Without a baseline for this user, or for a hashtag that
 * was just joined, whatever is already there counts as old.
 */
fun AppState.newFilesSince(seen: SeenFiles?): List<NewFiles> {
    val me = user?.id ?: return emptyList()
    if (seen == null || seen.userId != me) return emptyList()
    // Unblocking someone brings their old files back; those are not new either.
    val quiet = seen.blocked + blocked.map { it.id } + me
    return sharedHashtags.mapNotNull { hashtag ->
        val known = seen.files[hashtag.id] ?: return@mapNotNull null
        val fresh = hashtag.files.filter { it.id !in known && it.uploaderId !in quiet }
        if (fresh.isEmpty()) null else NewFiles(hashtag, fresh)
    }
}

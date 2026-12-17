package dev.realitech.hashcloud.data

import java.text.Normalizer

enum class FileKind { IMAGE, VIDEO, AUDIO, DOCUMENT, OTHER }

enum class FileSort {
    NEWEST, OLDEST, NAME, LARGEST;

    /** Day headers only make sense while files are in time order. */
    val byDate: Boolean get() = this == NEWEST || this == OLDEST
}

private val Marks = Regex("\\p{M}+")
private val Spaces = Regex("\\s+")

/** Lowercase without diacritics, so "anh" finds "Ảnh" and "da lat" finds "Đà Lạt". */
fun foldText(text: String): String =
    Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
        .replace(Marks, "")
        // đ is a letter of its own, not d plus a mark, so NFD leaves it alone.
        .replace('đ', 'd')

private val ImageExtensions = setOf("jpg", "jpeg", "png", "gif", "webp", "heic", "heif", "bmp", "svg", "avif")
private val VideoExtensions = setOf("mp4", "mkv", "mov", "avi", "webm", "m4v", "3gp", "mpg", "mpeg", "wmv")
private val AudioExtensions = setOf("mp3", "wav", "m4a", "aac", "ogg", "flac", "opus", "wma", "amr")
private val DocumentExtensions = setOf(
    "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "csv", "rtf", "odt", "ods", "odp", "epub",
)
private val DocumentMimes = listOf(
    "text/", "application/pdf", "application/msword", "application/rtf", "application/epub",
    "application/vnd.openxmlformats-officedocument", "application/vnd.oasis.opendocument",
    "application/vnd.ms-excel", "application/vnd.ms-powerpoint",
)

/** Kind from the mime type; pickers often report a generic one, so the extension decides then. */
val CloudFile.kind: FileKind
    get() {
        val type = mime.lowercase()
        return when {
            type.startsWith("image/") -> FileKind.IMAGE
            type.startsWith("video/") -> FileKind.VIDEO
            type.startsWith("audio/") -> FileKind.AUDIO
            DocumentMimes.any { type.startsWith(it) } -> FileKind.DOCUMENT
            extension in ImageExtensions -> FileKind.IMAGE
            extension in VideoExtensions -> FileKind.VIDEO
            extension in AudioExtensions -> FileKind.AUDIO
            extension in DocumentExtensions -> FileKind.DOCUMENT
            else -> FileKind.OTHER
        }
    }

/** The kinds that occur in [files], in the order the filter chips show them. */
fun kindsIn(files: List<CloudFile>): List<FileKind> = files.map { it.kind }.distinct().sorted()

/**
 * [files] narrowed to [kind] (null keeps every kind) and to those whose name or uploader
 * contains every word of [query], then put in [sort] order.
 */
fun filterFiles(
    files: List<CloudFile>,
    query: String = "",
    kind: FileKind? = null,
    sort: FileSort = FileSort.NEWEST,
): List<CloudFile> {
    val words = foldText(query).split(Spaces).filter { it.isNotEmpty() }
    val matching = files.filter { file ->
        (kind == null || file.kind == kind) && (
            words.isEmpty() || foldText("${file.name}\n${file.uploader}").let { text -> words.all { it in text } }
            )
    }
    val newest = compareByDescending<CloudFile> { it.addedAt }
    return when (sort) {
        FileSort.NEWEST -> matching.sortedWith(newest)
        FileSort.OLDEST -> matching.sortedBy { it.addedAt }
        FileSort.NAME -> matching.sortedWith(compareBy<CloudFile> { foldText(it.name) }.then(newest))
        FileSort.LARGEST -> matching.sortedWith(compareByDescending<CloudFile> { it.size }.then(newest))
    }
}

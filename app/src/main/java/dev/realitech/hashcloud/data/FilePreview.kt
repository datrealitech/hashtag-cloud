package dev.realitech.hashcloud.data

import java.io.File

enum class PreviewType { IMAGE, PDF, VIDEO, AUDIO, TEXT }

private val TextExtensions = setOf("txt", "md", "csv", "log", "json")

/** How the app itself can show this file, or null when only another app can. */
val CloudFile.preview: PreviewType?
    get() {
        val type = mime.lowercase().substringBefore(';').trim()
        return when (kind) {
            // The platform decoders have no SVG support.
            FileKind.IMAGE -> PreviewType.IMAGE.takeUnless { type.startsWith("image/svg") || extension == "svg" }
            FileKind.VIDEO -> PreviewType.VIDEO
            FileKind.AUDIO -> PreviewType.AUDIO
            FileKind.DOCUMENT, FileKind.OTHER -> when {
                // Formatted documents, although some pickers call RTF text.
                type == "text/rtf" || extension == "rtf" -> null
                type == "application/pdf" -> PreviewType.PDF
                type.startsWith("text/") || type == "application/json" -> PreviewType.TEXT
                extension == "pdf" -> PreviewType.PDF
                // Also covers .csv, which Android often reports as an Excel type.
                extension in TextExtensions -> PreviewType.TEXT
                else -> null
            }
        }
    }

const val MAX_PREVIEW_TEXT = 200 * 1024

/** [cut] is true when the file goes on after [text]. */
class TextPreview(val text: String, val cut: Boolean)

fun readTextPreview(file: File, limit: Int = MAX_PREVIEW_TEXT): TextPreview {
    val buffer = ByteArray(limit + 1)
    var length = 0
    file.inputStream().use { input ->
        while (length < buffer.size) {
            val read = input.read(buffer, length, buffer.size - length)
            if (read < 0) break
            length += read
        }
    }
    return textPreview(buffer.copyOf(length), limit)
}

/** The first [limit] bytes as text, without splitting the last character. */
fun textPreview(bytes: ByteArray, limit: Int = MAX_PREVIEW_TEXT): TextPreview {
    val cut = bytes.size > limit
    val first = bytes.getOrNull(0)?.toInt()
    val second = bytes.getOrNull(1)?.toInt()
    // Windows programs still save "Unicode text" as UTF-16, always with a byte order mark.
    if ((first == -1 && second == -2) || (first == -2 && second == -1)) {
        val text = String(bytes, 0, minOf(bytes.size, limit) and 1.inv(), Charsets.UTF_16)
        // Half of a surrogate pair at the cut decodes to the replacement character.
        return TextPreview(if (cut) text.removeSuffix("\uFFFD") else text, cut)
    }
    var end = minOf(bytes.size, limit)
    if (cut) {
        // Back up to where the character crossing the limit starts. Other encodings can have
        // endless runs of such bytes, but a UTF-8 character has at most three.
        var back = 0
        while (back < 3 && end - back > 0 && bytes[end - back].toInt() and 0xC0 == 0x80) back++
        if (bytes[end - back].toInt() and 0xC0 != 0x80) end -= back
    }
    return TextPreview(String(bytes, 0, end, Charsets.UTF_8).removePrefix("\uFEFF"), cut)
}

/** Screens draw nothing larger than about 100 MB; this keeps a bitmap at 32 MB and inside texture limits. */
private const val MAX_PIXELS = 8_000_000L
private const val MAX_SIDE = 4096

/** Power of two to shrink a [width] x [height] picture by while decoding. */
fun sampleSize(width: Int, height: Int): Int {
    var sample = 1
    while (
        maxOf(width, height) / sample > MAX_SIDE ||
        (width / sample).toLong() * (height / sample) > MAX_PIXELS
    ) sample *= 2
    return sample
}

/** Bitmap size for a [pageWidth] x [pageHeight] page shown [width] pixels wide, within the same limits. */
fun pageBitmapSize(pageWidth: Int, pageHeight: Int, width: Int): Pair<Int, Int> {
    val w = pageWidth.coerceAtLeast(1).toDouble()
    val h = pageHeight.coerceAtLeast(1).toDouble()
    val scale = minOf(width / w, MAX_SIDE / maxOf(w, h), Math.sqrt(MAX_PIXELS / (w * h)))
    return (w * scale).toInt().coerceAtLeast(1) to (h * scale).toInt().coerceAtLeast(1)
}

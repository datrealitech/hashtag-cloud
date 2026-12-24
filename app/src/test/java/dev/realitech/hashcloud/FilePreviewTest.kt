package dev.realitech.hashcloud

import dev.realitech.hashcloud.data.CloudFile
import dev.realitech.hashcloud.data.PreviewType
import dev.realitech.hashcloud.data.localFileName
import dev.realitech.hashcloud.data.pageBitmapSize
import dev.realitech.hashcloud.data.preview
import dev.realitech.hashcloud.data.sampleSize
import dev.realitech.hashcloud.data.textPreview
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FilePreviewTest {
    private fun type(name: String, mime: String = "application/octet-stream") =
        CloudFile(name, name, mime, 1, "An", "u", 0, "h/$name").preview

    @Test
    fun picksPreviewFromMimeThenExtension() {
        assertEquals(PreviewType.IMAGE, type("a", "image/jpeg"))
        assertEquals(PreviewType.IMAGE, type("a.HEIC"))
        assertEquals(PreviewType.VIDEO, type("a.mp4"))
        assertEquals(PreviewType.AUDIO, type("a", "audio/mpeg"))
        assertEquals(PreviewType.PDF, type("a", "application/pdf"))
        assertEquals(PreviewType.PDF, type("a.pdf"))
        assertEquals(PreviewType.TEXT, type("a", "text/plain; charset=utf-8"))
        assertEquals(PreviewType.TEXT, type("a", "application/json"))
        assertEquals(PreviewType.TEXT, type("a.csv", "application/vnd.ms-excel"))
        for (ext in listOf("json", "md", "csv", "log", "txt")) assertEquals(PreviewType.TEXT, type("a.$ext"))
    }

    @Test
    fun leavesOtherTypesToOtherApps() {
        assertNull(type("a.docx"))
        assertNull(type("a.zip", "application/zip"))
        assertNull(type("a.svg", "image/svg+xml"))
        assertNull(type("a.rtf", "text/rtf"))
        assertNull(type("a"))
    }

    @Test
    fun shortTextIsKeptWhole() {
        val preview = textPreview("Đà Lạt".toByteArray(), 9)
        assertEquals("Đà Lạt", textPreview("Đà Lạt".toByteArray()).text)
        assertTrue(preview.cut)
        assertFalse(textPreview("abc".toByteArray(), 3).cut)
        assertEquals("", textPreview(ByteArray(0)).text)
    }

    @Test
    fun cutTextNeverSplitsACharacter() {
        for (char in listOf("é", "ạ", "😀")) {
            val bytes = char.repeat(4).toByteArray()
            val width = bytes.size / 4
            for (limit in 0 until bytes.size) {
                assertEquals("$char at $limit", char.repeat(limit / width), textPreview(bytes, limit).text)
            }
        }
    }

    @Test
    fun readsByteOrderMarksAndSurvivesInvalidBytes() {
        assertEquals("ạ", textPreview("\uFEFFạ".toByteArray()).text)
        val utf16 = byteArrayOf(-1, -2) + "ạ😀".toByteArray(Charsets.UTF_16LE)
        assertEquals("ạ😀", textPreview(utf16).text)
        assertEquals("ạ", textPreview(utf16, 6).text)
        assertEquals(5, textPreview(ByteArray(9) { 0x80.toByte() }, 5).text.length)
    }

    @Test
    fun largeImagesAreDownsampled() {
        assertEquals(1, sampleSize(3000, 2000))
        assertEquals(2, sampleSize(4000, 3000))
        assertEquals(4, sampleSize(12000, 9000))
        assertEquals(8, sampleSize(30000, 10))
        assertTrue(sampleSize(Int.MAX_VALUE, Int.MAX_VALUE) > 1)
    }

    @Test
    fun pdfPagesStayWithinLimits() {
        assertEquals(1000 to 1414, pageBitmapSize(1000, 1414, 1000))
        assertEquals(1 to 4096, pageBitmapSize(1, 14400, 1080))
        val (w, h) = pageBitmapSize(595, 842, 4000)
        assertTrue(w.toLong() * h <= 8_000_000)
        assertEquals(1080 to 1080, pageBitmapSize(0, 0, 1080))
    }

    @Test
    fun remoteNamesCannotLeaveTheCacheFolder() {
        assertEquals(".._.._session.json", localFileName("../../session.json"))
        assertEquals("file", localFileName(".."))
        assertEquals("Ảnh 1.jpg", localFileName("Ảnh 1.jpg"))
    }
}

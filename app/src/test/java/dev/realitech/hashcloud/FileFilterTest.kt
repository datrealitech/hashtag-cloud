package dev.realitech.hashcloud

import dev.realitech.hashcloud.data.CloudFile
import dev.realitech.hashcloud.data.FileKind
import dev.realitech.hashcloud.data.FileSort
import dev.realitech.hashcloud.data.filterFiles
import dev.realitech.hashcloud.data.foldText
import dev.realitech.hashcloud.data.kind
import dev.realitech.hashcloud.data.kindsIn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FileFilterTest {
    private fun file(
        name: String,
        mime: String = "application/octet-stream",
        size: Long = 1,
        uploader: String = "An",
        addedAt: Long = 0,
    ) = CloudFile(name, name, mime, size, uploader, "u-$uploader", addedAt, "h/$name")

    private val photo = file("Ảnh Đà Lạt.jpg", "image/jpeg", size = 300, uploader = "Đạt", addedAt = 4)
    private val clip = file("clip.mp4", "video/mp4", size = 900, uploader = "Hương", addedAt = 3)
    private val song = file("Bài hát.mp3", "audio/mpeg", size = 50, uploader = "Đạt", addedAt = 2)
    private val report = file("báo cáo.pdf", "application/pdf", size = 700, uploader = "Nguyễn Thị Hương", addedAt = 1)
    private val archive = file("Zalo.zip", "application/zip", size = 100, uploader = "An", addedAt = 5)
    private val all = listOf(photo, clip, song, report, archive)

    private fun names(files: List<CloudFile>) = files.map { it.name }

    @Test
    fun `text is folded to lowercase without diacritics`() {
        assertEquals("anh da lat", foldText("Ảnh Đà Lạt"))
        assertEquals("duong di", foldText("ĐƯỜNG đi"))
        assertEquals("nguyen thi huong", foldText("Nguyễn Thị Hương"))
        // Decomposed input folds the same as precomposed.
        assertEquals("a", foldText("a\u0309"))
    }

    @Test
    fun `search ignores case and Vietnamese diacritics`() {
        assertEquals(listOf(photo), filterFiles(all, "anh"))
        assertEquals(listOf(photo), filterFiles(all, "da lat"))
        assertEquals(listOf(photo), filterFiles(all, "ĐÀ LẠT"))
        assertEquals(listOf(report), filterFiles(all, "  Bao   CAO "))
        assertTrue(filterFiles(all, "khong co").isEmpty())
    }

    @Test
    fun `search matches the uploader name`() {
        assertEquals(listOf(photo, song), filterFiles(all, "dat"))
        assertEquals(listOf(clip, report), filterFiles(all, "huong"))
        // Words may be split between the file name and the uploader.
        assertEquals(listOf(report), filterFiles(all, "pdf nguyen"))
    }

    @Test
    fun `empty query keeps everything, newest first`() {
        assertEquals(listOf(archive, photo, clip, song, report), filterFiles(all))
        assertEquals(filterFiles(all), filterFiles(all, "   "))
        assertTrue(filterFiles(emptyList(), "anh").isEmpty())
    }

    @Test
    fun `kind comes from the mime type`() {
        assertEquals(FileKind.IMAGE, photo.kind)
        assertEquals(FileKind.VIDEO, clip.kind)
        assertEquals(FileKind.AUDIO, song.kind)
        assertEquals(FileKind.DOCUMENT, report.kind)
        assertEquals(FileKind.OTHER, archive.kind)
        assertEquals(FileKind.DOCUMENT, file("notes", "text/plain").kind)
        assertEquals(
            FileKind.DOCUMENT,
            file("a", "application/vnd.openxmlformats-officedocument.wordprocessingml.document").kind,
        )
        // The mime type wins over a misleading extension.
        assertEquals(FileKind.IMAGE, file("scan.pdf", "IMAGE/PNG").kind)
    }

    @Test
    fun `kind falls back to the extension`() {
        assertEquals(FileKind.IMAGE, file("a.HEIC").kind)
        assertEquals(FileKind.VIDEO, file("a.mkv", "").kind)
        assertEquals(FileKind.AUDIO, file("a.flac").kind)
        assertEquals(FileKind.AUDIO, file("a.ogg", "application/ogg").kind)
        assertEquals(FileKind.DOCUMENT, file("a.xlsx").kind)
        assertEquals(FileKind.OTHER, file("a.apk").kind)
        assertEquals(FileKind.OTHER, file("no extension").kind)
    }

    @Test
    fun `kind filter keeps one kind and combines with search`() {
        assertEquals(listOf(photo), filterFiles(all, kind = FileKind.IMAGE))
        assertEquals(listOf(clip), filterFiles(all, kind = FileKind.VIDEO))
        assertEquals(listOf(song), filterFiles(all, kind = FileKind.AUDIO))
        assertEquals(listOf(report), filterFiles(all, kind = FileKind.DOCUMENT))
        assertEquals(listOf(archive), filterFiles(all, kind = FileKind.OTHER))
        assertEquals(listOf(song), filterFiles(all, "dat", FileKind.AUDIO))
        assertTrue(filterFiles(all, "dat", FileKind.VIDEO).isEmpty())
    }

    @Test
    fun `kinds present are listed in chip order`() {
        assertEquals(FileKind.entries, kindsIn(all))
        assertEquals(listOf(FileKind.IMAGE, FileKind.OTHER), kindsIn(listOf(archive, photo, archive)))
        assertTrue(kindsIn(emptyList()).isEmpty())
    }

    @Test
    fun `sorts by date, name and size`() {
        assertEquals(listOf(archive, photo, clip, song, report), filterFiles(all, sort = FileSort.NEWEST))
        assertEquals(listOf(report, song, clip, photo, archive), filterFiles(all, sort = FileSort.OLDEST))
        assertEquals(listOf(clip, report, photo, archive, song), filterFiles(all, sort = FileSort.LARGEST))
        // By name without diacritics or case: anh, bai, bao, clip, zalo.
        assertEquals(
            names(listOf(photo, song, report, clip, archive)),
            names(filterFiles(all, sort = FileSort.NAME)),
        )
    }

    @Test
    fun `ties fall back to newest first`() {
        val older = file("same.txt", size = 10, addedAt = 1).copy(id = "older")
        val newer = file("same.txt", size = 10, addedAt = 2).copy(id = "newer")
        assertEquals(listOf(newer, older), filterFiles(listOf(older, newer), sort = FileSort.NAME))
        assertEquals(listOf(newer, older), filterFiles(listOf(older, newer), sort = FileSort.LARGEST))
    }

    @Test
    fun `only date sorts keep day headers`() {
        assertTrue(FileSort.NEWEST.byDate)
        assertTrue(FileSort.OLDEST.byDate)
        assertFalse(FileSort.NAME.byDate)
        assertFalse(FileSort.LARGEST.byDate)
    }
}

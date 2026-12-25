package dev.realitech.hashcloud

import dev.realitech.hashcloud.data.localFileName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalFileNameTest {
    @Test
    fun `names cannot leave their folder`() {
        assertEquals(".._.._x", localFileName("../../x"))
        assertEquals("a_b", localFileName("a\\b"))
        assertEquals("file", localFileName(".."))
        assertEquals("file", localFileName(" "))
    }

    @Test
    fun `long names are cut by bytes and keep their extension`() {
        for (long in listOf("ạ".repeat(250) + ".jpg", "\uD83D\uDE00".repeat(120) + ".jpg")) {
            val name = localFileName(long)
            assertTrue(name.toByteArray().size in 190..200)
            assertTrue(name.endsWith(".jpg"))
            assertTrue('?' !in String(name.toByteArray()))
        }
        assertEquals("ảnh.jpg", localFileName("ảnh.jpg"))
    }
}

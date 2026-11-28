package dev.realitech.hashcloud

import dev.realitech.hashcloud.data.AddResult
import dev.realitech.hashcloud.data.AppState
import dev.realitech.hashcloud.data.CloudRepository
import dev.realitech.hashcloud.data.CreateResult
import dev.realitech.hashcloud.data.Hashtag
import dev.realitech.hashcloud.data.IncomingFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.InputStream

class CloudRepositoryTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun repo() = CloudRepository(tmp.root).apply { signIn("Dat", null) }

    private fun bytes(name: String, size: Int) = IncomingFile(name, "image/jpeg") { ByteArray(size).inputStream() }

    private fun CloudRepository.create(name: String) = (createHashtag(name) as CreateResult.Created).id

    @Test
    fun `sign in creates personal storage that stays off the shared list`() {
        val state = repo().state.value
        assertEquals("Dat", state.user?.name)
        assertEquals(listOf(Hashtag.PERSONAL_ID), state.hashtags.map { it.id })
        assertTrue(state.sharedHashtags.isEmpty())
    }

    @Test
    fun `hashtag names are normalized and validated`() {
        val repo = repo()
        val id = repo.create(" #DatWork94 ")
        assertEquals("datwork94", repo.state.value.hashtag(id)?.name)
        assertEquals(CreateResult.Duplicate, repo.createHashtag("datwork94"))
        assertEquals(CreateResult.Invalid, repo.createHashtag("a"))
        assertEquals(CreateResult.Invalid, repo.createHashtag("has space"))
        assertTrue(repo.createHashtag("việt_nam") is CreateResult.Created)
    }

    @Test
    fun `password locks and unlocks`() {
        val repo = repo()
        val id = repo.create("work")
        assertTrue(repo.checkPassword(id, "anything"))
        repo.setPassword(id, "s3cret")
        assertTrue(repo.state.value.hashtag(id)!!.hasPassword)
        assertTrue(repo.checkPassword(id, "s3cret"))
        assertFalse(repo.checkPassword(id, "S3cret"))
        repo.setPassword(id, null)
        assertFalse(repo.state.value.hashtag(id)!!.hasPassword)
    }

    @Test
    fun `files are copied, counted and survive a restart`() {
        val repo = repo()
        val id = repo.create("work")
        repo.setPassword(id, "pw")
        assertEquals(AddResult(2, 0, 0), repo.addFiles(id, listOf(bytes("a.JPG", 1000), bytes("dir/b", 24))))

        val reloaded = CloudRepository(tmp.root)
        val hashtag = reloaded.state.value.hashtag(id)!!
        assertEquals(1024L, reloaded.state.value.usedBytes)
        assertEquals(listOf("a.JPG", "dir_b"), hashtag.files.map { it.name })
        assertEquals("jpg", hashtag.files[0].extension)
        assertEquals(1000L, reloaded.blob(id, hashtag.files[0]).length())
        assertTrue(reloaded.checkPassword(id, "pw"))

        reloaded.deleteFile(id, hashtag.files[0].id)
        assertEquals(24L, reloaded.state.value.usedBytes)
        assertFalse(reloaded.blob(id, hashtag.files[0]).exists())
    }

    @Test
    fun `files over quota or unreadable are skipped without leftovers`() {
        val repo = repo()
        val id = repo.create("work")
        val endless = object : InputStream() {
            override fun read() = 0
            override fun read(b: ByteArray, off: Int, len: Int) = len
        }
        val result = repo.addFiles(
            id,
            listOf(
                IncomingFile("huge.bin", "application/octet-stream") { endless },
                IncomingFile("gone.txt", "text/plain") { error("unreadable") },
                bytes("ok.jpg", 10),
            ),
        )
        assertEquals(AddResult(added = 1, overQuota = 1, failed = 1), result)
        assertEquals(10L, repo.state.value.usedBytes)
        assertEquals(1, tmp.root.resolve("blobs/$id").list()!!.size)
    }

    @Test
    fun `plus raises the quota and deleting the account wipes everything`() {
        val repo = repo()
        assertEquals(AppState.FREE_QUOTA, repo.state.value.quotaBytes)
        repo.setPlus(true)
        assertEquals(AppState.PLUS_QUOTA, repo.state.value.quotaBytes)

        val id = repo.create("work")
        repo.addFiles(id, listOf(bytes("a.jpg", 10)))
        repo.deleteAccount()
        assertNull(repo.state.value.user)
        assertTrue(repo.state.value.hashtags.isEmpty())
        assertFalse(tmp.root.resolve("blobs").exists())
        assertNull(CloudRepository(tmp.root).state.value.user)
    }
}

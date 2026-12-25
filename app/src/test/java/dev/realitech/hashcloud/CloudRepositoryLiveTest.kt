package dev.realitech.hashcloud

import dev.realitech.hashcloud.data.AddResult
import dev.realitech.hashcloud.data.CloudException
import dev.realitech.hashcloud.data.CloudException.Reason
import dev.realitech.hashcloud.data.CloudRepository
import dev.realitech.hashcloud.data.IncomingFile
import dev.realitech.hashcloud.data.ReportReason
import dev.realitech.hashcloud.data.SessionStore
import dev.realitech.hashcloud.data.SupabaseApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.InputStream

/**
 * Runs against the real Supabase project with two existing email/password
 * accounts. Skipped unless HASHCLOUD_TEST_EMAIL_A, HASHCLOUD_TEST_EMAIL_B and
 * HASHCLOUD_TEST_PASSWORD are set.
 */
class CloudRepositoryLiveTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private class MemoryStore : SessionStore {
        var json: String? = null
        override fun load() = json
        override fun save(json: String?) { this.json = json }
    }

    private val password = System.getenv("HASHCLOUD_TEST_PASSWORD")

    private fun repo(emailVar: String, name: String, store: MemoryStore = MemoryStore()): CloudRepository {
        val email = System.getenv(emailVar)
        assumeTrue("live test accounts not configured", email != null && password != null)
        val api = SupabaseApi(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_KEY, store)
        return CloudRepository(api, tmp.newFolder()).apply { signInWithPassword(email, password, name) }
    }

    private fun bytes(name: String, size: Int) = IncomingFile(name, "image/jpeg") { ByteArray(size) { 7 }.inputStream() }

    private fun failsWith(reason: Reason, block: () -> Unit) {
        try {
            block()
            fail("expected $reason")
        } catch (e: CloudException) {
            assertEquals(reason, e.reason)
        }
    }

    @Test
    fun `share a hashtag between two accounts`() {
        val a = repo("HASHCLOUD_TEST_EMAIL_A", "Tester A")
        val b = repo("HASHCLOUD_TEST_EMAIL_B", "Tester B")
        val name = "hc_live_${System.currentTimeMillis() % 1_000_000}"
        a.state.value.sharedHashtags.forEach { a.removeHashtag(it.id) }
        val usedBefore = a.state.value.usedBytes

        assertEquals(true, a.state.value.personal?.personal)
        failsWith(Reason.INVALID_NAME) { a.createHashtag("no spaces") }
        val id = a.createHashtag(" #${name.uppercase()} ")
        try {
            assertEquals(name, a.state.value.hashtag(id)?.name)
            failsWith(Reason.DUPLICATE) { b.createHashtag(name) }

            val endless = object : InputStream() {
                override fun read() = 0
                override fun read(b: ByteArray, off: Int, len: Int) = len
            }
            val result = a.addFiles(
                id,
                listOf(
                    bytes("ảnh chụp.JPG", 4000),
                    IncomingFile("huge.bin", "application/octet-stream") { endless },
                    IncomingFile("gone.txt", "text/plain") { error("unreadable") },
                ),
            )
            assertEquals(AddResult(added = 1, tooLarge = 1, failed = 1), result)
            val file = a.state.value.hashtag(id)!!.files.single()
            assertEquals("ảnh chụp.JPG", file.name)
            assertEquals("jpg", file.extension)
            assertEquals(4000L, file.size)
            assertEquals("image/jpeg", file.mime)
            assertEquals(usedBefore + 4000, a.state.value.usedBytes)

            a.setPassword(id, "s3cret")
            assertTrue(a.state.value.hashtag(id)!!.hasPassword)
            failsWith(Reason.NOT_FOUND) { b.joinHashtag("${name}_nope", null) }
            failsWith(Reason.PASSWORD_REQUIRED) { b.joinHashtag(name, null) }
            failsWith(Reason.WRONG_PASSWORD) { b.joinHashtag(name, "S3cret") }
            assertEquals(id, b.joinHashtag("#$name", "s3cret"))

            val seen = b.state.value.hashtag(id)!!.files.single()
            assertEquals("Tester A", seen.uploader)
            val blob = b.blob(seen)
            assertEquals(4000L, blob.length())
            assertTrue(blob.readBytes().all { it == 7.toByte() })

            // A member can add files but cannot delete someone else's, or the hashtag.
            assertEquals(AddResult(1, 0, 0), b.addFiles(id, listOf(bytes("b.jpg", 10))))
            b.deleteFile(seen)
            assertEquals(2, b.state.value.hashtag(id)!!.files.size)
            b.removeHashtag(id)
            assertNull(b.state.value.hashtag(id))
            a.refresh()
            assertEquals(2, a.state.value.hashtag(id)!!.files.size)

            a.deleteFile(file)
            assertEquals(1, a.state.value.hashtag(id)!!.files.size)
            assertEquals(usedBefore, a.state.value.usedBytes)
        } finally {
            a.removeHashtag(id)
        }
        assertNull(a.state.value.hashtag(id))
        b.refresh()
        assertEquals(0L, b.state.value.usedBytes)
    }

    @Test
    fun `reporting and blocking hide another member's files`() {
        val a = repo("HASHCLOUD_TEST_EMAIL_A", "Tester A")
        val b = repo("HASHCLOUD_TEST_EMAIL_B", "Tester B")
        a.state.value.sharedHashtags.forEach { a.removeHashtag(it.id) }
        b.state.value.blocked.forEach { b.unblock(it.id) }
        val id = a.createHashtag("hc_report_${System.currentTimeMillis() % 1_000_000}")
        try {
            a.addFiles(id, listOf(bytes("from-a.jpg", 10)))
            b.joinHashtag(a.state.value.hashtag(id)!!.name, null)
            b.addFiles(id, listOf(bytes("from-b.jpg", 10)))
            val theirs = b.state.value.hashtag(id)!!.files.single { it.name == "from-a.jpg" }

            // Reporting twice is fine, and a file outside your hashtags cannot be reported.
            b.reportFile(theirs, ReportReason.MALWARE)
            b.reportFile(theirs, ReportReason.OTHER)
            failsWith(Reason.UNKNOWN) { b.reportFile(theirs.copy(id = "00000000-0000-0000-0000-000000000000"), ReportReason.OTHER) }

            b.blockUploader(theirs)
            b.blockUploader(theirs)
            assertEquals(listOf("Tester A"), b.state.value.blocked.map { it.name })
            assertEquals(listOf("from-b.jpg"), b.state.value.hashtag(id)!!.files.map { it.name })
            // Blocking is one-sided, and you cannot block yourself.
            a.refresh()
            assertEquals(2, a.state.value.hashtag(id)!!.files.size)
            b.blockUploader(b.state.value.hashtag(id)!!.files.single())
            assertEquals(1, b.state.value.blocked.size)

            b.unblock(b.state.value.blocked.single().id)
            assertTrue(b.state.value.blocked.isEmpty())
            assertEquals(2, b.state.value.hashtag(id)!!.files.size)
        } finally {
            b.refresh()
            b.state.value.hashtag(id)?.files?.filter { it.uploader == "Tester B" }?.forEach { b.deleteFile(it) }
            a.removeHashtag(id)
        }
    }

    @Test
    fun `password guessing is cut off`() {
        val a = repo("HASHCLOUD_TEST_EMAIL_A", "Tester A")
        val b = repo("HASHCLOUD_TEST_EMAIL_B", "Tester B")
        val name = "hc_guess_${System.currentTimeMillis() % 1_000_000}"
        val id = a.createHashtag(name)
        try {
            a.setPassword(id, "s3cret")
            repeat(5) { failsWith(Reason.WRONG_PASSWORD) { b.joinHashtag(name, "guess$it") } }
            // Even the right password is refused while the limit holds.
            failsWith(Reason.TOO_MANY_ATTEMPTS) { b.joinHashtag(name, "s3cret") }
            assertNull(b.state.value.hashtag(id))
            // Members listed and removed by the owner only.
            a.setPassword(id, null)
            b.joinHashtag(name, null)
            assertEquals(2, a.members(id).size)
            val bId = b.state.value.user!!.id
            failsWith(Reason.UNKNOWN) { b.removeMember(id, a.state.value.user!!.id) }
            a.removeMember(id, bId)
            b.refresh()
            assertNull(b.state.value.hashtag(id))
        } finally {
            a.removeHashtag(id)
        }
    }

    @Test
    fun `deleting a hashtag erases files its owner cannot see`() {
        val a = repo("HASHCLOUD_TEST_EMAIL_A", "Tester A")
        val b = repo("HASHCLOUD_TEST_EMAIL_B", "Tester B")
        val before = b.state.value.usedBytes
        val id = a.createHashtag("hc_erase_${System.currentTimeMillis() % 1_000_000}")
        b.joinHashtag(a.state.value.hashtag(id)!!.name, null)
        b.addFiles(id, listOf(bytes("from-b.jpg", 10)))
        a.refresh()
        a.blockUploader(a.state.value.hashtag(id)!!.files.single())
        assertTrue(a.state.value.hashtag(id)!!.files.isEmpty())
        a.unblock(a.state.value.blocked.single().id)
        a.blockUploader(a.state.value.hashtag(id)!!.files.single())
        a.removeHashtag(id)
        a.unblock(a.state.value.blocked.single().id)
        b.refresh()
        assertEquals(before, b.state.value.usedBytes)
    }

    @Test
    fun `session survives a restart and sign out ends it`() {
        val store = MemoryStore()
        val first = repo("HASHCLOUD_TEST_EMAIL_A", "Tester A", store)
        first.rename("Tester A2")
        assertEquals("Tester A2", first.state.value.user?.name)

        val api = SupabaseApi(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_KEY, store)
        val second = CloudRepository(api, tmp.newFolder())
        assertTrue(second.hasSession)
        second.refresh()
        assertEquals("Tester A2", second.state.value.user?.name)
        second.rename("Tester A")

        second.signOut()
        assertFalse(second.hasSession)
        assertNull(store.json)
        assertNull(second.state.value.user)
        failsWith(Reason.SESSION_EXPIRED) { second.refresh() }
    }

    @Test
    fun `guests can share, and deleting their account erases everything`() {
        assumeTrue("live tests not requested", System.getenv("HASHCLOUD_TEST_GUESTS") != null)
        fun guest(name: String) = CloudRepository(
            SupabaseApi(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_KEY, MemoryStore()), tmp.newFolder(),
        ).apply { signInAsGuest(name) }
        val a = guest("Khách A")
        val b = guest("Khách B")
        try {
            assertEquals("Khách A", a.state.value.user?.name)
            val name = "hc_guest_${System.currentTimeMillis() % 1_000_000}"
            val id = a.createHashtag(name)
            a.setPassword(id, "s3cret")
            failsWith(Reason.WRONG_PASSWORD) { b.joinHashtag(name, "nope") }
            b.joinHashtag(name, "s3cret")
            assertEquals(AddResult(1, 0, 0), b.addFiles(id, listOf(bytes("b.jpg", 10))))
            a.refresh()
            assertEquals("Khách B", a.state.value.hashtag(id)!!.files.single().uploader)
            b.deleteAccount()
            assertFalse(b.hasSession)
            a.refresh()
            assertTrue(a.state.value.hashtag(id)!!.files.isEmpty())
        } finally {
            if (b.hasSession) b.deleteAccount()
            a.deleteAccount()
        }
        assertNull(a.state.value.user)
    }
}

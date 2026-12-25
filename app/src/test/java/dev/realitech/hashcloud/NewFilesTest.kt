package dev.realitech.hashcloud

import dev.realitech.hashcloud.data.AppState
import dev.realitech.hashcloud.data.BlockedUser
import dev.realitech.hashcloud.data.CloudFile
import dev.realitech.hashcloud.data.Hashtag
import dev.realitech.hashcloud.data.User
import dev.realitech.hashcloud.data.newFilesSince
import dev.realitech.hashcloud.data.seenFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NewFilesTest {
    private fun file(id: String, by: String = "ann", addedAt: Long = 0) =
        CloudFile(id, "$id.txt", "text/plain", 1, by, by, addedAt, "h/$id")

    private fun tag(id: String, vararg files: CloudFile, personal: Boolean = false) =
        Hashtag(id, if (personal) "" else id, "me", personal = personal, files = files.toList())

    private fun state(vararg tags: Hashtag, user: String = "me", blocked: List<String> = emptyList()) =
        AppState(User(user, user), tags.toList(), blocked = blocked.map { BlockedUser(it, it) })

    /** New file ids per hashtag when going from [before] to [after]. */
    private fun diff(before: AppState, after: AppState) =
        after.newFilesSince(before.seenFiles()).associate { new -> new.hashtag.id to new.files.map { it.id } }

    private val none = emptyMap<String, List<String>>()

    @Test
    fun `files from others are grouped by hashtag`() {
        val before = state(tag("a", file("1")), tag("b"), tag("c", file("9")))
        val after = state(tag("a", file("1"), file("2"), file("3", "bob")), tag("b", file("4")), tag("c", file("9")))
        assertEquals(mapOf("a" to listOf("2", "3"), "b" to listOf("4")), diff(before, after))
        assertEquals(none, diff(after, after))
    }

    @Test
    fun `the timestamp plays no part`() {
        val before = state(tag("a", file("1", addedAt = 5_000)))
        assertEquals(mapOf("a" to listOf("2")), diff(before, state(tag("a", file("1", addedAt = 5_000), file("2", addedAt = 10)))))
    }

    @Test
    fun `the first check and another account only set the baseline`() {
        val now = state(tag("a", file("1")))
        assertEquals(emptyList<Any>(), now.newFilesSince(null))
        assertEquals(none, diff(state(tag("a"), user = "someone"), now))
    }

    @Test
    fun `nothing is known while signed out`() {
        assertNull(AppState().seenFiles())
        assertEquals(none, diff(state(tag("a")), AppState()))
    }

    @Test
    fun `files already in a newly joined hashtag are old, later ones are new`() {
        val joined = state(tag("a"), tag("b", file("1")))
        assertEquals(none, diff(state(tag("a")), joined))
        assertEquals(mapOf("b" to listOf("2")), diff(joined, state(tag("a"), tag("b", file("1"), file("2")))))
    }

    @Test
    fun `leaving and joining again starts over`() {
        val left = state(tag("b"))
        assertEquals(none, diff(left, state(tag("b"), tag("a", file("1"), file("2")))))
    }

    @Test
    fun `own files and personal storage never notify`() {
        val before = state(tag("a"), tag("p", personal = true))
        assertEquals(none, diff(before, state(tag("a", file("1", "me")), tag("p", file("2"), personal = true))))
    }

    @Test
    fun `blocked people stay quiet, also right after unblocking`() {
        val blocked = state(tag("a"), blocked = listOf("ann"))
        assertEquals(none, diff(state(tag("a")), state(tag("a", file("1")), blocked = listOf("ann"))))
        val unblocked = state(tag("a", file("1"), file("2", "bob")))
        assertEquals(mapOf("a" to listOf("2")), diff(blocked, unblocked))
        assertEquals(mapOf("a" to listOf("3")), diff(unblocked, state(tag("a", file("1"), file("2", "bob"), file("3")))))
    }

    @Test
    fun `deleting a file is not news`() {
        assertEquals(none, diff(state(tag("a", file("1"), file("2"))), state(tag("a", file("2")))))
    }
}

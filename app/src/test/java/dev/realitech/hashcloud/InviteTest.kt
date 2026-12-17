package dev.realitech.hashcloud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InviteTest {
    @Test
    fun `invite url encodes the name and tolerates a trailing slash`() {
        assertEquals("https://example.com/app/join.html?tag=datwork94", Invite.url("https://example.com/app", "datwork94"))
        assertEquals("https://example.com/join.html?tag=vi%E1%BB%87t_nam", Invite.url("https://example.com/", "việt_nam"))
    }

    @Test
    fun `deep link yields the normalized name`() {
        assertEquals("datwork94", Invite.nameFrom("hashcloud://join/DatWork94"))
        assertEquals("datwork94", Invite.nameFrom("HASHCLOUD://JOIN/datwork94/"))
        assertEquals("việt_nam", Invite.nameFrom("hashcloud://join/vi%E1%BB%87t_nam"))
        assertEquals("việt_nam", Invite.nameFrom("hashcloud://join/việt_nam"))
    }

    @Test
    fun `anything else is ignored`() {
        assertNull(Invite.nameFrom(null))
        assertNull(Invite.nameFrom(""))
        assertNull(Invite.nameFrom("hashcloud://join"))
        assertNull(Invite.nameFrom("hashcloud://join/"))
        assertNull(Invite.nameFrom("hashcloud://join/a"))
        assertNull(Invite.nameFrom("hashcloud://join/a/b"))
        assertNull(Invite.nameFrom("hashcloud://join/has%20space"))
        assertNull(Invite.nameFrom("hashcloud://join/" + "x".repeat(31)))
        assertNull(Invite.nameFrom("hashcloud://join/%3Cimg%20src%3Dx%3E"))
        assertNull(Invite.nameFrom("hashcloud://open/datwork94"))
        assertNull(Invite.nameFrom("https://join/datwork94"))
        assertNull(Invite.nameFrom("hashcloud://join/bad name"))
        assertNull(Invite.nameFrom("hashcloud:datwork94"))
    }

    @Test
    fun `a name survives the round trip through the invite page`() {
        // docs/join.html copies the query value into the path of the hashcloud:// link.
        val tag = Invite.url("https://example.com", "nhóm_ảnh").substringAfter("tag=")
        assertEquals("nhóm_ảnh", Invite.nameFrom("hashcloud://join/$tag"))
    }
}

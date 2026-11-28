package dev.realitech.hashcloud

import dev.realitech.hashcloud.data.CloudRepository.Companion.normalizeName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HashtagNameTest {
    @Test
    fun `names are trimmed, lowercased and validated`() {
        assertEquals("datwork94", normalizeName(" #DatWork94 "))
        assertEquals("việt_nam", normalizeName("Việt_Nam"))
        assertNull(normalizeName("a"))
        assertNull(normalizeName("has space"))
        assertNull(normalizeName("x".repeat(31)))
    }
}

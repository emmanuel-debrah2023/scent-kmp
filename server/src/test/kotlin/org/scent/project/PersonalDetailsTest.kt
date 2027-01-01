package org.scent.project

import askback.withoutPersonalDetails
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class PersonalDetailsTest {
    private fun assertRemoved(detail: String) {
        val cleaned = "gift for my dad $detail please".withoutPersonalDetails()
        assertEquals("gift for my dad please", cleaned)
    }

    @Test
    fun `an email address is removed`() = assertRemoved("sam.o+1@example.co.uk")

    @Test
    fun `a link is removed`() {
        assertRemoved("https://example.com/me?a=1")
        assertRemoved("www.example.com/me")
    }

    @Test
    fun `a handle is removed`() = assertRemoved("@sam_scents")

    @Test
    fun `a phone number is removed however it is spaced`() {
        assertRemoved("07700 900123")
        assertRemoved("+44 (0)7700-900-123")
        assertRemoved("07700900123")
    }

    @Test
    fun `a postcode is removed`() {
        assertRemoved("SW1A 1AA")
        assertRemoved("m1 1ae")
    }

    @Test
    fun `a card length number is removed`() = assertRemoved("4111 1111 1111 1111")

    @Test
    fun `budgets sizes and years survive`() {
        val query = "under £80, or 1,200 at most, 100 ml, like the 2015 one, £60-£90"

        assertEquals(query, query.withoutPersonalDetails())
    }

    @Test
    fun `text made only of personal details comes back empty`() {
        assertEquals("", "me@example.com 07700 900123".withoutPersonalDetails())
        assertFalse("@sam".withoutPersonalDetails().isNotEmpty())
    }
}

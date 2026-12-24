package org.scent.project

import askback.ClaimRules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ClaimRulesTest {
    private fun claim(
        text: String,
        vararg notes: String,
    ) = ClaimRules.claimIn(text, notes.toList(), name = "Light Blue", brand = "Bold Brand")?.label

    @Test
    fun `calling a fragrance weak or strong is a strength claim`() {
        assertEquals("strength: light", claim("A light everyday pick", "lemon"))
        assertEquals("strength: bold", claim("Bold and warm", "oud"))
        assertEquals("strength: close to the skin", claim("Sits close to the skin"))
        assertEquals("strength: lighter", claim("A lighter choice"))
        assertEquals("strength: strongly", claim("Strongly scented"))
    }

    @Test
    fun `saying how long it lasts is a wear time claim`() {
        assertEquals("wear time: long-lasting", claim("A long-lasting choice"))
        assertEquals("wear time: all day", claim("Keeps going ALL DAY"))
        assertEquals("wear time: lasts", claim("Lasts into the evening"))
    }

    @Test
    fun `saying how liked it is is a popularity claim`() {
        assertEquals("popularity: classic", claim("A classic gift"))
        assertEquals("popularity: most people", claim("A pick most people enjoy"))
    }

    @Test
    fun `a family word passes only when the listing has a note in that family`() {
        assertNull(claim("Feels fresh and clean", "Grapefruit"))
        assertNull(claim("Smooth woody base", "cedar"))
        assertEquals("family: woody", claim("Smooth woody base", "rose"))
        assertEquals("family: floral", claim("A floral lift", "cedar"))
    }

    @Test
    fun `words inside the listing's own name, brand or notes are not claims`() {
        assertNull(claim("Light Blue from Bold Brand, with lemon", "lemon"))
        assertNull(claim("Soft musk over lemon", "lemon", "soft musk"))
    }

    @Test
    fun `a banned word inside a longer word is not a claim`() {
        assertNull(claim("A delightful, boldness-free pick", "lemon"))
    }

    @Test
    fun `screen wording has no family rule, only the banned claims`() {
        assertNull(ClaimRules.bannedIn("Fresh ideas for dad"))
        assertEquals("strength: soft", ClaimRules.bannedIn("Soft scents for dad")?.label)
    }
}

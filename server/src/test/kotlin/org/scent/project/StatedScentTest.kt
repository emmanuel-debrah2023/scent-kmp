package org.scent.project

import preferences.ScentFamily
import preferences.ScentPreferences
import preferences.StatedScent
import preferences.with
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StatedScentTest {
    private val vocabulary = setOf("oud", "rose", "vanilla", "mint", "orange blossom", "saffron", "tonka bean")

    private fun notes(query: String) = StatedScent.from(query, vocabulary).notes

    @Test
    fun `a named note is stated`() {
        assertEquals(setOf("oud"), notes("treat myself, I like oud"))
        assertEquals(setOf("saffron"), notes("Something with SAFFRON."))
    }

    @Test
    fun `aliases and plurals map to the stored note`() {
        assertEquals(setOf("oud"), notes("agarwood please"))
        assertEquals(setOf("rose"), notes("she loves roses"))
        assertEquals(setOf("tonka bean"), notes("I want tonka"))
    }

    @Test
    fun `a longer note is not also read as part of another`() {
        assertEquals(setOf("orange blossom"), notes("orange blossom"))
    }

    @Test
    fun `a note inside another word is not stated`() {
        assertEquals(emptySet(), notes("a cloud of roseate minty freshness"))
    }

    @Test
    fun `a refused note is not stated`() {
        assertEquals(emptySet(), notes("no oud"))
        assertEquals(emptySet(), notes("nothing with vanilla or rose"))
        assertEquals(emptySet(), notes("I don't like oud"))
        assertEquals(emptySet(), notes("anything but oud"))
        assertEquals(emptySet(), notes("I\u2019m not a fan of rose"))
    }

    @Test
    fun `refusals without an apostrophe and with can't are read`() {
        assertEquals(emptySet(), notes("dont like oud"))
        assertEquals(emptySet(), notes("can't stand oud"))
        assertEquals(emptySet(), notes("I cannot do oud"))
        assertEquals(setOf("oud"), notes("I can't get enough of oud"))
    }

    @Test
    fun `a refusal covers the whole list it starts`() {
        assertEquals(emptySet(), notes("no oud or rose or vanilla"))
        assertEquals(emptySet(), notes("nothing with vanilla, rose"))
        assertEquals(emptySet(), notes("no oud, rose, or vanilla"))
        assertEquals(setOf("saffron"), notes("no oud, something with saffron"))
    }

    @Test
    fun `a refusal ends at the clause it is in`() {
        assertEquals(setOf("rose"), notes("not oud but I love rose"))
        assertEquals(setOf("vanilla"), notes("nothing too strong, I like vanilla"))
    }

    @Test
    fun `mint condition and rose gold are not notes`() {
        assertEquals(emptySet(), notes("a bottle in mint condition with a rose gold cap"))
    }

    @Test
    fun `a family word is stated as a family, not a note`() {
        val stated = StatedScent.from("something woody with vanilla", vocabulary)

        assertEquals(ScentFamily.WOODY, stated.family)
        assertEquals(setOf("vanilla"), stated.notes)
    }

    @Test
    fun `a refused family is not stated`() {
        assertNull(StatedScent.from("nothing floral", vocabulary).family)
    }

    @Test
    fun `a stated note drops a family the shopper did not write`() {
        val merged = ScentPreferences(family = ScentFamily.WOODY).with(StatedScent(setOf("oud")))

        assertNull(merged.family)
        assertEquals(setOf("oud"), merged.notes)
    }

    @Test
    fun `with no note a model's family is kept and a written one wins`() {
        val inferred = ScentPreferences(family = ScentFamily.GOURMAND)

        assertEquals(ScentFamily.GOURMAND, inferred.with(StatedScent.NONE).family)
        assertEquals(ScentFamily.SPICY, inferred.with(StatedScent(family = ScentFamily.SPICY)).family)
    }
}

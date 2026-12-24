package org.scent.project

import askback.factSheet
import data.schema.NoteType
import org.scent.project.domain.model.ListingKind
import preferences.ListingCandidate
import kotlin.test.Test
import kotlin.test.assertEquals

class FactSheetTest {
    private fun candidate(
        kind: ListingKind = ListingKind.SEALED,
        pyramid: Map<NoteType, List<String>> = emptyMap(),
        nominalSizeMl: Int? = null,
        remainingMl: Int? = null,
    ) = ListingCandidate(
        listingId = 7,
        fragranceId = 1,
        name = "Hidden name",
        brand = "Hidden brand",
        price = 50.0,
        kind = kind,
        notes = pyramid.values.flatten().ifEmpty { listOf("musk") },
        familyOverlap = 0,
        nominalSizeMl = nominalSizeMl,
        remainingMl = remainingMl,
        notePyramid = pyramid,
    )

    @Test
    fun `notes are listed by position with the families they belong to`() {
        val pyramid =
            mapOf(
                NoteType.BASE to listOf("cedar"),
                NoteType.TOP to listOf("bergamot", "lemon"),
                NoteType.MIDDLE to listOf("rose"),
            )

        assertEquals(
            "listingId 7: top notes bergamot, lemon; middle notes rose; base notes cedar; " +
                "families FRESH, WOODY, FLORAL; sealed bottle",
            factSheet(candidate(pyramid = pyramid)),
        )
    }

    @Test
    fun `notes with no stored position are still listed`() {
        assertEquals("listingId 7: notes musk; families none; sealed bottle", factSheet(candidate()))
    }

    @Test
    fun `an opened bottle says how full it is in words`() {
        fun fill(remaining: Int?) =
            factSheet(candidate(ListingKind.OPENED, nominalSizeMl = 100, remainingMl = remaining))
                .substringAfterLast("; ")

        assertEquals("opened bottle, mostly full", fill(75))
        assertEquals("opened bottle, about half full", fill(35))
        assertEquals("opened bottle, running low", fill(34))
        assertEquals("opened bottle", fill(null))
    }

    @Test
    fun `a tester says its fill and a decant does not`() {
        val tester = candidate(ListingKind.TESTER, nominalSizeMl = 100, remainingMl = 90)
        val decant = candidate(ListingKind.DECANT, nominalSizeMl = 10, remainingMl = 10)

        assertEquals("tester bottle, mostly full", factSheet(tester).substringAfterLast("; "))
        assertEquals("decant", factSheet(decant).substringAfterLast("; "))
    }
}

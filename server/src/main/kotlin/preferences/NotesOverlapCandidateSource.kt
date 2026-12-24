package preferences

import data.schema.FragranceNotesTable
import data.schema.FragrancesTable
import data.schema.ListingsTable
import data.schema.NoteType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.scent.project.domain.model.ListingKind
import org.scent.project.domain.util.Result

/**
 * v1 candidate source: SQL filters for budget and bottle size, then a filter and ranking on the
 * fragrance's notes against the asked notes and [ScentFamily]. Notes are read from
 * [FragranceNotesTable] directly because collection DTOs return `notes = emptyList()`.
 *
 * A family and a note both filter: a listing without one of theirs is never returned, so the screen
 * can be short or empty rather than padded with unrelated listings. With both, the note narrows the
 * family, and replaces it (the family then only ranks) when fewer than [MIN_MATCHES] have both.
 */
class NotesOverlapCandidateSource : ListingCandidateSource {
    override suspend fun find(
        preferences: ScentPreferences,
        buyerId: Int,
    ): Result<List<ListingCandidate>> =
        readFromStorage {
            val listings =
                ListingsTable
                    .innerJoin(FragrancesTable)
                    .selectAll()
                    .where { matches(preferences, buyerId) }
                    .toList()

            val notesByFragrance = notesFor(listings.map { it[ListingsTable.fragranceId].value }.distinct())

            listings
                .map { row ->
                    val pyramid = notesByFragrance[row[ListingsTable.fragranceId].value].orEmpty()
                    row.toCandidate(pyramid, overlap(pyramid.values.flatten(), preferences.family))
                }.matching(preferences)
                .sortedWith(
                    compareByDescending<ListingCandidate> { matches(it.notes, preferences.notes) }
                        .thenByDescending { it.familyOverlap }
                        .thenBy { it.price }
                        .thenBy { it.listingId },
                ).take(MAX_CANDIDATES)
        }
}

// TODO(feature/ask-note-prominence): a trace of vanilla in a fresh scent's dry down counts the same as a
//  vanilla-led winter one. FragranceNotesTable.noteType has the position to weigh it by. Safe for now as
//  every match still carries the note.
// Before the cap, so a match is never lost behind cheaper listings without one.
private fun List<ListingCandidate>.matching(preferences: ScentPreferences): List<ListingCandidate> {
    val inFamily = preferences.family?.let { filter { candidate -> candidate.familyOverlap > 0 } }
    if (preferences.notes.isEmpty()) return inFamily ?: this
    val withNote = filter { matches(it.notes, preferences.notes) > 0 }
    val withBoth = inFamily?.let { family -> withNote.filter { it in family } }
    return withBoth?.takeIf { it.size >= MIN_MATCHES } ?: withNote
}

private fun matches(
    preferences: ScentPreferences,
    buyerId: Int,
): Op<Boolean> {
    val withinBudget: Op<Boolean> =
        preferences.maxPrice?.let { ListingsTable.price lessEq it.toBigDecimal() } ?: Op.TRUE
    val rightSize: Op<Boolean> =
        when (preferences.size) {
            SizePreference.DECANT -> ListingsTable.kind eq ListingKind.DECANT.name
            SizePreference.FULL -> ListingsTable.kind neq ListingKind.DECANT.name
            null -> Op.TRUE
        }
    return buyableListingFilter(buyerId) and withinBudget and rightSize
}

private fun notesFor(fragranceIds: List<Int>): Map<Int, Map<NoteType, List<String>>> =
    if (fragranceIds.isEmpty()) {
        emptyMap()
    } else {
        FragranceNotesTable
            .selectAll()
            .where { FragranceNotesTable.fragranceId inList fragranceIds }
            .groupBy { it[FragranceNotesTable.fragranceId].value }
            .mapValues { (_, rows) ->
                rows.groupBy({ it[FragranceNotesTable.noteType] }, { it[FragranceNotesTable.note] })
            }
    }

private fun overlap(
    notes: List<String>,
    family: ScentFamily?,
): Int = matches(notes, family?.notes.orEmpty())

private fun matches(
    notes: List<String>,
    wanted: Set<String>,
): Int = notes.map { it.trim().lowercase() }.toSet().count { it in wanted }

private fun ResultRow.toCandidate(
    pyramid: Map<NoteType, List<String>>,
    familyOverlap: Int,
) = ListingCandidate(
    listingId = this[ListingsTable.id].value,
    fragranceId = this[ListingsTable.fragranceId].value,
    name = this[FragrancesTable.name],
    brand = this[FragrancesTable.brand],
    price = this[ListingsTable.price].toDouble(),
    kind = ListingKind.fromString(this[ListingsTable.kind]),
    notes = pyramid.values.flatten(),
    familyOverlap = familyOverlap,
    nominalSizeMl = this[ListingsTable.nominalSizeMl],
    remainingMl = this[ListingsTable.remainingMl],
    notePyramid = pyramid,
)

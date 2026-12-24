package askback

import data.schema.NoteType
import org.scent.project.domain.model.ListingKind
import preferences.ListingCandidate
import preferences.ScentFamily

private const val MOSTLY_FULL = 0.75
private const val HALF_FULL = 0.35

/**
 * Everything a prompt may say about one listing, from catalogue data only. No name, brand or price, and no
 * numbers but the listing id, so there are no digits for the model to copy into its wording.
 */
fun factSheet(candidate: ListingCandidate): String =
    "listingId ${candidate.listingId}: ${notesOf(candidate)}; families ${familiesOf(candidate)}; ${bottleOf(candidate)}"

private fun notesOf(candidate: ListingCandidate): String =
    NoteType.entries
        .mapNotNull { position ->
            candidate.notePyramid[position]
                ?.takeIf { it.isNotEmpty() }
                ?.let { "${position.name.lowercase()} notes ${it.joinToString(", ")}" }
        }.joinToString("; ")
        .ifEmpty { "notes ${candidate.notes.joinToString(", ")}" }

private fun familiesOf(candidate: ListingCandidate): String {
    val has = candidate.notes.map { it.trim().lowercase() }.toSet()
    return ScentFamily.entries
        .filter { family -> family.notes.any { it in has } }
        .joinToString(", ") { it.name }
        .ifEmpty { "none" }
}

private fun bottleOf(candidate: ListingCandidate): String =
    when (candidate.kind) {
        ListingKind.SEALED -> "sealed bottle"
        ListingKind.DECANT -> "decant"
        ListingKind.OPENED -> "opened bottle${fillOf(candidate)}"
        ListingKind.TESTER -> "tester bottle${fillOf(candidate)}"
    }

private fun fillOf(candidate: ListingCandidate): String {
    val size = candidate.nominalSizeMl?.takeIf { it > 0 } ?: return ""
    val left = candidate.remainingMl ?: return ""
    val share = left.toDouble() / size
    return when {
        share >= MOSTLY_FULL -> ", mostly full"
        share >= HALF_FULL -> ", about half full"
        else -> ", running low"
    }
}

package preferences

import data.schema.NoteType
import org.scent.project.domain.model.ListingKind
import org.scent.project.domain.util.Result

/**
 * A listing that fits what the user asked for. [notes] is every note on the fragrance, not just
 * the matching ones, so a 'why' line can be checked against what the fragrance really has.
 */
data class ListingCandidate(
    val listingId: Int,
    val fragranceId: Int,
    val name: String,
    val brand: String,
    val price: Double,
    val kind: ListingKind,
    val notes: List<String>,
    val familyOverlap: Int,
    val nominalSizeMl: Int? = null,
    val remainingMl: Int? = null,
    val notePyramid: Map<NoteType, List<String>> = emptyMap(),
)

/**
 * Where ask-back candidates come from. v1 is [NotesOverlapCandidateSource]; a semantic-search
 * implementation can replace it with one binding and no change to the agent, routes or UI.
 */
interface ListingCandidateSource {
    /** [buyerId] is who is asking: their own listings are never candidates. */
    suspend fun find(
        preferences: ScentPreferences,
        buyerId: Int,
    ): Result<List<ListingCandidate>>
}

// The results step writes a reason per card inside its time budget; 20 is the largest count the eval
// times (docs/ai-agents.md, "Choosing the model"), so re-run it before raising this.
const val MAX_CANDIDATES = 20

/** Fewer matches than this and the surface says so; a family is also given up to reach it for a note. */
const val MIN_MATCHES = 3

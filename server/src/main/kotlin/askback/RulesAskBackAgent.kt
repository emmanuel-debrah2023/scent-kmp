package askback

import org.scent.project.domain.util.Result
import org.scent.project.domain.util.asRight
import preferences.ListingCandidate
import preferences.PreferenceQuestionPlanner
import preferences.PriceRange
import preferences.ScentPreferences
import preferences.StatedScent
import preferences.with

const val RULES_HEADING = "A few quick questions"

// TODO(fix/text-scaling-app-wide): sentence case now shows as-is on the client; see AskSurfaceBuilder.
const val RULES_BUTTON = "Show picks"
const val GENERIC_WHY = "A good match for what you asked for"
private const val NOTES_PER_LINE = 2

/**
 * The no-AI path and the fallback when the model fails. It extracts nothing from the query itself and
 * asks every question Kotlin could not answer from it, so it can never be wrong about what the user meant.
 */
class RulesAskBackAgent : AskBackAgent {
    override suspend fun ask(
        callerId: Int,
        query: String,
        priceRange: PriceRange?,
        stated: StatedScent,
    ): Result<AskBack> {
        val preferences = ScentPreferences().with(stated)
        return AskBack(
            preferences,
            PreferenceQuestionPlanner.plan(preferences, priceRange),
            RULES_HEADING,
            RULES_BUTTON,
        ).asRight()
    }

    // Wording comes from the fragrance's own notes only, never its name or brand: brands can carry digits.
    override suspend fun explain(
        callerId: Int,
        preferences: ScentPreferences,
        candidates: List<ListingCandidate>,
        question: String?,
    ): Result<Explanation> = Explanation(candidates, candidates.map { WhyLine(it.listingId, whyFor(it)) }).asRight()

    private fun whyFor(candidate: ListingCandidate): String {
        val notes =
            candidate.notes
                .map { it.trim() }
                .filter { note -> note.isNotEmpty() && note.none { it.isDigit() || it == '£' } }
                .take(NOTES_PER_LINE)
        return if (notes.isEmpty()) GENERIC_WHY else "Has ${notes.joinToString(" and ")} notes"
    }
}

package askback

import org.scent.project.domain.util.Result
import org.scent.project.domain.util.asRight
import preferences.Intent
import preferences.ListingCandidate
import preferences.PreferenceQuestionPlanner
import preferences.PriceRange
import preferences.ScentPreferences
import preferences.StatedScent
import preferences.with

/**
 * Canned answers for E2E and local runs: no model, no network, always the same reply. It stands in for
 * the model, so its wording counts as model written and those runs show what a model answer shows.
 */
class FakeAskBackAgent : AskBackAgent {
    override suspend fun ask(
        callerId: Int,
        query: String,
        priceRange: PriceRange?,
        stated: StatedScent,
    ): Result<AskBack> {
        val preferences = ScentPreferences(intent = Intent.GIFT).with(stated)
        return AskBack(
            preferences,
            PreferenceQuestionPlanner.plan(preferences, priceRange),
            "Let's find the right gift",
            "Show gifts",
            WordedBy.MODEL,
        ).asRight()
    }

    override suspend fun explain(
        callerId: Int,
        preferences: ScentPreferences,
        candidates: List<ListingCandidate>,
        question: String?,
    ): Result<Explanation> =
        Explanation(
            candidates,
            candidates.map { WhyLine(it.listingId, "Easy to wear and easy to give", WordedBy.MODEL) },
        ).asRight()
}

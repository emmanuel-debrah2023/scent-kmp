package askback

import kotlinx.serialization.json.JsonElement
import org.scent.project.domain.util.Result
import preferences.ListingCandidate
import preferences.PriceRange
import preferences.QuestionSpec
import preferences.ScentPreferences
import preferences.StatedScent

/**
 * Who wrote the wording, so the surface never says AI wrote something that came from the rules or
 * from Kotlin. [RULES_OVER_LIMIT] is the rules wording given because the daily model limit was reached.
 */
enum class WordedBy { MODEL, RULES, RULES_OVER_LIMIT }

/** What the ask-back surface needs: what we learned from the query, what to ask, and the wording. */
data class AskBack(
    val preferences: ScentPreferences,
    val questions: List<QuestionSpec>,
    val heading: String,
    val buttonLabel: String,
    val wordedBy: WordedBy = WordedBy.RULES,
    val components: JsonElement? = null,
)

/**
 * The results step: the listings to show, in order, and why. [components] is the model's layout for
 * them, null when it was not asked for one.
 */
data class Explanation(
    val shown: List<ListingCandidate>,
    val lines: List<WhyLine>,
    val components: JsonElement? = null,
)

/** One reason a listing fits. [wordedBy] means the same as on [AskBack]. */
data class WhyLine(
    val listingId: Int,
    val text: String,
    val wordedBy: WordedBy = WordedBy.RULES,
)

/**
 * The ask-back agent. Implementations only choose and word; every option, price and listing
 * comes from Kotlin. Failures are values (`AppError.AgentError`), never exceptions. [callerId] is
 * the signed-in user, whose daily model limit a model call counts against. [stated] is what Kotlin read
 * in the query: it is kept whatever the implementation makes of the words.
 */
interface AskBackAgent {
    suspend fun ask(
        callerId: Int,
        query: String,
        priceRange: PriceRange?,
        stated: StatedScent = StatedScent.NONE,
    ): Result<AskBack>

    suspend fun explain(
        callerId: Int,
        preferences: ScentPreferences,
        candidates: List<ListingCandidate>,
        question: String? = null,
    ): Result<Explanation>
}

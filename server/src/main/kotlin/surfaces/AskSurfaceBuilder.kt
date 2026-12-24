package surfaces

import askback.AskBack
import askback.GENERIC_WHY
import askback.WhyLine
import askback.WordedBy
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.scent.project.data.remote.a2ui.A2UI_VERSION
import org.scent.project.data.remote.a2ui.A2uiServerMessage
import org.scent.project.data.remote.a2ui.CreateSurface
import org.scent.project.data.remote.a2ui.DataBinding
import org.scent.project.data.remote.a2ui.UpdateComponents
import org.scent.project.data.remote.a2ui.UpdateDataModel
import org.scent.project.data.remote.a2ui.catalog.A2uiAction
import org.scent.project.data.remote.a2ui.catalog.A2uiEvent
import org.scent.project.data.remote.a2ui.catalog.ColumnVariant
import org.scent.project.data.remote.a2ui.catalog.SCENT_CATALOG_ID
import org.scent.project.data.remote.a2ui.catalog.ScentAction
import org.scent.project.data.remote.a2ui.catalog.ScentComponent
import org.scent.project.data.remote.a2ui.catalog.TextVariant
import org.scent.project.domain.model.ListingKind
import preferences.BudgetQuestion
import preferences.FamilyQuestion
import preferences.Intent
import preferences.ListingCandidate
import preferences.MIN_MATCHES
import preferences.PreferenceQuestionPlanner
import preferences.PriceRange
import preferences.QuestionSpec
import preferences.ScentFamily
import preferences.ScentPreferences
import preferences.SizePreference
import preferences.SizeQuestion
import java.math.BigDecimal
import kotlin.math.roundToInt

private const val EDIT_HEADING = "Change your answers"
private const val NO_MATCH = "Nothing matches yet. Try changing your answers."
private const val QUESTION_CAPTION = "Question written by AI"
private const val REASONS_CAPTION = "Reasons written by AI · prices from Scent"
private const val QUESTION_PAUSED = "AI help is paused for today, so these are our standard questions."
private const val REASONS_PAUSED = "AI help is paused for today, so these reasons come from each fragrance's notes."
private const val CAPTION_ID = "caption"
private const val NOTICE_ID = "notice"
private const val SHORTFALL_ID = "shortfall"
private const val QUESTIONS_ID = "questions"
private const val META_SEPARATOR = " · "
private const val WHOLE_PERCENT = 100.0

/**
 * Builds the ask surface messages. Every fact (options, budget bounds, answers, results, prices) goes
 * in the data model; components carry only Kotlin or agent-written wording and DataBinding paths.
 * Options always come from the Kotlin enums, so nothing the model says can add or change one.
 */
object AskSurfaceBuilder {
    /** First response to POST /ask when something is left to ask: create, data, components. */
    fun initial(
        surfaceId: String,
        askBack: AskBack,
    ): List<A2uiServerMessage> = listOf(create(surfaceId)) + questions(surfaceId, askBack)

    /** The edit_answers response: every question again, answers filled in, on the request's own surface. */
    fun edit(
        surfaceId: String,
        preferences: ScentPreferences,
        priceRange: PriceRange?,
    ): List<A2uiServerMessage> =
        questions(
            surfaceId,
            AskBack(
                preferences,
                PreferenceQuestionPlanner.plan(ScentPreferences(), priceRange),
                EDIT_HEADING,
                buttonFor(preferences.intent),
            ),
            offerNotes = preferences.notes.isNotEmpty(),
        )

    /** Results for [preferences]; [create] is true only when POST /ask skips the questions entirely. */
    fun results(
        surfaceId: String,
        create: Boolean,
        preferences: ScentPreferences,
        candidates: List<ListingCandidate>,
        whyLines: List<WhyLine>,
    ): List<A2uiServerMessage> {
        val whyByListing = whyLines.associate { it.listingId to it.text }
        val data =
            buildJsonObject {
                put("answers", answers(preferences, preferences.maxPrice))
                put("summary", JsonArray(summary(preferences).map(::JsonPrimitive)))
                put(
                    "results",
                    JsonArray(
                        candidates.map {
                            buildJsonObject {
                                put("listingId", it.listingId)
                                put("name", it.name)
                                put("brand", it.brand)
                                put("price", formatPrice(it.price))
                                put("meta", meta(it))
                                put("why", whyByListing[it.listingId] ?: GENERIC_WHY)
                            }
                        },
                    ),
                )
            }
        val cards = candidates.mapIndexed { index, candidate -> card(index, candidate) }
        val body = if (cards.isEmpty()) listOf(ScentComponent.Text("empty", noMatch(preferences))) else cards
        val reasonsBy =
            when {
                cards.isEmpty() -> WordedBy.RULES
                whyLines.any { it.wordedBy == WordedBy.MODEL } -> WordedBy.MODEL
                whyLines.any { it.wordedBy == WordedBy.RULES_OVER_LIMIT } -> WordedBy.RULES_OVER_LIMIT
                else -> WordedBy.RULES
            }
        val caption = labelFor(reasonsBy, REASONS_CAPTION, REASONS_PAUSED)
        val top = caption + shortfall(preferences, cards.size)
        val components =
            listOf(ScentComponent.Column("root", listOf("summary") + (top + body).mapNotNull { it.id })) +
                ScentComponent.PreferenceSummary(
                    "summary",
                    DataBinding(AskPaths.SUMMARY),
                    submit(ScentAction.EDIT_ANSWERS),
                ) +
                top +
                body
        val head = if (create) listOf(create(surfaceId)) else emptyList()
        return head + listOf(dataModel(surfaceId, data), components(surfaceId, components))
    }

    private fun questions(
        surfaceId: String,
        askBack: AskBack,
        offerNotes: Boolean = false,
    ): List<A2uiServerMessage> {
        val preferences = askBack.preferences
        val questions = askBack.questions
        val bounds =
            questions
                .filterIsInstance<BudgetQuestion>()
                .firstOrNull()
                ?.range
                ?.budgetBounds()
        val data =
            buildJsonObject {
                put("answers", answers(preferences, preferences.maxPrice ?: bounds?.max?.toDouble()))
                put(
                    "options",
                    buildJsonObject {
                        if (offerNotes) put("notes", noteOptions(preferences.notes))
                        questions.filterIsInstance<FamilyQuestion>().firstOrNull()?.let { q ->
                            put("family", options(q.options.map { it.name to it.label() }))
                        }
                        questions.filterIsInstance<SizeQuestion>().firstOrNull()?.let { q ->
                            put("size", options(q.options.map { it.name to it.label() }))
                        }
                    },
                )
                bounds?.let {
                    put(
                        "budget",
                        buildJsonObject {
                            put("min", it.min)
                            put("max", it.max)
                            put("step", BUDGET_STEP)
                        },
                    )
                }
            }
        val inputs = listOfNotNull(notesInput.takeIf { offerNotes }) + questions.map { input(it) }
        val caption = labelFor(askBack.wordedBy, QUESTION_CAPTION, QUESTION_PAUSED)
        val components =
            listOf(
                ScentComponent.Column(
                    "root",
                    caption.mapNotNull { it.id } + listOf("heading", QUESTIONS_ID, "submit"),
                ),
            ) +
                caption +
                ScentComponent.Text("heading", askBack.heading, TextVariant.HEADING) +
                ScentComponent.Column(QUESTIONS_ID, inputs.mapNotNull { it.id }, ColumnVariant.RAISED) +
                inputs +
                ScentComponent.Button("submit", askBack.buttonLabel, submit(ScentAction.ANSWER_QUESTIONS))
        return listOf(dataModel(surfaceId, data), components(surfaceId, components))
    }

    // The AI caption only for wording a model really wrote; the rules and fixed headings never say AI
    // wrote them. The paused notice is body text, because the client draws every caption with the AI
    // sparkle and no model wrote this.
    private fun labelFor(
        wordedBy: WordedBy,
        aiCaption: String,
        pausedNotice: String,
    ): List<ScentComponent> =
        when (wordedBy) {
            WordedBy.MODEL -> listOf(ScentComponent.Text(CAPTION_ID, aiCaption, TextVariant.CAPTION))
            WordedBy.RULES_OVER_LIMIT -> listOf(ScentComponent.Text(NOTICE_ID, pausedNotice, TextVariant.BODY))
            WordedBy.RULES -> emptyList()
        }

    private val notesInput =
        ScentComponent.ChoicePicker(
            "notes",
            "Must have",
            DataBinding(AskPaths.NOTES_OPTIONS),
            DataBinding(AskPaths.NOTES),
        )

    private fun noteOptions(notes: Set<String>) =
        options(listOf(noteAnswer(notes) to noteLabels(notes).joinToString(" or "), ANY_NOTE to "Anything"))

    private fun noteAnswer(notes: Set<String>) = notes.sorted().joinToString(NOTE_SEPARATOR)

    private fun noteLabels(notes: Set<String>) = notes.sorted().map { note -> note.replaceFirstChar { it.uppercase() } }

    // What the shortlist was filtered on: the notes when there are any, otherwise the family.
    private fun filteredOn(preferences: ScentPreferences): String? =
        noteLabels(preferences.notes).joinToString(" or ").ifEmpty { preferences.family?.label() }

    private fun noMatch(preferences: ScentPreferences): String {
        val asked = filteredOn(preferences) ?: return NO_MATCH
        return "Nothing with $asked matches yet. Try changing your answers."
    }

    // Says why the list is short, so it is never padded with listings that lack what was asked for.
    private fun shortfall(
        preferences: ScentPreferences,
        found: Int,
    ): List<ScentComponent> {
        val asked = filteredOn(preferences)
        if (asked == null || found == 0 || found >= MIN_MATCHES) return emptyList()
        // No count: facts stay out of component text.
        val text = "Only a few listings match $asked, so this list is short."
        return listOf(ScentComponent.Text(SHORTFALL_ID, text, TextVariant.BODY))
    }

    private fun input(question: QuestionSpec): ScentComponent =
        when (question) {
            is FamilyQuestion ->
                ScentComponent.ChoicePicker(
                    "family",
                    "Scent family",
                    DataBinding(AskPaths.FAMILY_OPTIONS),
                    DataBinding(AskPaths.FAMILY),
                )
            is SizeQuestion ->
                ScentComponent.ChoicePicker(
                    "size",
                    "Bottle size",
                    DataBinding(AskPaths.SIZE_OPTIONS),
                    DataBinding(AskPaths.SIZE),
                )
            is BudgetQuestion ->
                ScentComponent.RangeSlider(
                    "budget",
                    "Budget",
                    DataBinding(AskPaths.BUDGET_MIN),
                    DataBinding(AskPaths.BUDGET_MAX),
                    DataBinding(AskPaths.BUDGET_STEP),
                    DataBinding(AskPaths.BUDGET),
                )
        }

    private fun card(
        index: Int,
        candidate: ListingCandidate,
    ) = ScentComponent.RecommendationCard(
        "card_${candidate.listingId}",
        DataBinding("${AskPaths.RESULTS}/$index/name"),
        DataBinding("${AskPaths.RESULTS}/$index/price"),
        DataBinding("${AskPaths.RESULTS}/$index/why"),
        A2uiAction(
            A2uiEvent(
                ScentAction.OPEN_LISTING.wireName,
                mapOf("listingId" to DataBinding("${AskPaths.RESULTS}/$index/listingId")),
            ),
        ),
        DataBinding("${AskPaths.RESULTS}/$index/meta"),
    )

    private fun meta(candidate: ListingCandidate): String =
        listOfNotNull(
            candidate.kind.label(),
            fillLevel(candidate),
            candidate.nominalSizeMl?.let { "$it ml" },
            candidate.brand,
        ).joinToString(META_SEPARATOR)

    // Sealed bottles and decants are full by definition, so only an opened bottle or a tester says how full.
    private fun fillLevel(candidate: ListingCandidate): String? {
        val remaining = candidate.remainingMl
        val nominal = candidate.nominalSizeMl?.takeIf { it > 0 }
        val varies = candidate.kind == ListingKind.OPENED || candidate.kind == ListingKind.TESTER
        return if (varies && remaining != null && nominal != null) {
            "${(remaining * WHOLE_PERCENT / nominal).roundToInt()}% full"
        } else {
            null
        }
    }

    private fun submit(action: ScentAction) =
        A2uiAction(
            A2uiEvent(
                action.wireName,
                mapOf(
                    "intent" to DataBinding(AskPaths.INTENT),
                    "family" to DataBinding(AskPaths.FAMILY),
                    "budget" to DataBinding(AskPaths.BUDGET),
                    "size" to DataBinding(AskPaths.SIZE),
                    "notes" to DataBinding(AskPaths.NOTES),
                ),
            ),
        )

    // Every answer key is always present (null when unknown) so each bound path resolves.
    private fun answers(
        preferences: ScentPreferences,
        budget: Double?,
    ): JsonObject =
        buildJsonObject {
            put("intent", preferences.intent?.name?.let(::JsonPrimitive) ?: JsonNull)
            put("family", preferences.family?.name?.let(::JsonPrimitive) ?: JsonNull)
            put("budget", budget?.let { JsonPrimitive(it) } ?: JsonNull)
            put("size", preferences.size?.name?.let(::JsonPrimitive) ?: JsonNull)
            val notes = noteAnswer(preferences.notes).ifEmpty { null }
            put("notes", notes?.let(::JsonPrimitive) ?: JsonNull)
        }

    private fun options(pairs: List<Pair<String, String>>): JsonElement =
        JsonArray(
            pairs.map { (value, label) ->
                buildJsonObject {
                    put("value", value)
                    put("label", label)
                }
            },
        )

    private fun summary(preferences: ScentPreferences): List<String> =
        noteLabels(preferences.notes) +
            listOfNotNull(
                preferences.family?.label(),
                preferences.maxPrice?.let { "up to ${formatPrice(it)}" },
                preferences.size?.label(),
            )

    // TODO(fix/text-scaling-app-wide): button labels are title case since
    // fix/ios-dynamic-type-auth-wrap (design.md Button Labels) and the client no longer uppercases them,
    // so these show as sentence case. Same strings in RULES_BUTTON, FakeAskBackAgent and the AskBackPrompts
    // schema; update server tests and the shared/contracts fixtures with them.
    private fun buttonFor(intent: Intent?) = if (intent == Intent.GIFT) "Show gifts" else "Show picks"

    private fun create(surfaceId: String) =
        A2uiServerMessage(A2UI_VERSION, createSurface = CreateSurface(surfaceId, SCENT_CATALOG_ID))

    private fun dataModel(
        surfaceId: String,
        value: JsonObject,
    ) = A2uiServerMessage(A2UI_VERSION, updateDataModel = UpdateDataModel(surfaceId, "/", value))

    private fun components(
        surfaceId: String,
        components: List<ScentComponent>,
    ) = A2uiServerMessage(A2UI_VERSION, updateComponents = UpdateComponents(surfaceId, components))

    internal fun formatPrice(price: Double): String {
        val amount = BigDecimal.valueOf(price)
        val shown =
            if (amount.stripTrailingZeros().scale() <=
                0
            ) {
                amount.setScale(0)
            } else {
                amount.setScale(2, java.math.RoundingMode.HALF_UP)
            }
        return "£${shown.toPlainString()}"
    }

    private fun ScentFamily.label() = name.lowercase().replaceFirstChar { it.uppercase() }

    private fun ListingKind.label() = name.lowercase().replaceFirstChar { it.uppercase() }

    private fun SizePreference.label() = if (this == SizePreference.FULL) "Full bottle" else "Decant"
}

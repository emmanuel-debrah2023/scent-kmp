package surfaces

import askback.withoutPersonalDetails
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import org.scent.project.domain.error.AppError
import org.scent.project.domain.util.Result
import org.scent.project.domain.util.asLeft
import org.scent.project.domain.util.asRight
import preferences.Intent
import preferences.PriceRange
import preferences.ScentFamily
import preferences.ScentPreferences
import preferences.SizePreference
import preferences.StatedScent

/** The data paths an ask surface reads and writes. Builder, button context and parser share them. */
object AskPaths {
    const val INTENT = "/answers/intent"
    const val FAMILY = "/answers/family"
    const val BUDGET = "/answers/budget"
    const val SIZE = "/answers/size"
    const val NOTES = "/answers/notes"
    const val NOTES_OPTIONS = "/options/notes"
    const val FAMILY_OPTIONS = "/options/family"
    const val SIZE_OPTIONS = "/options/size"
    const val BUDGET_MIN = "/budget/min"
    const val BUDGET_MAX = "/budget/max"
    const val BUDGET_STEP = "/budget/step"
    const val SUMMARY = "/summary"
    const val RESULTS = "/results"
    const val QUESTION = "/question"
}

/** The longest question accepted, from the shopper or carried back by their screen. */
const val MAX_QUERY_LENGTH = 500

/** The "must have" answer that drops the asked notes. */
const val ANY_NOTE = "ANY"

/** How several asked notes travel as one answer. */
const val NOTE_SEPARATOR = ","

/**
 * Reads the answers a client echoes back in an action's context. The client is untrusted: every value
 * must be a known enum name, a known note or a sane number, anything else is rejected, and unknown keys are ignored
 * (never echoed). A budget above the slider's live maximum ([budgetBounds]) is clamped, because the
 * price range can move between the two calls; one below the minimum is kept and honestly returns nothing.
 */
object AnswerContext {
    fun parse(
        context: JsonObject?,
        priceRange: PriceRange?,
        vocabulary: Set<String> = emptySet(),
    ): Result<ScentPreferences> {
        val values = context ?: JsonObject(emptyMap())
        return enumField<Intent>(values, "intent").flatMap { intent ->
            enumField<ScentFamily>(values, "family").flatMap { family ->
                enumField<SizePreference>(values, "size").flatMap { size ->
                    budgetField(values, priceRange).flatMap { budget ->
                        notesField(values, vocabulary).map { notes ->
                            ScentPreferences(intent, family, budget, size, notes)
                        }
                    }
                }
            }
        }
    }

    /**
     * The shopper's question, carried back by a composed screen. It is the client's to change, so its
     * length is checked and it is cleaned again. Null when the screen carried none.
     */
    fun question(context: JsonObject?): Result<String?> {
        val raw = context?.get("question")
        if (raw == null || raw is JsonNull) return null.asRight()
        val text = (raw as? JsonPrimitive)?.takeIf { it.isString }?.content
        return if (text == null || text.length > MAX_QUERY_LENGTH) {
            invalid("question")
        } else {
            text.withoutPersonalDetails().ifEmpty { null }.asRight()
        }
    }

    private inline fun <reified E : Enum<E>> enumField(
        values: JsonObject,
        field: String,
    ): Result<E?> {
        val raw = values[field]
        if (raw == null || raw is JsonNull) return null.asRight()
        val match =
            (raw as? JsonPrimitive)?.takeIf { it.isString }?.let { text ->
                enumValues<E>().firstOrNull {
                    it.name ==
                        text.content
                }
            }
        return match?.asRight() ?: invalid(field)
    }

    private fun notesField(
        values: JsonObject,
        vocabulary: Set<String>,
    ): Result<Set<String>> {
        val raw = values["notes"]
        if (raw == null || raw is JsonNull) return emptySet<String>().asRight()
        val text = (raw as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return invalid("notes")
        if (text == ANY_NOTE) return emptySet<String>().asRight()
        val notes = text.split(NOTE_SEPARATOR).toSet()
        return if (StatedScent.knownNotes(vocabulary).containsAll(notes)) notes.asRight() else invalid("notes")
    }

    private fun budgetField(
        values: JsonObject,
        priceRange: PriceRange?,
    ): Result<Double?> {
        val raw = values["budget"]
        if (raw == null || raw is JsonNull) return null.asRight()
        val number = (raw as? JsonPrimitive)?.takeUnless { it.isString }?.doubleOrNull
        if (number == null || !number.isFinite() || number <= 0.0) return invalid("budget")
        val ceiling = priceRange?.budgetBounds()?.max?.toDouble()
        return (if (ceiling != null) minOf(number, ceiling) else number).asRight()
    }

    private fun invalid(field: String): Result<Nothing> = AppError.ValidationError.InvalidInput(field).asLeft()
}

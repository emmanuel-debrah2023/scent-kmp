package preferences

internal val familyWords =
    mapOf(
        "fresh" to ScentFamily.FRESH,
        "woody" to ScentFamily.WOODY,
        "woods" to ScentFamily.WOODY,
        "spicy" to ScentFamily.SPICY,
        "floral" to ScentFamily.FLORAL,
        "gourmand" to ScentFamily.GOURMAND,
    )

// What shoppers write for a note that is stored under another name.
internal val noteAliases =
    mapOf(
        "agarwood" to "oud",
        "aoud" to "oud",
        "oudh" to "oud",
        "tonka" to "tonka bean",
        "pepper" to "black pepper",
        "marine" to "marine notes",
    )

// Phrases that contain a note's name and mean something else.
private val notNotes = listOf("mint condition", "rose gold")
private val refusals =
    setOf(
        "no",
        "not",
        "nothing",
        "without",
        "never",
        "avoid",
        "hate",
        "hates",
        "dislike",
        "dislikes",
        "except",
        "don't",
        "doesn't",
        "isn't",
        "can't",
        "cannot",
        "dont",
        "doesnt",
        "isnt",
        "cant",
    )

// Praise that reads like a refusal.
private val notRefusals = listOf("can't get enough of", "cant get enough of")

// What may sit between two names in one list: "no oud, rose or vanilla".
private val listJoin = Regex("\\s*[,/]?\\s*(or|nor|and)?\\s*")
private val clauseEnd = Regex("[,.;:!?]| but ")
private val spaces = Regex("\\s+")

// How far back in its clause a refusal still reaches: "not a fan of rose".
private const val REFUSAL_REACH = 4

// TODO(feature/ask-excluded-notes): a refused note ("no oud") is only ignored here, not excluded from the
//  shortlist, so it can still be picked. Safe while the surface never claims to leave it out.

/** What the shopper's own words name: notes, and a scent family if they wrote one. */
data class StatedScent(
    val notes: Set<String> = emptySet(),
    val family: ScentFamily? = null,
) {
    companion object {
        val NONE = StatedScent()

        /** Every note a shopper can ask for: the stored [vocabulary] plus what the families and aliases name. */
        fun knownNotes(vocabulary: Set<String>): Set<String> =
            vocabulary + ScentFamily.entries.flatMap { it.notes } + noteAliases.values

        /** Reads [query] word by word, longest name first. A name the shopper refuses is left out. */
        fun from(
            query: String,
            vocabulary: Set<String>,
        ): StatedScent {
            var text = query.lowercase().replace('\u2019', '\'').replace("anything but", "except")
            (notNotes + notRefusals).forEach { text = text.replace(it, " ".repeat(it.length)) }
            val terms = knownNotes(vocabulary) + noteAliases.keys + familyWords.keys
            val found = stated(text, terms)
            return StatedScent(
                notes = found.filterNot { it in familyWords }.map { noteAliases[it] ?: it }.toSet(),
                family = found.firstNotNullOfOrNull { familyWords[it] },
            )
        }

        // Names found longest first, then walked in the order written so a refusal carries along a list.
        private fun stated(
            text: String,
            terms: Set<String>,
        ): List<String> {
            var remaining = text
            val mentions = mutableListOf<Pair<IntRange, String>>()
            terms.sortedByDescending { it.length }.forEach { term ->
                val pattern = Regex("(?<![a-z])${Regex.escape(term)}(?:e?s)?(?![a-z])")
                mentions += pattern.findAll(remaining).map { it.range to term }
                remaining = pattern.replace(remaining) { " ".repeat(it.value.length) }
            }
            var refusedUntil: Int? = null
            return mentions.sortedBy { it.first.first }.mapNotNull { (range, term) ->
                val inRefusedList =
                    refusedUntil?.let { listJoin.matches(text.substring(it, range.first)) } == true
                val refused = inRefusedList || text.refusedAt(range.first)
                refusedUntil = (range.last + 1).takeIf { refused }
                term.takeUnless { refused }
            }
        }

        private fun String.refusedAt(index: Int): Boolean =
            take(index)
                .split(clauseEnd)
                .last()
                .split(spaces)
                .filter { it.isNotEmpty() }
                .takeLast(REFUSAL_REACH)
                .any { it in refusals }
    }
}

/**
 * These preferences with what the shopper wrote laid over them. A written family wins. A written note
 * drops a family the shopper did not write, so "I like oud" is never shown back as "Woody".
 */
fun ScentPreferences.with(stated: StatedScent): ScentPreferences =
    copy(
        family = stated.family ?: family.takeIf { stated.notes.isEmpty() },
        notes = stated.notes,
    )

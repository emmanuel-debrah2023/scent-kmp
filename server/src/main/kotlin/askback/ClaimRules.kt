package askback

import preferences.ScentFamily
import preferences.familyWords

/** A claim model wording makes that the listing's data does not support. [word] is ours, never the model's. */
data class Claim(
    val type: String,
    val word: String,
) {
    val label get() = "$type: $word"
}

// TODO(feature/fragrance-strength-metric): strength words are refused outright because no fragrance stores a
//  strength. Once one does, allow the words it supports here and put it on the fact sheet.

/**
 * The one place for the words model wording may not use. Scent stores nothing about how strong a
 * fragrance is, how long it lasts or how popular it is, so none of those can be claimed. A family word
 * is a claim only when the listing has no note in that family.
 */
object ClaimRules {
    private val strength =
        listOf(
            "light",
            "soft",
            "subtle",
            "gentle",
            "quiet",
            "understated",
            "airy",
            "low-key",
            "close to the skin",
            "delicate",
            "strong",
            "bold",
            "powerful",
            "intense",
            "heavy",
            "potent",
            "overpowering",
            "lighter",
            "lightly",
            "softer",
            "softly",
            "subtly",
            "gently",
            "stronger",
            "strongly",
            "bolder",
            "boldly",
        )
    private val wearTime =
        listOf(
            "long-lasting",
            "lasting",
            "lasts",
            "lingering",
            "lingers",
            "all day",
            "longevity",
            "projection",
            "sillage",
        )
    private val popularity =
        listOf(
            "well-liked",
            "popular",
            "best-selling",
            "bestseller",
            "crowd-pleaser",
            "crowd-pleasing",
            "loved",
            "classic",
            "most people",
        )

    private val banned =
        listOf("strength" to strength, "wear time" to wearTime, "popularity" to popularity)
            .flatMap { (type, words) -> words.map { Claim(type, it) to wholeWord(it) } }

    /** Every banned claim in [text]. */
    fun allBannedIn(text: String): List<Claim> =
        banned.filter { (_, word) -> word.containsMatchIn(text) }.map { it.first }

    /** The first banned claim in [text], for wording that speaks for the whole screen. */
    fun bannedIn(text: String): Claim? = allBannedIn(text).firstOrNull()

    /**
     * The first unsupported claim in one listing's reason. Its own [name], [brand] and [notes] are blanked
     * first, so "Light Blue" or a "soft musk" note is not read as a claim.
     */
    fun claimIn(
        text: String,
        notes: List<String>,
        name: String,
        brand: String,
    ): Claim? {
        val own = (notes + name + brand).map { it.trim() }.filter { it.isNotEmpty() }.sortedByDescending { it.length }
        val rest = own.fold(text) { left, term -> wholeWord(term).replace(left, " ") }
        return bannedIn(rest) ?: unsupportedFamily(rest, notes)
    }

    private fun unsupportedFamily(
        text: String,
        notes: List<String>,
    ): Claim? {
        val has = notes.map { it.trim().lowercase() }.toSet()

        fun supported(family: ScentFamily) = family.notes.any { it in has }
        return familyWords.entries
            .firstOrNull { (word, family) -> !supported(family) && wholeWord(word).containsMatchIn(text) }
            ?.let { Claim("family", it.key) }
    }

    private fun wholeWord(word: String) =
        Regex("(?<![\\p{L}-])${Regex.escape(word)}(?![\\p{L}-])", RegexOption.IGNORE_CASE)
}

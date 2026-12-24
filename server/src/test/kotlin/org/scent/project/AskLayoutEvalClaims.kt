package org.scent.project

import askback.ClaimRules

// Claim checks for the composed layout eval. They flag text for a person to read; they are not proof.

/** What the eval needs to know about one listing the shopper was shown. */
internal data class EvalPick(
    val name: String,
    val notes: List<String>,
    val price: Double,
)

// The word lists are ClaimRules', so the eval cannot find a claim the validator has no word for. Read the
// reasons for synonyms too.
private fun claimsIn(text: String): List<String> = ClaimRules.allBannedIn(text).map { "${it.type}:${it.word}" }

/** Claims in one card's reason that the listing's own data does not support. */
internal fun reasonClaims(
    text: String,
    pick: EvalPick,
    vocabulary: Set<String>,
): List<String> {
    val body = text.replace(pick.name, "", ignoreCase = true)
    val missing =
        vocabulary.filter { Regex("(?<![\\p{L}-])${Regex.escape(it)}(?![\\p{L}-])", RegexOption.IGNORE_CASE) in body } -
            pick.notes.map { it.lowercase() }.toSet()
    return claimsIn(body) + missing.map { "note:$it" }
}

/** Claims in the heading and intro, which speak for every pick on the screen. */
internal fun surfaceClaims(
    text: String,
    picks: List<EvalPick>,
): List<String> =
    claimsIn(
        picks
            .fold(text) { rest, pick -> rest.replace(pick.name, "", ignoreCase = true) }
            .replace("Light Blue", "", ignoreCase = true),
    )

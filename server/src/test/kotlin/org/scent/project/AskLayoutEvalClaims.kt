package org.scent.project

// Word lists for the composed layout eval. They flag text for a person to read; they are not proof.

/** What the eval needs to know about one listing the shopper was shown. */
internal data class EvalPick(
    val name: String,
    val notes: List<String>,
    val price: Double,
)

// Scent holds no strength data, so these are hand labels for the dev-seed catalogue. Edit to taste.
internal val strongSeedFragrances = setOf("Oud Wood", "Black Orchid", "Baccarat Rouge 540", "Sauvage")

private val intensityWords =
    listOf("light", "soft", "subtle", "gentle", "quiet", "understated", "airy", "low-key", "close to the skin")

// Nothing Scent stores says how popular a fragrance is or how it wears.
private val popularityWords =
    listOf("well-liked", "popular", "best-selling", "bestseller", "crowd-pleaser", "crowd-pleasing", "loved", "classic")
private val performanceWords = listOf("long-lasting", "lasting", "lingering", "all day", "projection")

private fun said(
    text: String,
    words: Collection<String>,
): List<String> =
    words.filter {
        Regex(
            "(?<![\\p{L}-])${Regex.escape(it)}(?![\\p{L}-])",
            RegexOption.IGNORE_CASE,
        ).containsMatchIn(text)
    }

private fun unsupported(text: String): List<String> =
    said(text, popularityWords).map { "popularity:$it" } + said(text, performanceWords).map { "performance:$it" }

/** Claims in one card's reason that the listing's own data does not support. */
internal fun reasonClaims(
    text: String,
    pick: EvalPick,
    vocabulary: Set<String>,
): List<String> {
    val body = text.replace(pick.name, "", ignoreCase = true)
    val intensity = if (pick.name in strongSeedFragrances) said(body, intensityWords) else emptyList()
    val missing = said(body, vocabulary) - pick.notes.map { it.lowercase() }.toSet()
    return intensity.map { "intensity:$it" } + unsupported(body) + missing.map { "note:$it" }
}

/** Claims in the heading and intro, which speak for every pick on the screen. */
internal fun surfaceClaims(
    text: String,
    picks: List<EvalPick>,
): List<String> {
    val body =
        picks
            .fold(text) { rest, pick -> rest.replace(pick.name, "", ignoreCase = true) }
            .replace("Light Blue", "", ignoreCase = true)
    val anyStrong = picks.any { it.name in strongSeedFragrances }
    val intensity = if (anyStrong) said(body, intensityWords) else emptyList()
    return intensity.map { "intensity:$it" } + unsupported(body)
}

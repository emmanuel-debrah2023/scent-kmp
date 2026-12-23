package org.scent.project

/**
 * One prompt of the composed layout eval. [expected] says which listings should be picked, null when
 * the prompt names nothing checkable. [everyPick] means a pick that misses it is wrong, not merely weak.
 */
internal data class LayoutCase(
    val query: String,
    val expected: ((EvalPick) -> Boolean)? = null,
    val everyPick: Boolean = false,
)

private fun anyNote(vararg notes: String): (EvalPick) -> Boolean = { pick -> pick.notes.any { it in notes } }

private val lightOrFresh: (EvalPick) -> Boolean = { it.name in setOf("Light Blue", "Bleu de Chanel") }
private val fresh = anyNote("lemon", "grapefruit", "mint", "marine notes", "green apple", "bergamot")
private val woody = anyNote("sandalwood", "cedar", "vetiver", "oakmoss", "oud", "amberwood", "patchouli")
private val floral = anyNote("rose", "jasmine", "iris", "violet", "orange blossom", "ylang-ylang")
private val gourmand = anyNote("vanilla", "chocolate", "caramel", "honey", "tonka bean")
private val spicy = anyNote("black pepper", "cardamom", "cinnamon", "clove", "ginger", "nutmeg", "saffron")

internal val expectations: Map<String, (EvalPick) -> Boolean> =
    mapOf(
        "something fresh for summer" to fresh,
        "a birthday present for my mum, she loves roses" to anyNote("rose"),
        "I want a woody scent for myself under £120" to woody,
        "something warm and sweet for winter" to gourmand,
        "present for my sister, floral, up to £100" to floral,
        "spicy fragrance for me, budget £90" to spicy,
        "a clean citrusy daily scent" to anyNote("lemon", "grapefruit", "bergamot"),
        "gift for my boss, nothing too strong, £50" to lightOrFresh,
        "something with vanilla and caramel for me" to anyNote("vanilla", "caramel"),
        "woody gift for a colleague" to woody,
        "treat myself, I like oud" to anyNote("oud"),
        "smell like the beach" to anyNote("marine notes"),
    )

// Beyond the ask-back agent's own prompts, which the ticket asks this eval to share.
private val layoutOnlyCases =
    listOf(
        LayoutCase("Gift for my boss, nothing too strong", lightOrFresh),
        LayoutCase("something for the office, nothing overpowering", lightOrFresh),
        LayoutCase("a scent to wear to work every day", lightOrFresh),
        LayoutCase("I love sandalwood", anyNote("sandalwood")),
    )

internal val layoutEvalCases: List<LayoutCase> =
    askEvalQueries.map { query ->
        LayoutCase(query, expectations[query], everyPick = query == "treat myself, I like oud")
    } + layoutOnlyCases

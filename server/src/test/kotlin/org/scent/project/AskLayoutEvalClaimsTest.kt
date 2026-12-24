package org.scent.project

import kotlin.test.Test
import kotlin.test.assertEquals

class AskLayoutEvalClaimsTest {
    private val notes = setOf("lemon", "oud", "rose")

    private fun pick(
        name: String,
        vararg has: String,
    ) = EvalPick(name, has.toList(), price = 50.0)

    @Test
    fun `every expectation still names an eval prompt`() {
        assertEquals(emptySet(), expectations.keys - askEvalQueries.toSet())
    }

    @Test
    fun `a strength word is flagged on any listing`() {
        val claims = reasonClaims("Soft and understated.", pick("Light Blue", "lemon"), notes)

        assertEquals(listOf("strength:soft", "strength:understated"), claims)
    }

    @Test
    fun `popularity and performance claims are flagged`() {
        val claims = reasonClaims("A well-liked, long-lasting pick.", pick("Light Blue"), notes)

        assertEquals(listOf("wear time:long-lasting", "popularity:well-liked"), claims)
    }

    @Test
    fun `a note the listing does not have is flagged by whole word only`() {
        val claims = reasonClaims("Oud and lemon, not primrose.", pick("Light Blue", "lemon"), notes)

        assertEquals(listOf("note:oud"), claims)
    }

    @Test
    fun `the product name Light Blue is not read as a claim that it is light`() {
        assertEquals(emptyList(), surfaceClaims("Try Light Blue.", listOf(pick("Oud Wood", "oud"))))
    }

    @Test
    fun `a screen heading that calls the picks soft is flagged whatever the picks`() {
        val picks = listOf(pick("Light Blue", "lemon"), pick("Black Orchid"))

        assertEquals(listOf("strength:soft"), surfaceClaims("Soft scents.", picks))
    }
}

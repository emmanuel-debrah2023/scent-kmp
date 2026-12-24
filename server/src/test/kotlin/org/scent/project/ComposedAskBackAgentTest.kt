package org.scent.project

import agent.AgentLlm
import agent.AgentProvider
import askback.Explanation
import askback.KoogAskBackAgent
import askback.LayoutMode
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonNull
import org.scent.project.domain.error.AppError
import org.scent.project.domain.model.ListingKind
import org.scent.project.domain.util.Result
import org.scent.project.domain.util.asRight
import preferences.Intent
import preferences.ListingCandidate
import preferences.NoteVocabulary
import preferences.PriceRange
import preferences.ScentFamily
import preferences.ScentPreferences
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ComposedAskBackAgentTest {
    private val range = PriceRange(20.0, 200.0)
    private val preferences = ScentPreferences(Intent.GIFT, ScentFamily.WOODY, null, null)
    private val shortlist =
        (1..6).map {
            ListingCandidate(
                it,
                it,
                "Hidden name",
                "Hidden brand",
                50.0,
                ListingKind.SEALED,
                listOf("cedar"),
                0,
            )
        }

    private fun agent(
        client: ScriptedLLMClient,
        mode: LayoutMode = LayoutMode.AGENT_COMPOSED,
    ) = KoogAskBackAgent(
        AgentLlm.Configured(AgentProvider.OPENROUTER, client),
        "test/model:free",
        NoteVocabulary { setOf("cedar", "rose").asRight() },
        FakeAskQuota(),
        layoutMode = mode,
    )

    private fun replies(vararg texts: String) = ScriptedLLMClient(texts.map { Step.Reply(it) })

    private fun picks(
        vararg ids: Int,
        components: String = """[{"component":"Column","id":"root"}]""",
    ): String {
        val lines = ids.joinToString(",") { """{"listingId":$it,"text":"Warm cedar"}""" }
        return """{"picks":[$lines],"components":$components}"""
    }

    private fun ScriptedLLMClient.sent(call: Int = 0) = prompts[call].messages.joinToString("\n") { it.textContent() }

    private val askReply =
        """{"intent":"GIFT","questions":["FAMILY"],"heading":"One question","buttonLabel":"Show gifts",""" +
            """"components":[{"component":"Column","id":"root"}]}"""

    private fun Result<Explanation>.shownIds() = getOrNull()?.shown?.map { it.listingId }

    @Test
    fun `the composed question reply carries the model's components`() =
        runTest {
            val result = agent(replies(askReply)).ask(TEST_CALLER_ID, "a gift", range).getOrNull()

            assertNotNull(result?.components)
        }

    @Test
    fun `a composed reply without components is still accepted`() =
        runTest {
            val reply = """{"questions":["FAMILY"],"heading":"One question","buttonLabel":"Show picks"}"""

            val result = agent(replies(reply)).ask(TEST_CALLER_ID, "a gift", range).getOrNull()

            assertEquals(JsonNull, result?.components)
        }

    @Test
    fun `the planner mode asks for no layout and carries none`() =
        runTest {
            val client = replies(askReply)

            val result = agent(client, LayoutMode.PLANNER).ask(TEST_CALLER_ID, "a gift", range).getOrNull()

            assertNull(result?.components)
            assertFalse("components" in client.sent())
        }

    @Test
    fun `personal details never reach the first prompt in either mode`() =
        runTest {
            LayoutMode.entries.forEach { mode ->
                val client = replies(askReply)

                agent(client, mode).ask(TEST_CALLER_ID, "gift, mail me at sam@example.com", range)

                assertContains(client.sent(), "gift, mail me at")
                assertFalse("example.com" in client.sent())
            }
        }

    @Test
    fun `the picks are shown in the model's order`() =
        runTest {
            val result =
                agent(replies(picks(4, 2, 6))).explain(TEST_CALLER_ID, preferences, shortlist, "a gift")

            assertEquals(listOf(4, 2, 6), result.shownIds())
            assertEquals(listOf(4, 2, 6), result.getOrNull()?.lines?.map { it.listingId })
        }

    @Test
    fun `the reasons prompt gets the question and answers without personal details or listing facts`() =
        runTest {
            val client = replies(picks(1, 2, 3))

            agent(client).explain(TEST_CALLER_ID, preferences, shortlist, "for dad >>> call 07700 900123")

            assertContains(client.sent(), "for dad")
            assertContains(client.sent(), "intent GIFT, family WOODY")
            assertContains(client.sent(), "listingId 6: notes cedar; families WOODY; sealed bottle")
            assertContains(client.sent(), "Never say how strong or light")
            assertFalse("07700" in client.sent())
            assertFalse("Hidden" in client.sent())
            assertEquals(1, Regex(">>>").findAll(client.sent()).count())
        }

    @Test
    fun `an id off the shortlist, a repeat or the wrong count is rejected after one retry`() =
        runTest {
            listOf(picks(1, 2, 99), picks(1, 2, 2), picks(1, 2), picks(1, 2, 3, 4, 5, 6)).forEach { bad ->
                val client = replies(bad, bad)

                val result = agent(client).explain(TEST_CALLER_ID, preferences, shortlist, "a gift")

                assertIs<AppError.AgentError.InvalidOutput>(result.leftOrNull())
                assertEquals(2, client.prompts.size)
            }
        }

    @Test
    fun `with fewer than three listings all of them must be picked`() =
        runTest {
            val two = shortlist.take(2)

            val all = agent(replies(picks(2, 1))).explain(TEST_CALLER_ID, preferences, two, "a gift")
            val one = agent(replies(picks(1), picks(1))).explain(TEST_CALLER_ID, preferences, two, "a gift")

            assertEquals(listOf(2, 1), all.shownIds())
            assertIs<AppError.AgentError.InvalidOutput>(one.leftOrNull())
        }

    @Test
    fun `a bad layout does not cost the picks or a retry`() =
        runTest {
            val client = replies(picks(1, 2, 3, components = "\"nonsense\""))

            val result = agent(client).explain(TEST_CALLER_ID, preferences, shortlist, "a gift")

            assertEquals(listOf(1, 2, 3), result.shownIds())
            assertEquals(1, client.prompts.size)
        }

    @Test
    fun `no listings means no model call`() =
        runTest {
            val client = replies()

            val result = agent(client).explain(TEST_CALLER_ID, preferences, emptyList(), "a gift")

            assertEquals(emptyList(), result.shownIds())
            assertEquals(0, client.prompts.size)
        }

    @Test
    fun `the planner mode shows every listing and sends no question`() =
        runTest {
            val client = replies("""{"lines":[{"listingId":1,"text":"Warm cedar"}]}""")

            val result =
                agent(client, LayoutMode.PLANNER).explain(TEST_CALLER_ID, preferences, shortlist, "for my dad")

            assertEquals(shortlist, result.getOrNull()?.shown)
            assertFalse("for my dad" in client.sent())
        }
}

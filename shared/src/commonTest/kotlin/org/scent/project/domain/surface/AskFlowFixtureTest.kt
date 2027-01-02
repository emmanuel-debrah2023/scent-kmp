package org.scent.project.domain.surface

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.scent.project.fixtures.AskSurfaceFixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

// Runs the client engine over the server's real ask batches: the first response to POST /surfaces/ask,
// the answer_questions response and the edit_answers response. AskSurfaceFixtures is generated from
// contracts/src/testFixtures/a2ui/ask, which the server's AskSurfaceGoldenTest keeps equal to its output.
class AskFlowFixtureTest {
    private val surfaceId = "ask-123e4567-e89b-42d3-a456-426614174000"
    private val now = "2026-10-18T10:15:30Z"

    private fun asked() = reduce(AskSurfaceFixtures.INITIAL).state

    @Test
    fun `the first ask response builds a surface with the question components and its data`() {
        val result = reduce(AskSurfaceFixtures.INITIAL)

        val surface = result.state.surface(surfaceId)
        assertTrue(result.applied)
        assertTrue(result.errors.isEmpty(), "unexpected notes: ${result.errors}")
        assertEquals(
            listOf("caption", "heading", "questions", "submit"),
            assertIs<SurfaceNode.Column>(surface.nodes["root"]).children,
        )
        assertEquals(
            SurfaceNode.Column("questions", listOf("family", "budget", "size"), raised = true),
            surface.nodes["questions"],
        )
        assertEquals(
            SurfaceNode.Text("heading", "A few quick questions", SurfaceTextStyle.HEADING),
            surface.nodes["heading"],
        )
        assertIs<SurfaceNode.ChoicePicker>(surface.nodes["family"])
        assertIs<SurfaceNode.RangeSlider>(surface.nodes["budget"])
        assertEquals(
            5,
            surface.data.jsonObject
                .getValue("options")
                .jsonObject
                .getValue("family")
                .jsonArray.size,
        )
    }

    @Test
    fun `picking an answer then pressing the button sends those answers and nulls for the rest`() {
        val picked = SurfaceReducer.setValue(asked(), surfaceId, "/answers/family", JsonPrimitive("WOODY")).getOrNull()
        val budgeted =
            SurfaceReducer
                .setValue(
                    requireNotNull(picked),
                    surfaceId,
                    "/answers/budget",
                    JsonPrimitive(80),
                ).getOrNull()

        val action = SurfaceActionBuilder.build(requireNotNull(budgeted).surface(surfaceId), "submit", now).getOrNull()

        assertEquals("answer_questions", action?.name)
        assertEquals(JsonPrimitive("WOODY"), action?.context?.get("family"))
        assertEquals(JsonPrimitive(80), action?.context?.get("budget"))
        assertEquals(JsonNull, action?.context?.get("intent"))
        assertEquals(JsonNull, action?.context?.get("size"))
    }

    @Test
    fun `the results response updates the same surface and offers the edit action`() {
        val result = reduce(AskSurfaceFixtures.RESULTS, asked())

        val surface = result.state.surface(surfaceId)
        assertTrue(result.applied)
        assertTrue(result.errors.isEmpty(), "unexpected notes: ${result.errors}")
        assertEquals(
            listOf("summary", "caption", "shortfall", "card_7"),
            assertIs<SurfaceNode.Column>(surface.nodes["root"]).children,
        )
        assertIs<SurfaceNode.RecommendationCard>(surface.nodes["card_7"])
        assertEquals("edit_answers", SurfaceActionBuilder.build(surface, "summary", now).getOrNull()?.name)
    }

    @Test
    fun `a result card opens the listing whose id the server put in the data model`() {
        val surface = reduce(AskSurfaceFixtures.RESULTS, asked()).state.surface(surfaceId)

        val action = SurfaceActionBuilder.build(surface, "card_7", now).getOrNull()

        assertEquals(7, action?.listingToOpen)
        assertEquals(
            true,
            SurfaceBindings
                .recommendation(
                    surface,
                    surface.nodes.getValue("card_7") as SurfaceNode.RecommendationCard,
                )?.opensListing,
        )
    }

    @Test
    fun `the edit response brings the questions back on the same surface with the known answers`() {
        val showingResults = reduce(AskSurfaceFixtures.RESULTS, asked()).state

        val result = reduce(AskSurfaceFixtures.EDIT, showingResults)

        val surface = result.state.surface(surfaceId)
        assertTrue(result.applied)
        assertTrue(result.errors.isEmpty(), "unexpected notes: ${result.errors}")
        assertEquals(
            listOf("heading", "questions", "submit"),
            assertIs<SurfaceNode.Column>(surface.nodes["root"]).children,
        )
        val resubmitted = SurfaceActionBuilder.build(surface, "submit", now).getOrNull()
        assertEquals("answer_questions", resubmitted?.name)
        assertEquals(JsonPrimitive("WOODY"), resubmitted?.context?.get("family"))
    }

    @Test
    fun `replaying the results response changes nothing`() {
        val once = reduce(AskSurfaceFixtures.RESULTS, asked()).state

        assertEquals(once, reduce(AskSurfaceFixtures.RESULTS, once).state)
    }

    @Test
    fun `asking again after deleting the previous surface leaves exactly one surface`() {
        val second = AskSurfaceFixtures.INITIAL.replace(surfaceId, "ask-9b2f1c4e-1a2b-4c3d-8e4f-5a6b7c8d9e0f")
        val messages =
            Json
                .parseToJsonElement(second)
                .jsonObject
                .getValue("messages")
                .jsonArray
                .map { it.toString() }

        val result = reduce(batch(delete(surfaceId), *messages.toTypedArray()), asked())

        assertEquals(setOf("ask-9b2f1c4e-1a2b-4c3d-8e4f-5a6b7c8d9e0f"), result.state.surfaces.keys)
    }
}

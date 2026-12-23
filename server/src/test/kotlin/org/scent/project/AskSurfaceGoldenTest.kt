package org.scent.project

import askback.AskBack
import askback.RULES_BUTTON
import askback.RULES_HEADING
import askback.WhyLine
import askback.WordedBy
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import org.scent.project.data.remote.a2ui.A2uiJson
import org.scent.project.data.remote.a2ui.A2uiMessageBatch
import org.scent.project.data.remote.a2ui.A2uiServerMessage
import org.scent.project.domain.model.ListingKind
import preferences.ListingCandidate
import preferences.PreferenceQuestionPlanner
import preferences.PriceRange
import preferences.ScentFamily
import preferences.ScentPreferences
import surfaces.AskSurfaceBuilder
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val UPDATE_COMMAND = "./gradlew :server:test -PupdateAskFixtures --tests '*AskSurfaceGoldenTest'"

/**
 * Pins what the server sends to the golden batches in `contracts/src/testFixtures/a2ui/ask`, which the
 * client's AskFlowFixtureTest also reads. To change the shape on purpose, run [UPDATE_COMMAND], review
 * the JSON diff, then run `:shared:allTests` to see whether the client still understands it.
 */
class AskSurfaceGoldenTest {
    private val surfaceId = "ask-123e4567-e89b-42d3-a456-426614174000"
    private val range = PriceRange(min = 30.0, max = 120.0)
    private val answered = ScentPreferences(family = ScentFamily.WOODY, maxPrice = 80.0)

    @OptIn(ExperimentalSerializationApi::class)
    private val pretty =
        Json {
            prettyPrint = true
            prettyPrintIndent = "  "
        }

    @Test
    fun `initial batch matches the golden fixture`() {
        val askBack =
            AskBack(
                ScentPreferences(),
                PreferenceQuestionPlanner.plan(ScentPreferences(), range),
                RULES_HEADING,
                RULES_BUTTON,
                WordedBy.MODEL,
            )

        assertMatchesGolden("initial", AskSurfaceBuilder.initial(surfaceId, askBack))
    }

    @Test
    fun `results batch matches the golden fixture`() {
        val candidate =
            ListingCandidate(
                listingId = 7,
                fragranceId = 3,
                name = "Cedar & Smoke",
                brand = "Atelier Nord",
                price = 75.0,
                kind = ListingKind.OPENED,
                notes = listOf("cedar"),
                familyOverlap = 1,
                nominalSizeMl = 100,
                remainingMl = 95,
            )

        assertMatchesGolden(
            "results",
            AskSurfaceBuilder.results(
                surfaceId,
                create = false,
                answered,
                listOf(candidate),
                listOf(WhyLine(7, "Has cedar notes", WordedBy.MODEL)),
            ),
        )
    }

    @Test
    fun `edit batch matches the golden fixture`() {
        assertMatchesGolden("edit", AskSurfaceBuilder.edit(surfaceId, answered, range))
    }

    private fun assertMatchesGolden(
        name: String,
        messages: List<A2uiServerMessage>,
    ) {
        // Encoded with A2uiJson exactly as the route does, then only reformatted so diffs are readable.
        val wire = A2uiJson.encodeToString(A2uiMessageBatch(messages))
        val actual = pretty.encodeToString(JsonElement.serializer(), pretty.parseToJsonElement(wire)) + "\n"
        val fixturesDir =
            requireNotNull(System.getProperty("scent.askFixturesDir")) {
                "scent.askFixturesDir is set by server/build.gradle.kts; run this test through Gradle"
            }
        val golden = File(fixturesDir, "$name.json")
        if (System.getProperty("scent.updateAskFixtures") == "true") {
            golden.parentFile.mkdirs()
            golden.writeText(actual)
        }

        assertTrue(golden.exists(), "No golden fixture at $golden. Create it with: $UPDATE_COMMAND")
        assertEquals(
            golden.readText(),
            actual,
            "AskSurfaceBuilder no longer matches $name.json. If that is intended, run: $UPDATE_COMMAND",
        )
    }
}

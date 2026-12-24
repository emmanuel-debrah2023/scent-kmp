package org.scent.project

import askback.AskBack
import askback.WhyLine
import askback.WordedBy
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.scent.project.data.remote.a2ui.A2uiJson
import org.scent.project.data.remote.a2ui.A2uiServerMessage
import org.scent.project.data.remote.a2ui.DataBinding
import org.scent.project.data.remote.a2ui.catalog.A2uiAction
import org.scent.project.data.remote.a2ui.catalog.A2uiEvent
import org.scent.project.data.remote.a2ui.catalog.ColumnVariant
import org.scent.project.data.remote.a2ui.catalog.ScentComponent
import org.scent.project.data.remote.a2ui.catalog.ScentComponent.Button
import org.scent.project.data.remote.a2ui.catalog.ScentComponent.ChoicePicker
import org.scent.project.data.remote.a2ui.catalog.ScentComponent.Column
import org.scent.project.data.remote.a2ui.catalog.ScentComponent.RecommendationCard
import org.scent.project.data.remote.a2ui.catalog.ScentComponent.Text
import org.scent.project.data.remote.a2ui.catalog.TextVariant
import org.scent.project.domain.error.AppError
import org.scent.project.domain.model.ListingKind
import org.scent.project.domain.util.asLeft
import org.scent.project.domain.util.asRight
import preferences.ListingCandidate
import preferences.NameVocabulary
import preferences.NoteVocabulary
import preferences.PreferenceQuestionPlanner
import preferences.PriceRange
import preferences.ScentPreferences
import surfaces.AgentComposedLayout
import surfaces.AskSurfaceBuilder
import surfaces.ComposedLayoutValidator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ComposedLayoutTest {
    private val questionScreen =
        AskSurfaceBuilder.initial(
            "ask-test",
            AskBack(
                ScentPreferences(),
                PreferenceQuestionPlanner.plan(ScentPreferences(), PriceRange(20.0, 200.0)),
                "Planner heading",
                "Show picks",
                WordedBy.MODEL,
            ),
        )
    private val picks =
        (1..2).map { ListingCandidate(it, it, "Sauvage", "Dior", 50.0, ListingKind.SEALED, listOf("rose"), 0) }
    private val resultsScreen =
        AskSurfaceBuilder.results(
            "ask-test",
            false,
            ScentPreferences(),
            picks,
            picks.map { WhyLine(it.listingId, "Soft and easy", WordedBy.MODEL) },
        )
    private val facts = setOf("rose", "orange blossom", "sauvage", "dior")

    private fun componentsOf(messages: List<A2uiServerMessage>) =
        messages.firstNotNullOf { it.updateComponents?.components }

    private fun dataOf(messages: List<A2uiServerMessage>) =
        messages.firstNotNullOf { it.updateDataModel?.value }.jsonObject

    private fun planned(id: String) = componentsOf(questionScreen).first { it.id == id }

    // A layout that differs from the planner's and is valid.
    private val questions: List<ScentComponent> =
        listOf(
            Column("root", listOf("title", "card")),
            Text("title", "Tell us a little", TextVariant.HEADING),
            Column("card", listOf("size", "family", "budget", "go"), ColumnVariant.RAISED),
            planned("size"),
            planned("family"),
            planned("budget"),
            Button("go", "Show me"),
        )

    private val results: List<ScentComponent> =
        listOf(
            Column("root", listOf("title", "b", "a")),
            Text("title", "Start with these", TextVariant.HEADING),
            card("a", 0),
            card("b", 1),
        )

    private fun card(
        id: String,
        index: Int,
    ) = RecommendationCard(
        id,
        DataBinding("/results/$index/name"),
        DataBinding("/results/$index/price"),
        DataBinding("/results/$index/why"),
        meta = DataBinding("/results/$index/meta"),
    )

    private fun encoded(components: List<ScentComponent>): JsonElement =
        A2uiJson.encodeToJsonElement(ListSerializer(ScentComponent.serializer()), components)

    private fun validate(
        raw: JsonElement,
        screen: List<A2uiServerMessage> = questionScreen,
    ) = ComposedLayoutValidator.validate(raw, componentsOf(screen), facts)

    private fun assertRejected(
        rule: String,
        raw: JsonElement,
        screen: List<A2uiServerMessage> = questionScreen,
    ) {
        val error = assertIs<AppError.AgentError.InvalidOutput>(validate(raw, screen).leftOrNull())
        assertEquals(rule, error.reason)
    }

    private fun assertRejected(
        rule: String,
        components: List<ScentComponent>,
        screen: List<A2uiServerMessage> = questionScreen,
    ) = assertRejected(rule, encoded(components), screen)

    private fun replaced(
        id: String,
        with: ScentComponent,
        inLayout: List<ScentComponent> = questions,
    ) = inLayout.map { if (it.id == id) with else it }

    private fun titled(text: String) = replaced("title", Text("title", text, TextVariant.HEADING))

    private fun raw(json: String) = A2uiJson.parseToJsonElement(json)

    @Test
    fun `a valid question layout keeps the model's tree and gets Kotlin's caption and action`() {
        val result = validate(encoded(questions)).getOrNull().orEmpty().associateBy { it.id }

        assertEquals(listOf("caption", "title", "card"), (result["root"] as Column).children)
        assertEquals(planned("caption"), result["caption"])
        assertEquals((planned("submit") as Button).action, (result["go"] as Button).action)
    }

    @Test
    fun `a valid results layout gets the answers bar and each card's own action`() {
        val result = validate(encoded(results), resultsScreen).getOrNull().orEmpty().associateBy { it.id }

        assertEquals(listOf("summary", "caption", "title", "b", "a"), (result["root"] as Column).children)
        val planner = componentsOf(resultsScreen).filterIsInstance<RecommendationCard>()
        assertEquals(planner[1].action, (result["b"] as RecommendationCard).action)
    }

    @Test
    fun `a reply without a component list is rejected`() {
        assertRejected("no components list", JsonNull)
        assertRejected("no components list", raw("""{"root":{"component":"Column"}}"""))
    }

    @Test
    fun `an unknown prop or a wrong type is rejected`() {
        val rule = "a component does not fit the catalog"

        assertRejected(rule, raw("""[{"component":"Column","id":"root","colour":"red"}]"""))
        assertRejected(rule, raw("""[{"component":"Carousel","id":"root"}]"""))
        assertRejected(rule, raw("""[{"component":"Column","id":"root","children":"a"}]"""))
    }

    @Test
    fun `a component this screen does not allow is rejected`() {
        assertRejected("component not allowed here", questions + card("extra", 0))
        assertRejected("component not allowed here", results + Button("go", "Go"), resultsScreen)
    }

    @Test
    fun `a model written action is rejected`() {
        val action = A2uiAction(A2uiEvent("answer_questions"))

        assertRejected("a component has an action", replaced("go", Button("go", "Show me", action)))
    }

    @Test
    fun `an id Kotlin uses is rejected`() {
        assertRejected("an id is reserved", titled("Hello").map { if (it.id == "title") Text("caption", "Hi") else it })
    }

    @Test
    fun `a component the app could not draw is rejected`() {
        val rule = "the app could not draw a component"

        assertRejected(rule, questions + Text(text = "No id"))
        assertRejected(rule, replaced("size", ChoicePicker("size", "Size", DataBinding("/options/size"))))
    }

    @Test
    fun `an unsound tree is rejected`() {
        assertRejected("duplicate id", questions + Button("go", "Again"))
        assertRejected("no root column", questions.drop(1))
        assertRejected("a child id does not exist", questions.dropLast(1))
        assertRejected("a component is placed twice", replaced("root", Column("root", listOf("card", "card", "title"))))
        assertRejected("a component is not on the screen", replaced("root", Column("root", listOf("card"))))
        val spare = replaced("root", Column("root", listOf("title", "card", "spare"))) + Column("spare")
        assertRejected("empty column", spare)
    }

    @Test
    fun `the question screen needs exactly one button`() {
        val none = replaced("card", Column("card", listOf("size", "family", "budget"))).dropLast(1)

        assertRejected("wrong number of buttons", none)
    }

    @Test
    fun `each question must be shown once over its own data paths`() {
        val rule = "inputs do not match the questions asked"
        val madeUp = ChoicePicker("size", "Size", DataBinding("/options/colour"), DataBinding("/answers/size"))

        assertRejected(rule, replaced("size", madeUp))
        assertRejected(rule, replaced("size", Text("size", "Size")))
    }

    @Test
    fun `each pick must be shown once over its own data paths`() {
        val rule = "cards do not match the picks"

        assertRejected(rule, replaced("b", card("b", 0), results), resultsScreen)
        assertRejected(rule, replaced("b", card("b", 7), results), resultsScreen)
        assertRejected(rule, replaced("b", Text("b", "Another"), results), resultsScreen)
        assertRejected(
            rule,
            replaced("b", card("b", 1).copy(reasons = DataBinding("/results/1/reasons")), results),
            resultsScreen,
        )
    }

    @Test
    fun `wording must be present and short`() {
        assertRejected("wording is blank or too long", titled(" "))
        assertRejected("wording is blank or too long", titled("a".repeat(81)))
    }

    @Test
    fun `wording may not carry a number, a price or a link`() {
        assertRejected("wording has a digit or price", titled("Under 80"))
        assertRejected("wording has a digit or price", titled("Under £"))
        assertRejected("wording has a link", titled("See www.example"))
    }

    @Test
    fun `wording may not name a note, a fragrance or a brand, on any component`() {
        val rule = "wording names a note, fragrance or brand"

        assertRejected(rule, titled("Orange Blossom picks"))
        assertRejected(rule, replaced("go", Button("go", "Show Sauvage")))
        assertRejected(rule, replaced("size", (planned("size") as ChoicePicker).copy(label = "Dior size")))
    }

    @Test
    fun `results wording may not claim strength, wear time or popularity`() {
        val strength = replaced("title", Text("title", "Soft scents for you"), results)
        val popularity = replaced("title", Text("title", "Classic picks"), results)

        assertRejected("wording claims strength: soft", strength, resultsScreen)
        assertRejected("wording claims popularity: classic", popularity, resultsScreen)
    }

    @Test
    fun `question wording describes no listing, so claim words are allowed`() {
        val asked = replaced("title", Text("title", "Something light or strong?"))

        assertNotNull(validate(encoded(asked)).getOrNull())
    }

    @Test
    fun `a word that only contains a note is allowed`() {
        assertNull(validate(encoded(titled("A prosecco kind of evening"))).leftOrNull())
    }

    @Test
    fun `a model written caption is rejected`() {
        val caption = replaced("title", Text("title", "Written by AI", TextVariant.CAPTION))

        assertRejected("caption is Kotlin's", caption)
    }

    private val layout =
        AgentComposedLayout(
            NoteVocabulary { setOf("rose").asRight() },
            NameVocabulary { setOf("sauvage").asRight() },
        )

    @Test
    fun `a valid model layout replaces the planner's`() =
        runTest {
            val composed = layout.compose(questionScreen, encoded(questions), null)

            assertEquals("Tell us a little", componentsOf(composed).filterIsInstance<Text>().first().text)
        }

    @Test
    fun `an invalid model layout keeps the planner's screen`() =
        runTest {
            val composed = layout.compose(questionScreen, encoded(titled("Rose picks")), null)

            assertEquals(questionScreen, composed)
        }

    @Test
    fun `a vocabulary that cannot be read keeps the planner's screen`() =
        runTest {
            val broken =
                AgentComposedLayout(
                    NoteVocabulary { AppError.StorageError.ReadFailed().asLeft() },
                    NameVocabulary { emptySet<String>().asRight() },
                )

            assertEquals(questionScreen, broken.compose(questionScreen, encoded(questions), null))
        }

    @Test
    fun `names that cannot be read keep the planner's screen`() =
        runTest {
            val broken =
                AgentComposedLayout(
                    NoteVocabulary { emptySet<String>().asRight() },
                    NameVocabulary { AppError.StorageError.ReadFailed().asLeft() },
                )

            assertEquals(questionScreen, broken.compose(questionScreen, encoded(questions), null))
        }

    @Test
    fun `the question is put in the data model and bound into the button`() =
        runTest {
            val composed = layout.compose(questionScreen, null, "a gift")

            assertEquals("a gift", dataOf(composed).getValue("question").jsonPrimitive.content)
            val button = componentsOf(composed).filterIsInstance<Button>().single()
            assertEquals(
                DataBinding("/question"),
                button.action
                    ?.event
                    ?.context
                    ?.get("question"),
            )
        }

    @Test
    fun `the question is bound into Change and not into opening a listing`() =
        runTest {
            val composed = componentsOf(layout.compose(resultsScreen, encoded(results), "a gift"))

            val summary = composed.filterIsInstance<ScentComponent.PreferenceSummary>().single()
            assertEquals(
                DataBinding("/question"),
                summary.action
                    ?.event
                    ?.context
                    ?.get("question"),
            )
            val card = composed.filterIsInstance<RecommendationCard>().first()
            assertEquals(
                setOf("listingId"),
                card.action
                    ?.event
                    ?.context
                    ?.keys,
            )
        }
}

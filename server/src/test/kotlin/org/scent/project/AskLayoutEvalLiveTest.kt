package org.scent.project

import agent.AgentLlm
import agent.AgentProvider
import ai.koog.prompt.executor.clients.openrouter.OpenRouterLLMClient
import askback.AskBack
import askback.Explanation
import askback.KoogAskBackAgent
import askback.LayoutMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonElement
import org.junit.Assume.assumeTrue
import org.scent.project.data.remote.a2ui.A2uiServerMessage
import org.scent.project.data.remote.a2ui.catalog.ColumnVariant
import org.scent.project.data.remote.a2ui.catalog.ScentComponent
import org.scent.project.domain.error.AppError
import org.scent.project.domain.model.ListingKind
import org.scent.project.domain.util.asRight
import preferences.ListingCandidate
import preferences.MAX_CANDIDATES
import preferences.NoteVocabulary
import preferences.PriceRange
import routing.seedFragrances
import surfaces.AskSurfaceBuilder
import surfaces.ComposedLayoutValidator
import java.io.File
import kotlin.test.Test
import kotlin.time.Duration.Companion.seconds

// Opt-in eval of LayoutMode.AGENT_COMPOSED, never in CI, over the same prompts as AskBackEvalLiveTest:
//   ./gradlew :server:test -PliveSmoke --tests '*AskLayoutEvalLiveTest'
// Each prompt is asked, then shown results from a 20 listing shortlist. Writes
// server/build/eval/ask-layout.csv. Needs OPENROUTER_API_KEY in the environment.
class AskLayoutEvalLiveTest {
    private val notes = seedFragrances.flatMap { it.notes.all }.map { it.lowercase() }.toSet()
    private val facts = notes + seedFragrances.flatMap { listOf(it.name.lowercase(), it.brand.lowercase()) }
    private val range = PriceRange(20.0, 200.0)

    private val shortlist =
        (0 until MAX_CANDIDATES).map { index ->
            val seed = seedFragrances[index % seedFragrances.size]
            ListingCandidate(
                index + 1,
                index + 1,
                seed.name,
                seed.brand,
                seed.price,
                ListingKind.SEALED,
                seed.notes.all,
                0,
            )
        }

    private data class Screen(
        val valid: Boolean,
        val problem: String,
        val shape: String,
    )

    @Test
    fun `eval composed layouts and write the csv`() {
        assumeTrue("run with -PliveSmoke to enable", System.getProperty("scent.liveSmoke") == "true")
        val key = System.getenv("OPENROUTER_API_KEY")
        assumeTrue("OPENROUTER_API_KEY not set", !key.isNullOrBlank())
        val modelId = System.getenv("OPENROUTER_MODEL")?.takeIf { it.isNotBlank() } ?: "anthropic/claude-haiku-5.5"
        val client = RecordingClient(OpenRouterLLMClient(key))
        val agent =
            KoogAskBackAgent(
                AgentLlm.Configured(AgentProvider.OPENROUTER, client),
                modelId,
                NoteVocabulary { notes.asRight() },
                FakeAskQuota(),
                layoutMode = LayoutMode.AGENT_COMPOSED,
            )

        val rows =
            askEvalQueries.mapIndexed { index, query ->
                if (index > 0) runBlocking { delay(PACING) }
                rowFor(index + 1, query, agent, client, modelId)
            }

        val out = File("build/eval/ask-layout.csv")
        out.parentFile.mkdirs()
        out.writeText((listOf(HEADER) + rows).joinToString("\n") + "\n")
        println("EVAL_CSV ${out.absolutePath}")
        assumeTrue("INCONCLUSIVE: no call was answered", client.replies.isNotEmpty())
    }

    private fun rowFor(
        id: Int,
        query: String,
        agent: KoogAskBackAgent,
        client: RecordingClient,
        model: String,
    ): String {
        client.replies.clear()
        var start = System.nanoTime()
        val asked = runBlocking { agent.ask(TEST_CALLER_ID, query, range) }
        val askMs = (System.nanoTime() - start) / NANOS_PER_MS
        val askCalls = client.replies.size
        val askBack = asked.getOrNull()
        val questions = questionScreen(askBack, asked.leftOrNull())

        runBlocking { delay(PACING) }
        client.replies.clear()
        start = System.nanoTime()
        val explained =
            askBack?.let { runBlocking { agent.explain(TEST_CALLER_ID, it.preferences, shortlist, query) } }
        val resultsMs = (System.nanoTime() - start) / NANOS_PER_MS
        val results = resultsScreen(askBack, explained?.getOrNull(), explained?.leftOrNull())
        val offShortlist =
            client.replies.sumOf { reply ->
                pickedId.findAll(reply).count { it.groupValues[1].toInt() !in shortlist.indices.map { i -> i + 1 } }
            }

        return listOf(
            id,
            quoted(query),
            askCalls == 1 && questions.valid,
            !questions.valid,
            quoted(questions.problem),
            quoted(questions.shape),
            askMs,
            client.replies.size == 1 && results.valid,
            !results.valid,
            quoted(results.problem),
            quoted(results.shape),
            resultsMs,
            offShortlist,
            model,
        ).joinToString(",")
    }

    private fun questionScreen(
        askBack: AskBack?,
        error: AppError?,
    ): Screen =
        when {
            askBack == null -> failed(error)
            askBack.questions.isEmpty() -> Screen(true, "no questions to ask", "")
            else -> screen(askBack.components, AskSurfaceBuilder.initial("ask-eval", askBack))
        }

    private fun resultsScreen(
        askBack: AskBack?,
        explanation: Explanation?,
        error: AppError?,
    ): Screen =
        if (askBack == null || explanation == null) {
            failed(error)
        } else {
            val planned =
                AskSurfaceBuilder.results(
                    "ask-eval",
                    false,
                    askBack.preferences,
                    explanation.shown,
                    explanation.lines,
                )
            screen(explanation.components, planned)
        }

    private fun screen(
        raw: JsonElement?,
        planned: List<A2uiServerMessage>,
    ): Screen {
        val planner = planned.firstNotNullOf { it.updateComponents?.components }
        if (raw == null) return Screen(false, "no layout", "")
        return ComposedLayoutValidator.validate(raw, planner, facts).fold(
            ifLeft = { failed(it) },
            ifRight = { Screen(true, "", shapeOf(it)) },
        )
    }

    private fun failed(error: AppError?) =
        Screen(
            false,
            (error as? AppError.AgentError.InvalidOutput)?.reason ?: error?.let { it::class.simpleName }.orEmpty(),
            "",
        )

    // The tree without its wording, so two layouts with different words but one structure compare equal.
    private fun shapeOf(components: List<ScentComponent>): String {
        val byId = components.associateBy { it.id }

        fun shape(id: String): String =
            when (val node = byId[id]) {
                is ScentComponent.Column -> {
                    val name = if (node.variant == ColumnVariant.RAISED) "Card" else "Column"
                    node.children.orEmpty().joinToString(" ", "$name[", "]") { shape(it) }
                }
                is ScentComponent.Text -> "Text:${node.variant ?: "body"}"
                is ScentComponent.ChoicePicker -> "Choice:${node.value?.path?.substringAfterLast('/')}"
                is ScentComponent.RangeSlider -> "Slider"
                is ScentComponent.RecommendationCard -> "Pick:${node.name?.path?.split('/')?.getOrNull(2)}"
                null -> "?"
                else -> node::class.simpleName.orEmpty()
            }
        return shape("root")
    }

    private fun quoted(text: String) = "\"${text.replace("\"", "\"\"")}\""

    private companion object {
        val pickedId = Regex(""""listingId"\s*:\s*(\d+)""")
        val PACING = 3.5.seconds
        const val NANOS_PER_MS = 1_000_000
        const val HEADER =
            "id,query,question_layout_valid_first_try,question_fallback,question_problem,question_components," +
                "ask_latency_ms,results_layout_valid_first_try,results_fallback,results_problem," +
                "results_components,results_latency_ms,shortlist_ids_rejected,model"
    }
}

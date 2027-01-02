package org.scent.project

import agent.AgentLlm
import agent.AgentProvider
import ai.koog.prompt.executor.clients.LLMClient
import ai.koog.prompt.executor.clients.openrouter.OpenRouterLLMClient
import askback.AskBack
import askback.Explanation
import askback.KoogAskBackAgent
import askback.LayoutMode
import data.schema.FragranceCondition
import data.schema.FragranceNotesTable
import data.schema.FragrancesTable
import data.schema.ListingsTable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.insertAndGetId
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.junit.Assume.assumeTrue
import org.scent.project.data.remote.a2ui.A2uiServerMessage
import org.scent.project.data.remote.a2ui.catalog.ColumnVariant
import org.scent.project.data.remote.a2ui.catalog.ScentComponent
import org.scent.project.domain.error.AppError
import org.scent.project.domain.model.ListingKind
import org.scent.project.domain.util.asRight
import preferences.ListingCandidate
import preferences.NoteVocabulary
import preferences.NotesOverlapCandidateSource
import preferences.PriceRange
import preferences.StatedScent
import routing.SEED_PRICED_BOTTLE_ML
import routing.seedFills
import routing.seedFragrances
import surfaces.AskSurfaceBuilder
import surfaces.ComposedLayoutValidator
import java.io.File
import java.math.RoundingMode
import kotlin.test.Test

// Opt-in eval of LayoutMode.AGENT_COMPOSED, never in CI:
//   ./gradlew :server:test -PliveSmoke --tests '*AskLayoutEvalLiveTest'
// Every prompt in layoutEvalCases is run RUNS times: asked, then shown results from the shortlist the
// real candidate source builds over the seed catalogue. Writes server/build/eval/ask-layout.csv (one
// row per run) and ask-layout-summary.csv (one row per prompt). Needs OPENROUTER_API_KEY.
class AskLayoutEvalLiveTest {
    private val notes = seedFragrances.flatMap { it.notes.all }.map { it.lowercase() }.toSet()
    private val facts = notes + seedFragrances.flatMap { listOf(it.name.lowercase(), it.brand.lowercase()) }

    private data class Screen(
        val valid: Boolean,
        val problem: String,
        val shape: String,
        val wording: String = "",
    )

    private data class Run(
        val prompt: Int,
        val case: LayoutCase,
        val run: Int,
        val questionFirstTry: Boolean,
        val questions: Screen,
        val askMs: Long,
        val resultsFirstTry: Boolean,
        val results: Screen,
        val resultsMs: Long,
        val offShortlist: Int,
        val shortlist: List<EvalPick>,
        val picks: List<EvalPick>,
        val claims: List<String>,
        val reasons: List<String>,
    ) {
        val overBudget = askMs > BUDGET_MS || resultsMs > BUDGET_MS
        val expectedAvailable = case.expected?.let { wanted -> shortlist.any(wanted) }
        val expectedPicked = case.expected?.let { wanted -> picks.any(wanted) }
        val allExpected = case.expected?.let { wanted -> picks.isNotEmpty() && picks.all(wanted) }
    }

    @Test
    fun `eval composed layouts and write the csv`() {
        assumeTrue("run with -PliveSmoke to enable", System.getProperty("scent.liveSmoke") == "true")
        val key = System.getenv("OPENROUTER_API_KEY")
        assumeTrue("OPENROUTER_API_KEY not set", !key.isNullOrBlank())
        val model = System.getenv("OPENROUTER_MODEL")?.takeIf { it.isNotBlank() } ?: "anthropic/claude-haiku-5.5"
        val catalogue = seedCatalogue()
        val client = OpenRouterLLMClient(key)
        val slots = Semaphore(PARALLEL)

        val runs =
            runBlocking(Dispatchers.IO) {
                layoutEvalCases
                    .flatMapIndexed { index, case -> (1..RUNS).map { Triple(index + 1, case, it) } }
                    .map { (prompt, case, run) ->
                        async { slots.withPermit { runOnce(prompt, case, run, client, model, catalogue) } }
                    }.awaitAll()
            }

        write("ask-layout.csv", RUN_HEADER, runs.map { runRow(it, model) })
        write("ask-layout-summary.csv", SUMMARY_HEADER, runs.groupBy { it.prompt }.values.map(::summaryRow))
        assumeTrue("INCONCLUSIVE: no run was answered", runs.any { it.picks.isNotEmpty() })
    }

    private suspend fun runOnce(
        prompt: Int,
        case: LayoutCase,
        run: Int,
        llm: LLMClient,
        model: String,
        catalogue: PriceRange,
    ): Run {
        val client = RecordingClient(llm)
        val agent =
            KoogAskBackAgent(
                AgentLlm.Configured(AgentProvider.OPENROUTER, client),
                model,
                NoteVocabulary { notes.asRight() },
                FakeAskQuota(),
                layoutMode = LayoutMode.AGENT_COMPOSED,
            )
        var start = System.nanoTime()
        val asked = agent.ask(TEST_CALLER_ID, case.query, catalogue, StatedScent.from(case.query, notes))
        val askMs = (System.nanoTime() - start) / NANOS_PER_MS
        val askCalls = client.replies.size
        val askBack = asked.getOrNull()
        val questions = questionScreen(askBack, asked.leftOrNull())
        val candidates =
            askBack?.let { NotesOverlapCandidateSource().find(it.preferences, TEST_CALLER_ID).getOrNull() }.orEmpty()

        client.replies.clear()
        start = System.nanoTime()
        val explained =
            askBack?.takeIf { candidates.isNotEmpty() }?.let {
                agent.explain(TEST_CALLER_ID, it.preferences, candidates, case.query)
            }
        val resultsMs = (System.nanoTime() - start) / NANOS_PER_MS
        val explanation = explained?.getOrNull()
        val results = resultsScreen(askBack, explanation, explained?.leftOrNull())
        val offShortlist =
            client.replies.sumOf { reply ->
                pickedId.findAll(reply).count { match ->
                    candidates.none { it.listingId == match.groupValues[1].toInt() }
                }
            }
        val picks = explanation?.shown.orEmpty().map(::evalPick)
        val byId = explanation?.shown.orEmpty().associateBy { it.listingId }
        val reasonClaims =
            explanation?.lines.orEmpty().flatMap { line ->
                byId[line.listingId]
                    ?.let { shown ->
                        reasonClaims(line.text, evalPick(shown), notes).map { "${shown.name}:$it" }
                    }.orEmpty()
            }
        return Run(
            prompt = prompt,
            case = case,
            run = run,
            questionFirstTry = askCalls == 1 && questions.valid,
            questions = questions,
            askMs = askMs,
            resultsFirstTry = client.replies.size == 1 && results.valid,
            results = results,
            resultsMs = resultsMs,
            offShortlist = offShortlist,
            shortlist = candidates.map(::evalPick),
            picks = picks,
            claims = reasonClaims + surfaceClaims(results.wording, picks).map { "screen:$it" },
            reasons = explanation?.lines.orEmpty().map { "${byId[it.listingId]?.name}: ${it.text}" },
        )
    }

    private fun evalPick(candidate: ListingCandidate) = EvalPick(candidate.name, candidate.notes, candidate.price)

    /** Every seed fragrance in every seed fill, priced as the dev-seed route prices them. */
    private fun seedCatalogue(): PriceRange {
        initListingTestDatabase()
        val seller = seedUser("seller")
        val now = Clock.System.now().toLocalDateTime(TimeZone.UTC)
        val prices =
            seedFragrances.flatMap { seed ->
                seedFills.map { fill ->
                    val price =
                        if (fill.kind == ListingKind.DECANT) {
                            seed.price
                                .toBigDecimal()
                                .multiply(fill.nominalMl.toBigDecimal())
                                .divide(SEED_PRICED_BOTTLE_ML.toBigDecimal(), 2, RoundingMode.HALF_UP)
                        } else {
                            seed.price.toBigDecimal()
                        }
                    transaction {
                        val fragrance =
                            FragrancesTable
                                .insertAndGetId {
                                    it[sellerId] = seller
                                    it[name] = seed.name
                                    it[brand] = seed.brand
                                    it[FragrancesTable.price] = price
                                    it[condition] = FragranceCondition.NEW
                                    it[createdAt] = now
                                }.value
                        FragranceNotesTable.batchInsert(seed.notes.typed()) { (note, type) ->
                            this[FragranceNotesTable.fragranceId] = fragrance
                            this[FragranceNotesTable.note] = note
                            this[FragranceNotesTable.noteType] = type
                        }
                        ListingsTable.insert {
                            it[sellerId] = seller
                            it[fragranceId] = fragrance
                            it[ListingsTable.price] = price
                            it[condition] = FragranceCondition.NEW
                            it[kind] = fill.kind.name
                            it[nominalSizeMl] = fill.nominalMl
                            it[remainingMl] = fill.remainingMl
                            it[createdAt] = now
                        }
                    }
                    price.toDouble()
                }
            }
        return PriceRange(prices.min(), prices.max())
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
            // Only a valid layout's wording reaches the shopper.
            ifRight = { Screen(true, "", shapeOf(it), wordingOf(raw).joinToString(" | ")) },
        )
    }

    private fun failed(error: AppError?) =
        Screen(
            false,
            (error as? AppError.AgentError.InvalidOutput)?.reason
                ?: error?.let { it::class.simpleName }
                ?: "no shortlist",
            "",
        )

    private fun wordingOf(element: JsonElement): List<String> =
        when (element) {
            is JsonArray -> element.flatMap(::wordingOf)
            is JsonObject ->
                element.entries.flatMap { (key, value) ->
                    if (key == "text" && value is JsonPrimitive && value.isString) {
                        listOf(value.content)
                    } else {
                        wordingOf(value)
                    }
                }
            else -> emptyList()
        }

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

    private fun runRow(
        run: Run,
        model: String,
    ) = listOf(
        run.prompt,
        quoted(run.case.query),
        run.run,
        run.questionFirstTry,
        !run.questions.valid,
        quoted(run.questions.problem),
        quoted(run.questions.shape),
        run.askMs,
        run.resultsFirstTry,
        !run.results.valid,
        quoted(run.results.problem),
        quoted(run.results.shape),
        run.resultsMs,
        run.overBudget,
        run.offShortlist,
        run.shortlist.size,
        quoted(run.picks.joinToString("; ") { it.name }),
        run.expectedAvailable ?: "",
        run.expectedPicked ?: "",
        run.allExpected ?: "",
        quoted(run.claims.joinToString("; ")),
        quoted(run.results.wording),
        quoted(run.reasons.joinToString(" | ")),
        model,
    ).joinToString(",")

    private fun summaryRow(runs: List<Run>): String {
        val case = runs.first().case
        val fallbacks =
            runs
                .flatMap { run ->
                    listOf("question" to run.questions, "results" to run.results)
                        .filterNot { it.second.valid }
                        .map { "${it.first}: ${it.second.problem}" }
                }.groupingBy { it }
                .eachCount()
        // A run with no results call has no results latency to count.
        val times =
            runs
                .flatMap {
                    listOfNotNull(
                        it.askMs,
                        it.resultsMs.takeIf { _ ->
                            it.picks.isNotEmpty()
                        },
                    )
                }.sorted()

        fun ofRuns(count: (Run) -> Boolean) = "${runs.count(count)}/${runs.size}"
        val checked = case.expected != null
        return listOf(
            runs.first().prompt,
            quoted(case.query),
            ofRuns { it.questionFirstTry },
            ofRuns { it.resultsFirstTry },
            ofRuns { !it.questions.valid },
            ofRuns { !it.results.valid },
            quoted(fallbacks.entries.joinToString("; ") { "${it.key} x${it.value}" }),
            ofRuns { it.claims.isNotEmpty() },
            if (checked) ofRuns { it.expectedPicked == true } else "",
            if (checked) ofRuns { it.allExpected == true } else "",
            if (checked) ofRuns { it.expectedAvailable == true } else "",
            case.everyPick,
            times[times.size / 2],
            times.last(),
            ofRuns { it.overBudget },
        ).joinToString(",")
    }

    private fun write(
        name: String,
        header: String,
        rows: List<String>,
    ) {
        val out = File("build/eval/$name")
        out.parentFile.mkdirs()
        out.writeText((listOf(header) + rows).joinToString("\n") + "\n")
        println("EVAL_CSV ${out.absolutePath}")
    }

    private fun quoted(text: String) = "\"${text.replace("\"", "\"\"").replace("\n", " ")}\""

    private companion object {
        val pickedId = Regex(""""listingId"\s*:\s*(\d+)""")
        const val RUNS = 5
        const val PARALLEL = 2
        const val BUDGET_MS = 12_000
        const val NANOS_PER_MS = 1_000_000
        const val RUN_HEADER =
            "id,query,run,question_layout_valid_first_try,question_fallback,question_problem,question_components," +
                "ask_latency_ms,results_layout_valid_first_try,results_fallback,results_problem," +
                "results_components,results_latency_ms,over_12s,shortlist_ids_rejected,shortlist_size,picks," +
                "expected_in_shortlist,expected_in_picks,all_picks_expected,ungrounded_claims,screen_wording," +
                "reasons,model"
        const val SUMMARY_HEADER =
            "id,query,question_valid_first_try,results_valid_first_try,question_fallbacks,results_fallbacks," +
                "fallback_reasons,runs_with_ungrounded_claims,runs_with_expected_pick,runs_with_all_picks_expected," +
                "runs_with_expected_in_shortlist,needs_every_pick,median_latency_ms,max_latency_ms,runs_over_12s"
    }
}

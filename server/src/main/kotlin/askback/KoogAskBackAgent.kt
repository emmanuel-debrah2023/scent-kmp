package askback

import agent.AgentLlm
import ai.koog.http.client.KoogHttpClientException
import ai.koog.prompt.Prompt
import ai.koog.prompt.executor.clients.LLMClient
import ai.koog.prompt.executor.clients.LLMClientException
import ai.koog.prompt.llm.LLMCapability
import ai.koog.prompt.llm.LLModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import org.scent.project.domain.error.AppError
import org.scent.project.domain.util.Either
import org.scent.project.domain.util.Result
import org.scent.project.domain.util.asLeft
import org.scent.project.domain.util.asRight
import preferences.ListingCandidate
import preferences.NoteVocabulary
import preferences.PreferenceQuestionPlanner
import preferences.PriceRange
import preferences.ScentPreferences
import preferences.StatedScent
import preferences.with
import java.io.IOException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private const val HTTP_TOO_MANY_REQUESTS = 429
private const val MAX_ATTEMPTS = 2
private val replyJson =
    Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

/**
 * Asks a model (through OpenRouter, or a local Ollama) and returns only what [AskBackValidator]
 * accepts. A provider failure is returned as an [AppError.AgentError], never thrown. One retry on
 * a bad answer, passing back the rule it broke; never a retry on a provider failure, because a
 * rate limit gets worse when hammered. Every model call, retries included, first takes one call
 * from [quota], so a caller over the limit never reaches the model.
 */
class KoogAskBackAgent(
    private val llm: AgentLlm,
    private val modelId: String,
    private val vocabulary: NoteVocabulary,
    private val quota: AskQuota,
    private val timeout: Duration = 20.seconds,
    private val layoutMode: LayoutMode = LayoutMode.PLANNER,
) : AskBackAgent {
    private val composes = layoutMode == LayoutMode.AGENT_COMPOSED

    override suspend fun ask(
        callerId: Int,
        query: String,
        priceRange: PriceRange?,
        stated: StatedScent,
    ): Result<AskBack> {
        val askable = PreferenceQuestionPlanner.plan(ScentPreferences().with(stated), priceRange).map { it.id }
        return converse(
            callerId = callerId,
            build = { feedback -> AskBackPrompts.ask(query, askable, feedback, layoutMode) },
            accept = { text ->
                decode<AskBackOutput>(text).flatMap { output ->
                    AskBackValidator.toAskBack(output, query, priceRange, stated).map {
                        val layout = if (composes) output.components ?: JsonNull else null
                        it.copy(wordedBy = WordedBy.MODEL, components = layout)
                    }
                }
            },
        )
    }

    override suspend fun explain(
        callerId: Int,
        preferences: ScentPreferences,
        candidates: List<ListingCandidate>,
        question: String?,
    ): Result<Explanation> {
        if (candidates.isEmpty()) return Explanation(candidates, emptyList()).asRight()
        val notes =
            when (val loaded = vocabulary.notes()) {
                is Either.Left -> return loaded
                is Either.Right -> loaded.value
            }
        return if (composes) {
            compose(callerId, preferences, candidates, question, notes)
        } else {
            converse(
                callerId = callerId,
                build = { feedback -> AskBackPrompts.explain(candidates, feedback) },
                accept = { text ->
                    decode<WhyOutput>(text)
                        .flatMap { AskBackValidator.toWhyLines(it, candidates, notes) }
                        .map { lines -> Explanation(candidates, lines.byModel()) }
                },
            )
        }
    }

    private suspend fun compose(
        callerId: Int,
        preferences: ScentPreferences,
        shortlist: List<ListingCandidate>,
        question: String?,
        notes: Set<String>,
    ): Result<Explanation> {
        val byListing = shortlist.associateBy { it.listingId }
        return converse(
            callerId = callerId,
            build = { feedback -> AskBackPrompts.results(shortlist, preferences, question, feedback) },
            accept = { text ->
                decode<ComposedResultsOutput>(text).flatMap { output ->
                    AskBackValidator.toPicks(output, shortlist, notes).map { lines ->
                        Explanation(
                            lines.map { byListing.getValue(it.listingId) },
                            lines.byModel(),
                            output.components ?: JsonNull,
                        )
                    }
                }
            },
        )
    }

    private fun List<WhyLine>.byModel() = map { it.copy(wordedBy = WordedBy.MODEL) }

    private suspend fun <T> converse(
        callerId: Int,
        build: (String?) -> Prompt,
        accept: (String) -> Result<T>,
    ): Result<T> {
        val client =
            when (llm) {
                is AgentLlm.NotConfigured -> return AppError.AgentError.NotConfigured().asLeft()
                is AgentLlm.Configured -> llm.client
            }
        var feedback: String? = null
        repeat(MAX_ATTEMPTS) {
            val text =
                when (val reply = call(callerId, client, build(feedback))) {
                    is Either.Left -> return reply
                    is Either.Right -> reply.value
                }
            when (val verdict = accept(text)) {
                is Either.Right -> return verdict
                is Either.Left -> feedback = (verdict.value as? AppError.AgentError.InvalidOutput)?.reason
            }
        }
        return AppError.AgentError.InvalidOutput(feedback ?: "answer was not accepted").asLeft()
    }

    // The quota is taken outside the try: inside it, a failure there could be caught below and
    // reported as Unavailable.
    private suspend fun call(
        callerId: Int,
        client: LLMClient,
        prompt: Prompt,
    ): Result<String> {
        when (val taken = quota.take(callerId)) {
            is Either.Left -> return taken
            is Either.Right -> Unit
        }
        val model = LLModel(client.llmProvider(), modelId, listOf(LLMCapability.Completion))
        return try {
            withTimeoutOrNull(timeout) { client.execute(prompt, model).textContent() }
                ?.asRight()
                ?: AppError.AgentError.TimedOut().asLeft()
        } catch (e: CancellationException) {
            // First, because on the JVM this is an IllegalStateException, and it must keep cancelling.
            throw e
        } catch (e: LLMClientException) {
            unavailable(e)
        } catch (e: KoogHttpClientException) {
            unavailable(e)
        } catch (e: IOException) {
            unavailable(e)
        } catch (e: IllegalArgumentException) {
            // An empty reply trips Koog's require, and a reply it cannot decode throws a
            // SerializationException, which is one of these. Both sit outside its clients' own try.
            unavailable(e)
        } catch (e: IllegalStateException) {
            // Koog's check on the shape of a reply, also outside its clients' own try.
            unavailable(e)
        }
    }

    // The status comes from the typed field, never from the message text. The cause is dropped on
    // purpose: Koog puts the provider's error body in the message, and it must not reach logs.
    private fun unavailable(error: Throwable): Result<Nothing> {
        val status =
            generateSequence(
                error,
            ) { it.cause }.filterIsInstance<KoogHttpClientException>().firstOrNull()?.statusCode
        return if (status == HTTP_TOO_MANY_REQUESTS) {
            AppError.AgentError.RateLimited().asLeft()
        } else {
            AppError.AgentError.Unavailable(status).asLeft()
        }
    }

    private inline fun <reified T> decode(text: String): Result<T> {
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start < 0 || end <= start) return AppError.AgentError.InvalidOutput("reply has no JSON object").asLeft()
        return try {
            replyJson.decodeFromString<T>(text.substring(start, end + 1)).asRight()
        } catch (ignored: SerializationException) {
            AppError.AgentError.InvalidOutput("reply is not the expected JSON").asLeft()
        }
    }
}

package routing

import askback.AskBackAgent
import askback.withoutPersonalDetails
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receiveText
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import org.scent.project.data.remote.a2ui.A2UI_VERSION
import org.scent.project.data.remote.a2ui.A2uiClientMessage
import org.scent.project.data.remote.a2ui.A2uiJson
import org.scent.project.data.remote.a2ui.A2uiMessageBatch
import org.scent.project.data.remote.a2ui.A2uiServerMessage
import org.scent.project.data.remote.a2ui.AskSurfaceRequest
import org.scent.project.data.remote.a2ui.catalog.ScentAction
import org.scent.project.data.remote.dto.ErrorResponse
import org.scent.project.domain.error.AppError
import org.scent.project.domain.util.Result
import org.scent.project.domain.util.asLeft
import org.scent.project.domain.util.asRight
import plugins.requireUserId
import preferences.ListingCandidateSource
import preferences.NoteVocabulary
import preferences.ScentPreferences
import preferences.StatedScent
import preferences.activeListingPriceRange
import surfaces.AnswerContext
import surfaces.AskLayout
import surfaces.AskSurfaceBuilder
import surfaces.AskSurfaceId
import surfaces.MAX_QUERY_LENGTH
import surfaces.PlannerLayout

/**
 * The ask-back surface. Stateless: POST /ask mints a surface id and returns the first messages, and
 * POST /ask/actions answers an action on that surface from the answers the client echoes back, which
 * are re-validated every time. Both need a signed-in user, whose id the agent counts each model
 * call against.
 */
fun Route.askSurfaceRoutes(
    agent: AskBackAgent,
    candidates: ListingCandidateSource,
    newSurfaceId: () -> String = AskSurfaceId::new,
    layout: AskLayout = PlannerLayout,
    notes: NoteVocabulary = NoteVocabulary { emptySet<String>().asRight() },
) {
    val ask = AskServices(agent, candidates, layout, notes)
    authenticate("auth-jwt") {
        route("/api/v1/surfaces/ask") {
            post {
                respondBatch(call) {
                    startSurface(call.requireUserId(), call.receiveText(), ask, newSurfaceId())
                }
            }
            post("/actions") {
                respondBatch(call) { answerAction(call.requireUserId(), call.receiveText(), ask) }
            }
        }
    }
}

private suspend fun respondBatch(
    call: ApplicationCall,
    build: suspend () -> Result<List<A2uiServerMessage>>,
) {
    val result = build()
    val messages = result.getOrNull()
    if (messages != null) {
        call.respondText(A2uiJson.encodeToString(A2uiMessageBatch(messages)), ContentType.Application.Json)
    } else {
        val error = requireNotNull(result.leftOrNull())
        call.respond(error.toAskStatus(), ErrorResponse(error.toAskMessage()))
    }
}

private data class AskServices(
    val agent: AskBackAgent,
    val candidates: ListingCandidateSource,
    val layout: AskLayout,
    val notes: NoteVocabulary,
)

private suspend fun startSurface(
    callerId: Int,
    body: String,
    ask: AskServices,
    surfaceId: String,
): Result<List<A2uiServerMessage>> {
    val query = decode<AskSurfaceRequest>(body).getOrNull()?.query?.trim()
    return when {
        query.isNullOrEmpty() -> invalid("query")
        query.length > MAX_QUERY_LENGTH -> invalid("query")
        else -> askAbout(callerId, query, ask, surfaceId)
    }
}

private suspend fun askAbout(
    callerId: Int,
    query: String,
    ask: AskServices,
    surfaceId: String,
): Result<List<A2uiServerMessage>> =
    activeListingPriceRange(callerId).flatMap { range ->
        ask.notes.notes().flatMap { vocabulary ->
            val stated = StatedScent.from(query, vocabulary)
            ask.agent.ask(callerId, query, range, stated).flatMap { askBack ->
                val question = query.withoutPersonalDetails()
                if (askBack.questions.isEmpty()) {
                    ask.resultsFor(callerId, surfaceId, true, askBack.preferences, question)
                } else {
                    val planned = AskSurfaceBuilder.initial(surfaceId, askBack)
                    ask.layout.compose(planned, askBack.components, question).asRight()
                }
            }
        }
    }

private suspend fun answerAction(
    callerId: Int,
    body: String,
    ask: AskServices,
): Result<List<A2uiServerMessage>> {
    val message = decode<A2uiClientMessage>(body).getOrNull()
    val action = message?.action
    val surfaceId = action?.surfaceId
    val name = ScentAction.fromWireName(action?.name)
    return when {
        message?.version != A2UI_VERSION -> invalid("version")
        action == null || !AskSurfaceId.isValid(surfaceId) || surfaceId == null -> invalid("surfaceId")
        // A client-handled name (open_listing) is never answered here; the app navigates on its own.
        name == null || name.handledOnClient -> invalid("action")
        else -> ask.answer(callerId, surfaceId, name, action.context)
    }
}

private suspend fun AskServices.answer(
    callerId: Int,
    surfaceId: String,
    name: ScentAction,
    context: JsonObject?,
): Result<List<A2uiServerMessage>> =
    activeListingPriceRange(callerId).flatMap { range ->
        notes
            .notes()
            .flatMap { vocabulary -> AnswerContext.parse(context, range, vocabulary) }
            .flatMap { preferences ->
                AnswerContext.question(context).flatMap { question ->
                    when (name) {
                        ScentAction.EDIT_ANSWERS -> {
                            val planned = AskSurfaceBuilder.edit(surfaceId, preferences, range)
                            layout.compose(planned, null, question).asRight()
                        }
                        ScentAction.ANSWER_QUESTIONS ->
                            resultsFor(callerId, surfaceId, false, preferences, question)
                        ScentAction.OPEN_LISTING -> invalid("action")
                        // TODO(feature/ask-provenance-note-server): retry_ask and rate_reasons are in the
                        //  allowlist so the app can send them, but nothing answers them yet. Safe while the
                        //  builder sends no ProvenanceNote, since only a note carries either action.
                        ScentAction.RETRY_ASK,
                        ScentAction.RATE_REASONS,
                        -> invalid("action")
                    }
                }
            }
    }

private suspend fun AskServices.resultsFor(
    callerId: Int,
    surfaceId: String,
    create: Boolean,
    preferences: ScentPreferences,
    question: String?,
): Result<List<A2uiServerMessage>> =
    candidates.find(preferences, callerId).flatMap { found ->
        agent.explain(callerId, preferences, found, question).map { why ->
            val planned = AskSurfaceBuilder.results(surfaceId, create, preferences, why.shown, why.lines)
            layout.compose(planned, why.components, question)
        }
    }

private inline fun <reified T> decode(body: String): Result<T> =
    try {
        A2uiJson.decodeFromString<T>(body).asRight()
    } catch (ignored: SerializationException) {
        AppError.ValidationError.InvalidInput("body").asLeft()
    } catch (ignored: IllegalArgumentException) {
        AppError.ValidationError.InvalidInput("body").asLeft()
    }

private fun invalid(field: String): Result<Nothing> = AppError.ValidationError.InvalidInput(field).asLeft()

// Expected failures are never a 500: bad input is the caller's, storage and the assistant are ours.
private fun AppError.toAskStatus(): HttpStatusCode =
    when (this) {
        is AppError.ValidationError -> HttpStatusCode.BadRequest
        is AppError.StorageError, is AppError.AgentError -> HttpStatusCode.ServiceUnavailable
        else -> HttpStatusCode.InternalServerError
    }

private fun AppError.toAskMessage(): String =
    when (this) {
        is AppError.ValidationError.InvalidInput -> "Invalid $fieldName"
        is AppError.ValidationError -> "Invalid request"
        else -> "The assistant is unavailable right now. Please try again shortly"
    }

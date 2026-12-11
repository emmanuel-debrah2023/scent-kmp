package org.scent.project.data.repository

import io.ktor.http.HttpStatusCode
import kotlinx.serialization.SerializationException
import org.scent.project.data.local.TokenStorage
import org.scent.project.data.mapper.A2uiMessageMapper.toClientMessage
import org.scent.project.data.mapper.A2uiMessageMapper.toSurfaceMessages
import org.scent.project.data.remote.a2ui.A2uiJson
import org.scent.project.data.remote.a2ui.A2uiMessageBatch
import org.scent.project.data.remote.api.AskSurfaceApi
import org.scent.project.domain.error.AppError
import org.scent.project.domain.repository.AskSurfaceRepository
import org.scent.project.domain.surface.SurfaceAction
import org.scent.project.domain.surface.SurfaceMessage
import org.scent.project.domain.util.Result
import org.scent.project.domain.util.asLeft

class AskSurfaceRepositoryImpl(
    private val api: AskSurfaceApi,
    private val tokenStorage: TokenStorage,
) : AskSurfaceRepository {
    override suspend fun ask(query: String): Result<List<SurfaceMessage>> =
        call("query") { token -> api.ask(token, query) }

    override suspend fun sendAction(action: SurfaceAction): Result<List<SurfaceMessage>> =
        call("action") { token -> api.sendAction(token, action.toClientMessage()) }

    private suspend fun call(
        field: String,
        request: suspend (token: String) -> String,
    ): Result<List<SurfaceMessage>> {
        val token =
            tokenStorage.getToken().getOrNull()
                ?: return AppError.AuthError.Unauthorized().asLeft()

        return safeApiCall(onHttpError = { status -> statusError(status, field) }) {
            decode(request(token))
        }
    }

    private fun statusError(
        status: Int,
        field: String,
    ): Result<List<SurfaceMessage>> =
        when (status) {
            HttpStatusCode.BadRequest.value -> AppError.ValidationError.InvalidInput(field)
            HttpStatusCode.Unauthorized.value -> AppError.AuthError.Unauthorized()
            HttpStatusCode.ServiceUnavailable.value -> AppError.AgentError.Unavailable(statusCode = status)
            else -> AppError.NetworkError.ServerError(statusCode = status)
        }.asLeft()

    private fun decode(body: String): Result<List<SurfaceMessage>> =
        try {
            A2uiJson.decodeFromString<A2uiMessageBatch>(body).toSurfaceMessages()
        } catch (e: SerializationException) {
            AppError.NetworkError.ParseError(cause = e).asLeft()
        } catch (e: IllegalArgumentException) {
            AppError.NetworkError.ParseError(cause = e).asLeft()
        }
}

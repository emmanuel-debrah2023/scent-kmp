package org.scent.project.data.repository

import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.url
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import org.scent.project.data.remote.a2ui.A2uiJson
import org.scent.project.data.remote.api.AskSurfaceApiImpl
import org.scent.project.domain.error.AppError
import org.scent.project.domain.surface.SurfaceAction
import org.scent.project.domain.surface.SurfaceMessage
import org.scent.project.fakes.FakeTokenStorage
import org.scent.project.fakes.MOCK_BASE_URL
import org.scent.project.fakes.MockHttp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** A real [AskSurfaceApiImpl] over a scripted engine, so each status goes through the app's client defaults. */
class AskSurfaceRepositoryImplTest {
    private val http = MockHttp()
    private val storage = FakeTokenStorage().apply { storedToken = "tok" }
    private val repo =
        AskSurfaceRepositoryImpl(
            api = AskSurfaceApiImpl(httpClient = http.client, baseUrl = MOCK_BASE_URL),
            tokenStorage = storage,
        )

    private val action =
        SurfaceAction(
            name = "answer_questions",
            surfaceId = "ask-1",
            sourceComponentId = "submit",
            timestamp = "2026-10-19T10:00:00Z",
            context = buildJsonObject { put("intent", "gift") },
        )

    @Test
    fun `ask returns Unauthorized without calling the api when no token`() =
        runTest {
            storage.storedToken = null

            val result = repo.ask("a gift")

            assertIs<AppError.AuthError.Unauthorized>(result.leftOrNull())
            assertTrue(http.requests.isEmpty())
        }

    @Test
    fun `sendAction returns Unauthorized without calling the api when no token`() =
        runTest {
            storage.storedToken = null

            assertIs<AppError.AuthError.Unauthorized>(repo.sendAction(action).leftOrNull())
            assertTrue(http.requests.isEmpty())
        }

    @Test
    fun `ask maps 400 to InvalidInput`() =
        runTest {
            http.replyWith(HttpStatusCode.BadRequest)

            assertIs<AppError.ValidationError.InvalidInput>(repo.ask("a gift").leftOrNull())
        }

    @Test
    fun `ask maps 401 to Unauthorized`() =
        runTest {
            http.replyWith(HttpStatusCode.Unauthorized)

            assertIs<AppError.AuthError.Unauthorized>(repo.ask("a gift").leftOrNull())
        }

    @Test
    fun `ask maps 503 to AgentError Unavailable carrying the status`() =
        runTest {
            http.replyWith(HttpStatusCode.ServiceUnavailable)

            val error = repo.ask("a gift").leftOrNull()

            assertIs<AppError.AgentError.Unavailable>(error)
            assertEquals(503, error.statusCode)
        }

    @Test
    fun `ask maps any other non-2xx status to ServerError`() =
        runTest {
            http.replyWith(HttpStatusCode.InternalServerError)

            val error = repo.ask("a gift").leftOrNull()

            assertIs<AppError.NetworkError.ServerError>(error)
            assertEquals(500, error.statusCode)
        }

    @Test
    fun `sendAction maps statuses the same way`() =
        runTest {
            http.replyWith(HttpStatusCode.ServiceUnavailable)

            assertIs<AppError.AgentError.Unavailable>(repo.sendAction(action).leftOrNull())
        }

    @Test
    fun `sendAction names the action as the invalid field on 400`() =
        runTest {
            http.replyWith(HttpStatusCode.BadRequest)

            val error = repo.sendAction(action).leftOrNull()

            assertIs<AppError.ValidationError.InvalidInput>(error)
            assertEquals("action", error.fieldName)
        }

    @Test
    fun `ask returns ParseError when a 2xx body is not a batch`() =
        runTest {
            http.replyWith(HttpStatusCode.OK, "not json")

            assertIs<AppError.NetworkError.ParseError>(repo.ask("a gift").leftOrNull())
        }

    @Test
    fun `ask returns a rejection when the 2xx body has no messages`() =
        runTest {
            http.replyWith(HttpStatusCode.OK, "{}")

            assertIs<AppError.SurfaceError.Invalid>(repo.ask("a gift").leftOrNull())
        }

    @Test
    fun `ask returns NoConnection on IOException`() =
        runTest {
            http.reply = { throw IOException("offline") }

            assertIs<AppError.NetworkError.NoConnection>(repo.ask("a gift").leftOrNull())
        }

    @Test
    fun `ask returns Timeout when the request times out`() =
        runTest {
            http.reply =
                { throw HttpRequestTimeoutException(HttpRequestBuilder().apply { url("https://example.test") }) }

            assertIs<AppError.NetworkError.Timeout>(repo.ask("a gift").leftOrNull())
        }

    @Test
    fun `ask returns Timeout when the server stays silent past the socket timeout`() =
        runTest {
            http.reply = { throw SocketTimeoutException("read timed out") }

            assertIs<AppError.NetworkError.Timeout>(repo.ask("a gift").leftOrNull())
        }

    @Test
    fun `ask decodes a 2xx batch into surface messages and sends the token and query`() =
        runTest {
            http.replyWith(
                HttpStatusCode.OK,
                """{"messages":[
                    {"version":"v0.9","createSurface":{"surfaceId":"ask-1","catalogId":"scent/v1"}},
                    {"version":"v0.9","deleteSurface":{"surfaceId":"ask-0"}}
                ]}""",
            )

            val result = repo.ask("a gift")

            assertEquals(
                listOf(SurfaceMessage.Create("ask-1", "scent/v1"), SurfaceMessage.Delete("ask-0")),
                result.getOrNull(),
            )
            assertEquals("Bearer tok", http.requests.single().headers[HttpHeaders.Authorization])
            assertEquals(JsonPrimitive("a gift"), A2uiJson.parseToJsonElement(http.lastBody).jsonObject["query"])
        }

    @Test
    fun `sendAction sends the action as a one-key client envelope`() =
        runTest {
            http.replyWith(HttpStatusCode.OK, """{"messages":[]}""")

            repo.sendAction(action)

            val sent = A2uiJson.parseToJsonElement(http.lastBody)
            assertEquals(setOf("version", "action"), sent.jsonObject.keys)
            val sentAction = sent.jsonObject.getValue("action").jsonObject
            assertEquals(JsonPrimitive("ask-1"), sentAction["surfaceId"])
            assertEquals(JsonPrimitive("answer_questions"), sentAction["name"])
        }
}

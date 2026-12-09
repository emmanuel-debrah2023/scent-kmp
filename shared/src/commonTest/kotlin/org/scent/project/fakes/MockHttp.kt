package org.scent.project.fakes

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import org.scent.project.data.remote.installScentDefaults

/**
 * An [HttpClient] with the app's real defaults (expectSuccess, JSON, timeouts) over a scripted engine,
 * so a test exercises real HTTP statuses without opening a socket. Every request is recorded.
 */
class MockHttp(
    var reply: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData = { respondJson("{}") },
) {
    val requests = mutableListOf<HttpRequestData>()

    val client =
        HttpClient(
            MockEngine { request ->
                requests += request
                reply(request)
            },
        ) { installScentDefaults(isDebug = false) }

    /** Answers every request with [status] and a JSON [body]. */
    fun replyWith(
        status: HttpStatusCode,
        body: String = """{"error":"scripted"}""",
    ) {
        reply = { respondJson(body, status) }
    }

    /** The JSON body of the last request. */
    val lastBody: String
        get() = (requests.last().body as TextContent).text
}

fun MockRequestHandleScope.respondJson(
    body: String,
    status: HttpStatusCode = HttpStatusCode.OK,
): HttpResponseData = respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))

const val MOCK_BASE_URL = "http://test"

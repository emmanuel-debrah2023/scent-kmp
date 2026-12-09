package org.scent.project.data.repository

import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.ResponseException
import kotlinx.coroutines.CancellationException
import kotlinx.io.IOException
import kotlinx.serialization.SerializationException
import org.scent.project.domain.error.AppError
import org.scent.project.domain.util.Result
import org.scent.project.domain.util.asLeft

/**
 * Wraps an API call with consistent exception-to-[AppError] mapping.
 *
 * @param onHttpError Called when a [ResponseException] is caught; receives the HTTP status
 *   code and returns the appropriate [Result].
 * @param block The suspend lambda that performs the actual API call and returns a [Result].
 */
suspend fun <T> safeApiCall(
    onHttpError: suspend (statusCode: Int) -> Result<T>,
    block: suspend () -> Result<T>,
): Result<T> =
    try {
        block()
    } catch (e: ResponseException) {
        onHttpError(e.response.status.value)
    } catch (e: HttpRequestTimeoutException) {
        AppError.NetworkError.Timeout(cause = e).asLeft()
    } catch (e: SocketTimeoutException) {
        AppError.NetworkError.Timeout(cause = e).asLeft()
    } catch (e: ConnectTimeoutException) {
        AppError.NetworkError.Timeout(cause = e).asLeft()
    } catch (e: IOException) {
        // TODO(fix/ktor-client-error-handling): a refused connection (device online, server not
        //  listening) lands here too, so Ask and Marketplace say "You are offline". Safe while production
        //  fronts the server with Render's proxy, which answers 502/503 (ServerError) when the app is down.
        AppError.NetworkError.NoConnection(cause = e).asLeft()
    } catch (e: SerializationException) {
        AppError.NetworkError.ParseError(cause = e).asLeft()
    } catch (e: CancellationException) {
        // Cancellation is the caller leaving, not a failure: mapping it to a Left would let a cancelled
        // round trip write its error over whatever replaced it.
        throw e
    } catch (e: Exception) {
        AppError.Unknown(message = e.message ?: "An unexpected error occurred", cause = e).asLeft()
    }

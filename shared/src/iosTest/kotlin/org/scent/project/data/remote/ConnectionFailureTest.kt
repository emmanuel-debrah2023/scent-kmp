package org.scent.project.data.remote

import io.ktor.client.engine.darwin.DarwinHttpRequestException
import kotlinx.coroutines.test.runTest
import org.scent.project.data.repository.safeApiCall
import org.scent.project.domain.error.AppError
import org.scent.project.domain.util.asLeft
import platform.Foundation.NSError
import platform.Foundation.NSURLErrorCannotConnectToHost
import platform.Foundation.NSURLErrorDomain
import platform.Foundation.NSURLErrorNotConnectedToInternet
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ConnectionFailureTest {
    private fun darwinFailure(code: Long) =
        DarwinHttpRequestException(NSError.errorWithDomain(NSURLErrorDomain, code, null))

    // NSURLSession's shape for "device online, nothing listening on the port".
    @Test
    fun `a host that cannot be connected to counts as refused`() {
        assertTrue(darwinFailure(NSURLErrorCannotConnectToHost).isConnectionRefused())
    }

    @Test
    fun `no internet connection does not count as refused`() {
        assertFalse(darwinFailure(NSURLErrorNotConnectedToInternet).isConnectionRefused())
    }

    @Test
    fun `safeApiCall maps a refused connection to ServerUnreachable`() =
        runTest {
            val result =
                safeApiCall<String>(onHttpError = { AppError.Unknown().asLeft() }) {
                    throw darwinFailure(NSURLErrorCannotConnectToHost)
                }

            assertIs<AppError.NetworkError.ServerUnreachable>(result.leftOrNull())
        }

    @Test
    fun `safeApiCall still maps no internet connection to NoConnection`() =
        runTest {
            val result =
                safeApiCall<String>(onHttpError = { AppError.Unknown().asLeft() }) {
                    throw darwinFailure(NSURLErrorNotConnectedToInternet)
                }

            assertIs<AppError.NetworkError.NoConnection>(result.leftOrNull())
        }
}

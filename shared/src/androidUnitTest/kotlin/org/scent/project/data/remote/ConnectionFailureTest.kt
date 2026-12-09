package org.scent.project.data.remote

import kotlinx.coroutines.test.runTest
import org.scent.project.data.repository.safeApiCall
import org.scent.project.domain.error.AppError
import org.scent.project.domain.util.asLeft
import java.net.ConnectException
import java.net.UnknownHostException
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ConnectionFailureTest {
    // OkHttp's shape for "device online, nothing listening on the port".
    @Test
    fun `a refused connection counts as refused`() {
        assertTrue(ConnectException("Failed to connect to /10.0.2.2:8080").isConnectionRefused())
    }

    // Offline, the host name does not resolve: that is no connection, not a refusal.
    @Test
    fun `an unresolved host does not count as refused`() {
        assertFalse(UnknownHostException("Unable to resolve host").isConnectionRefused())
    }

    @Test
    fun `safeApiCall maps a refused connection to ServerUnreachable`() =
        runTest {
            val result =
                safeApiCall<String>(onHttpError = { AppError.Unknown().asLeft() }) {
                    throw ConnectException("Failed to connect to /10.0.2.2:8080")
                }

            assertIs<AppError.NetworkError.ServerUnreachable>(result.leftOrNull())
        }

    @Test
    fun `safeApiCall still maps an unresolved host to NoConnection`() =
        runTest {
            val result =
                safeApiCall<String>(onHttpError = { AppError.Unknown().asLeft() }) {
                    throw UnknownHostException("Unable to resolve host")
                }

            assertIs<AppError.NetworkError.NoConnection>(result.leftOrNull())
        }
}

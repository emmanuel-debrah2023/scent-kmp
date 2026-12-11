package org.scent.project.data.remote

import io.ktor.client.engine.darwin.DarwinHttpRequestException
import platform.Foundation.NSURLErrorCannotConnectToHost
import platform.Foundation.NSURLErrorDomain

// NSURLSession reports a refused connection as NSURLErrorCannotConnectToHost; offline is
// NSURLErrorNotConnectedToInternet, which stays NoConnection.
internal actual fun Throwable.isConnectionRefused(): Boolean {
    val origin = (this as? DarwinHttpRequestException)?.origin ?: return false
    return origin.domain == NSURLErrorDomain && origin.code == NSURLErrorCannotConnectToHost
}

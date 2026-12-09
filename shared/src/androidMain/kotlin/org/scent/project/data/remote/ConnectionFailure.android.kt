package org.scent.project.data.remote

import java.net.ConnectException

// OkHttp throws ConnectException when the host answered with a refusal; offline it fails earlier, resolving
// the host name (UnknownHostException).
internal actual fun Throwable.isConnectionRefused(): Boolean = this is ConnectException

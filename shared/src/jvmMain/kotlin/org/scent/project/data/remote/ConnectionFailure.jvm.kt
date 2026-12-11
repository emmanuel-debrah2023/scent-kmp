package org.scent.project.data.remote

import java.net.ConnectException

// CIO reports a refused connection as ConnectException, as OkHttp does on Android.
internal actual fun Throwable.isConnectionRefused(): Boolean = this is ConnectException

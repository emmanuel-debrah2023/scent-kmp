package org.scent.project.data.remote

import java.net.ConnectException

// OkHttp throws ConnectException when the host answered with a refusal; offline it fails earlier, resolving
// the host name (UnknownHostException).
// TODO(fix/offline-connect-exception-classification): ConnectException also covers ENETUNREACH, so an offline
//  device that still has the host's address cached reads as ServerUnreachable ("We can't reach Scent", with a
//  retry) instead of offline. Safe while both states offer a retry; telling them apart means matching errno text.
internal actual fun Throwable.isConnectionRefused(): Boolean = this is ConnectException

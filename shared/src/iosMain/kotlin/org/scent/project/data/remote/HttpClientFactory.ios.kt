package org.scent.project.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin

actual fun createHttpClient(isDebug: Boolean): HttpClient = HttpClient(Darwin) { installScentDefaults(isDebug) }

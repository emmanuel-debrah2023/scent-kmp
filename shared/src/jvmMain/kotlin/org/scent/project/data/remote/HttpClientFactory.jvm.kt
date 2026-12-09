package org.scent.project.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO

actual fun createHttpClient(isDebug: Boolean): HttpClient = HttpClient(CIO) { installScentDefaults(isDebug) }

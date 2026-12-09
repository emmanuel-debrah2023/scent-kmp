package org.scent.project.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.engine.okhttp.OkHttpConfig

actual fun createHttpClient(isDebug: Boolean): HttpClient = createOkHttpClient(isDebug)

internal fun createOkHttpClient(
    isDebug: Boolean,
    engineConfig: OkHttpConfig.() -> Unit = {},
): HttpClient =
    HttpClient(OkHttp) {
        engine(engineConfig)
        installScentDefaults(isDebug)
    }

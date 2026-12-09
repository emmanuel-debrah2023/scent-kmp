package org.scent.project.data.remote

import io.ktor.client.HttpClient

// isDebug comes from the app's build type: a library module can't tell a debug app from a release one.
expect fun createHttpClient(isDebug: Boolean): HttpClient

package org.scent.project

import org.scent.project.data.local.TokenStorageFactory
import org.scent.project.data.local.db.ScentDatabaseFactory
import org.scent.project.di.initKoin
import platform.Foundation.NSBundle
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.Platform

// Set per Xcode configuration in iosApp/Configuration/Config.xcconfig and exposed through Info.plist.
private const val API_BASE_URL_KEY = "ScentApiBaseUrl"

@OptIn(ExperimentalNativeApi::class)
fun initKoin() {
    initKoin(
        baseUrl = apiBaseUrl(),
        // The Kotlin framework's build type follows the Xcode configuration (embedAndSign reads $CONFIGURATION).
        isDebug = Platform.isDebugBinary,
        tokenStorageFactory = TokenStorageFactory(),
        databaseFactory = ScentDatabaseFactory(),
    )
}

// No fallback URL: a missing key is a broken build setting, and guessing would point a release build at localhost.
private fun apiBaseUrl(): String {
    val url = NSBundle.mainBundle.objectForInfoDictionaryKey(API_BASE_URL_KEY) as? String
    check(!url.isNullOrBlank()) {
        "$API_BASE_URL_KEY is missing from Info.plist; set SCENT_API_BASE_URL in Config.xcconfig"
    }
    return url
}

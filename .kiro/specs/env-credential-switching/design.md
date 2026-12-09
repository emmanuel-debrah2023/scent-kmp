# Design Document: env-credential-switching

## Overview

The API base URL and a debug flag are the only build-specific values the client needs. Each platform reads them at its entry point and passes them into `initKoin`, which hands them to `sharedModule`. Nothing in `commonMain` or `shared` reads a build setting directly: `shared` is a library, and a library cannot tell whether the app around it is a debug or release build.

```
Android: BuildConfig.API_BASE_URL, BuildConfig.DEBUG  ─┐
                                                       ├─> initKoin(baseUrl, isDebug, ...) ─> sharedModule ─> createHttpClient(isDebug)
iOS: Info.plist ScentApiBaseUrl, Platform.isDebugBinary┘
```

## Android

`composeApp/build.gradle.kts` sets `buildConfigField("String", "API_BASE_URL", ...)` per build type. `ScentApplication` passes `BuildConfig.API_BASE_URL` and `BuildConfig.DEBUG` to `initKoin`.

The cleartext exception for `10.0.2.2` lives in `composeApp/src/debug/`: a manifest overlay sets `android:networkSecurityConfig`, and `res/xml/network_security_config.xml` defines it. It sits in `src/debug` rather than the KMP `src/androidDebug` because AGP 8.10 under KMP silently skips a manifest overlay in `androidDebug`. Release has no config, so Android's default (no cleartext from API 28) applies.

Release enables `isMinifyEnabled` and `isShrinkResources`. `composeApp/proguard-rules.pro` is deliberately near empty: kotlinx.serialization, Room and Ktor ship their own consumer rules, and Koin's DSL uses no reflection. A rule goes in only when a release build or run proves it is needed.

## iOS

`iosApp/Configuration/Config.xcconfig` is the base configuration for both Xcode configurations. It sets `SCENT_API_BASE_URL`, with a `[config=Debug]` override for localhost. `$()` splits the `//` because xcconfig reads it as a comment. `Info.plist` exposes it as `ScentApiBaseUrl`, and `Helper.kt` reads it from the main bundle, failing at launch if it is missing.

The debug flag is `Platform.isDebugBinary`. The Kotlin framework's build type follows the Xcode configuration, because `embedAndSignAppleFrameworkForXcode` reads `$CONFIGURATION`.

## Logging

`installScentDefaults(isDebug)` installs Ktor `Logging` only when `isDebug` is true. `HttpClientFactoryTest` covers both values, so the release case cannot pass merely because logging was never installed.

## Withdrawn design

An earlier version of this spec injected Postgres and Supabase credentials into `BuildConfig` and chose a `DatabaseClient` at runtime. It was never built. It is withdrawn because anything in `BuildConfig` ships in the APK; the client talks only to the Ktor API, which holds the database credentials server side.

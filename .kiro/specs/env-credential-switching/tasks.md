# Implementation Plan: env-credential-switching

Built on branch `fix/release-build-config`.

- [x] 1. Per build type `API_BASE_URL` in `composeApp/build.gradle.kts`, read by `ScentApplication`
- [x] 2. iOS base URL from `Config.xcconfig` through `Info.plist`, read by `Helper.kt` with no fallback
- [x] 3. Move the `10.0.2.2` network security config and its manifest attribute into `composeApp/src/debug`
- [x] 4. Pass `isDebug` from `initKoin` to `installScentDefaults` and install `Logging` only in debug
  - [x] 4.1 `HttpClientFactoryTest`: no `Logging` when `isDebug` is false, `Logging` present when true
- [x] 5. Enable R8 and resource shrinking for release with `proguard-rules.pro`
- [x] 6. Release APK launches and signs in against Render (verified 2026-12-09 with `.maestro/subflows/log-in-through-ui.yaml` on an R8 build signed with the debug key)

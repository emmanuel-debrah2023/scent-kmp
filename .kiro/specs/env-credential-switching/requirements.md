# Requirements Document

## Introduction

The client app needs one environment value per build: the base URL of the Scent API. Debug builds talk to a server on the developer's machine; release builds talk to the deployed server on Render.

This spec replaces an earlier design that put database credentials into Android `BuildConfig` and let the app connect to Postgres or Supabase directly. That design was never built and is withdrawn: `BuildConfig` ships inside the APK and decompiles trivially, so the client holds no secrets and only ever talks to the Ktor API.

## Glossary

- **API base URL**: the scheme, host and port the Ktor client prefixes to every API path.
- **Debug build**: the Android `debug` build type, or the Xcode `Debug` configuration.
- **Release build**: the Android `release` build type, or the Xcode `Release` configuration.

## Requirements

### Requirement 1: API base URL per build

1. WHEN the Android app is built as debug, THE app SHALL use `http://10.0.2.2:8080` (the emulator's alias for the host machine).
2. WHEN the Android app is built as release, THE app SHALL use `https://scent-kmp.onrender.com`.
3. WHEN the iOS app is built in the Debug configuration, THE app SHALL use `http://localhost:8080`.
4. WHEN the iOS app is built in the Release configuration, THE app SHALL use `https://scent-kmp.onrender.com`.
5. IF the iOS app cannot read its base URL from `Info.plist`, THEN it SHALL fail at launch with a message naming the missing key, rather than fall back to a default.

### Requirement 2: Cleartext only in debug

1. THE network security config that permits cleartext HTTP to `10.0.2.2` SHALL be present only in the Android debug build.
2. THE Android release build SHALL ship no network security config, so the platform default (no cleartext) applies.

### Requirement 3: No request logging in release

1. THE Ktor `Logging` plugin SHALL be installed only when the app is a debug build, on every platform.

### Requirement 4: Shrunk release build

1. THE Android release build SHALL enable R8 code shrinking and resource shrinking.
2. THE release build SHALL launch and sign in against the Render server.

### Requirement 5: No secrets in the client

1. THE client build SHALL NOT contain server, database or third-party secrets. The API base URL is the only environment value.

import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.konan.target.HostManager

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
}

// hotswan-compiler instruments every function it can reach — including shared's
// classes — with a runtime interpreter shim that only bootstraps on a live
// device/JVMTI agent. Applying it unconditionally breaks `allTests` on a bare
// JVM. Opt in via -PhotswanEnabled=true (or ORG_GRADLE_PROJECT_hotswanEnabled),
// which the HotSwan IDE plugin sets automatically for its own build/install runs.
if (project.hasProperty("hotswanEnabled")) {
    apply(plugin = "com.github.skydoves.compose.hotswan.compiler")
}

kotlin {
    androidTarget {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
        }
    }

    // Guarded to match :shared and :contracts. The framework link needs Xcode anyway, so
    // these targets are only ever built by the macOS CI job.
    if (HostManager.hostIsMac) {
        listOf(
            iosArm64(),
            iosSimulatorArm64(),
        ).forEach { iosTarget ->
            iosTarget.binaries.framework {
                baseName = "ComposeApp"
                isStatic = true
            }
        }
    }

    sourceSets {
        androidMain.dependencies {
            implementation(compose.preview)
            implementation(libs.androidx.activity.compose)
            implementation(libs.koin.android)
            implementation(libs.ktor.client.okhttp)
            implementation(libs.androidx.media3.exoplayer)
            implementation(libs.androidx.media3.exoplayer.hls)
            implementation(libs.androidx.media3.ui)
        }
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.materialIconsExtended)
            implementation(compose.ui)
            implementation(compose.components.resources)
            implementation("org.jetbrains.compose.ui:ui-tooling-preview:${libs.versions.composeMultiplatform.get()}")
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.kotlinx.serialization.json)

            // Koin DI
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)
            implementation(libs.koin.androidx.compose)

            // Image loading
            implementation(libs.coil.compose)
            implementation(libs.coil.network)

            // Ktor Client
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.kotlinx.json)
            implementation(libs.ktor.client.logging)

            // Shared module
            implementation(projects.shared)
        }
        iosMain.dependencies {
            // NavigationBackHandler for the native left-edge swipe (SystemBackHandler.ios.kt).
            implementation(libs.navigationevent.compose)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.turbine)
            implementation(libs.kotlinx.coroutines.test)
            @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
            implementation(compose.uiTest)
        }
        val androidUnitTest by getting {
            dependencies {
                implementation(libs.kotlin.testJunit)
                implementation(libs.mockk)
                implementation(libs.robolectric)
                implementation(libs.androidx.compose.ui.test.junit4)
            }
        }
    }
}

android {
    namespace = "org.scent.project"
    compileSdk =
        libs.versions.android.compileSdk
            .get()
            .toInt()

    defaultConfig {
        applicationId = "org.scent.project"
        minSdk =
            libs.versions.android.minSdk
                .get()
                .toInt()
        targetSdk =
            libs.versions.android.targetSdk
                .get()
                .toInt()
        versionCode = 1
        versionName = "1.0"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildFeatures {
        buildConfig = true
    }
    // Never put server or database secrets in BuildConfig: it ships in the APK and
    // decompiles trivially. The client only ever talks to the Ktor API, so its base
    // URL is the only environment value here.
    buildTypes {
        getByName("debug") {
            // 10.0.2.2 is the emulator's alias for the dev machine's localhost.
            buildConfigField("String", "API_BASE_URL", "\"http://10.0.2.2:8080\"")
        }
        getByName("release") {
            buildConfigField("String", "API_BASE_URL", "\"https://scent-kmp.onrender.com\"")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    debugImplementation(compose.uiTooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.hotswan.preview)
    detektPlugins(libs.detekt.compose)
}

// composeApp is the only module with the compose-rules plugin, so it also loads the
// Compose-specific config. For the per-source-set tasks it goes on the extension: the plugin
// copies the extension's config onto them after configureEach runs, so a task-level config.from
// is lost there. The plain tasks below are the other way round.
extensions.configure<io.gitlab.arturbosch.detekt.extensions.DetektExtension> {
    config.from(rootProject.files("config/detekt/detekt-compose.yml"))
}

// The plain `detekt` task (what the gate and CI run) has no source in a KMP module by default, so
// it analysed nothing here. detektMetadataCommonMain only exists on a Mac host (CI lint runs on
// Linux), so point the plain task at commonMain directly. It has its own baseline-detekt.xml.
// TODO(chore/ci-detekt-type-resolution-koin-verify): androidMain (type resolution), iosMain and
// the shared module are still outside the gate.
tasks.named<io.gitlab.arturbosch.detekt.Detekt>("detekt") {
    setSource(files("src/commonMain/kotlin"))
    // The root configureEach resets these tasks to the shared config, so add the Compose one back.
    config.from(rootProject.files("config/detekt/detekt-compose.yml"))
}
tasks.named<io.gitlab.arturbosch.detekt.DetektCreateBaselineTask>("detektBaseline") {
    setSource(files("src/commonMain/kotlin"))
    // The root configureEach resets these tasks to the shared config, so add the Compose one back.
    config.from(rootProject.files("config/detekt/detekt-compose.yml"))
}

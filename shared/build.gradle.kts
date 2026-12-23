import com.android.build.api.dsl.LibraryExtension
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.konan.target.HostManager

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidLibrary) apply false
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

// SERVER_ONLY=true (the server's Docker build) has no Android SDK, so the Android target and
// plugin are left out. See settings.gradle.kts.
val androidEnabled = providers.environmentVariable("SERVER_ONLY").orNull == null
if (androidEnabled) {
    apply(
        plugin =
            libs.plugins.androidLibrary
                .get()
                .pluginId,
    )
}

room {
    schemaDirectory("$projectDir/schemas")
}

// Turns the golden ask batches (written by :server's AskSurfaceGoldenTest) into Kotlin constants for
// commonTest. iOS tests have no classpath resources, so reading the files at runtime would be JVM only.
val generateAskSurfaceFixtures by tasks.registering {
    val fixtures = rootProject.fileTree("contracts/src/testFixtures/a2ui/ask") { include("*.json") }
    val outputDir = layout.buildDirectory.dir("generated/askSurfaceFixtures/commonTest/kotlin")
    inputs.files(fixtures).withPropertyName("fixtures").withPathSensitivity(PathSensitivity.RELATIVE)
    outputs.dir(outputDir)
    doLast {
        val constants =
            fixtures.files.sortedBy { it.name }.joinToString("\n") { file ->
                val literal =
                    file
                        .readText()
                        .replace("\\", "\\\\")
                        .replace("\"", "\\\"")
                        .replace("$", "\\$")
                        .replace("\n", "\\n")
                "    const val ${file.nameWithoutExtension.uppercase()} = \"$literal\""
            }
        val target = outputDir.get().file("org/scent/project/fixtures/AskSurfaceFixtures.kt").asFile
        target.parentFile.mkdirs()
        target.writeText(
            "package org.scent.project.fixtures\n\ninternal object AskSurfaceFixtures {\n$constants\n}\n",
        )
    }
}

kotlin {
    if (androidEnabled) {
        androidTarget {
            compilerOptions {
                jvmTarget.set(JvmTarget.JVM_11)
            }
        }
    }

    // Apple targets only exist on an Apple host. Room's KSP tasks for them are skipped on
    // a non-Apple host while the JVM/Android ones still run, so the native compile would
    // then fail on a missing generated `actual` — see the iOS CI job, which is the only
    // place these targets are meant to be built.
    if (HostManager.hostIsMac) {
        iosArm64()
        iosSimulatorArm64()
    }

    jvm()

    sourceSets {
        commonMain.dependencies {
            implementation(projects.contracts)

            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.ui)

            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.kotlinx.json)
            implementation(libs.ktor.client.auth)
            implementation(libs.ktor.client.logging)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.datetime)

            implementation(libs.koin.core)

            implementation(libs.room.runtime)
            implementation(libs.sqlite.bundled)
        }

        if (androidEnabled) {
            androidMain.dependencies {
                implementation(libs.ktor.client.okhttp)
                implementation(libs.androidx.datastore.preferences)
            }
        }

        if (HostManager.hostIsMac) {
            iosMain.dependencies {
                implementation(libs.ktor.client.darwin)
            }
        }

        jvmMain.dependencies {
            implementation(libs.ktor.client.cio)
        }

        commonTest {
            kotlin.srcDir(generateAskSurfaceFixtures)
        }

        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
            implementation(libs.ktor.client.mock)
        }
    }
}

// Room's KSP processor runs per target, so each one is registered explicitly.
// Adding a Kotlin target above means adding its ksp configuration here too — and keeping
// the Apple ones inside the same host guard, since their configurations only exist when
// the targets are declared.
dependencies {
    if (androidEnabled) {
        add("kspAndroid", libs.room.compiler)
    }
    add("kspJvm", libs.room.compiler)
    if (HostManager.hostIsMac) {
        add("kspIosArm64", libs.room.compiler)
        add("kspIosSimulatorArm64", libs.room.compiler)
    }
}

if (androidEnabled) {
    extensions.configure<LibraryExtension> {
        namespace = "org.scent.project.shared"
        compileSdk =
            libs.versions.android.compileSdk
                .get()
                .toInt()
        compileOptions {
            sourceCompatibility = JavaVersion.VERSION_11
            targetCompatibility = JavaVersion.VERSION_11
        }
        defaultConfig {
            minSdk =
                libs.versions.android.minSdk
                    .get()
                    .toInt()
        }
    }
}

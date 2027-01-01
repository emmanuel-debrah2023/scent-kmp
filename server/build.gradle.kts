import org.gradle.api.file.DuplicatesStrategy
import org.gradle.api.tasks.JavaExec
import org.gradle.api.tasks.bundling.Tar
import org.gradle.api.tasks.bundling.Zip
import java.util.zip.ZipFile

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.ktor)
    alias(libs.plugins.kotlinSerialization)
    application
}

group = "org.scent.project"
version = "1.0.0"
application {
    mainClass.set("org.scent.project.ApplicationKt")

    val isDevelopment: Boolean = project.ext.has("development")
    applicationDefaultJvmArgs = listOf("-Dio.ktor.development=$isDevelopment")
}

// The application plugin's `run` task forks a new JVM — it does not inherit `-D`
// system properties passed to the Gradle invocation itself. Forward the settings meant to be
// passed with -D (secrets and database config come from .env instead), so for example
// `./gradlew :server:run -DSCENT_ENV=dev -DDEV_ROUTES=true -DSTREAM_PROVIDER=fake -DIMAGE_PROVIDER=fake
// -DASK_BACK_AGENT=fake` or `-DAGENT_MODEL=<id>` reaches it. A property left off this list is silently ignored.
tasks.named<JavaExec>("run") {
    listOf(
        "SCENT_ENV",
        "DEV_ROUTES",
        "STREAM_PROVIDER",
        "IMAGE_PROVIDER",
        "ASK_BACK_AGENT",
        "AGENT_MODEL",
        "ASK_BACK_BUDGET_MS",
        "ASK_USER_DAILY_LIMIT",
        "ASK_GLOBAL_DAILY_LIMIT",
        "ASK_LAYOUT_MODE",
    ).forEach { name ->
        System.getProperty(name)?.let { systemProperty(name, it) }
    }
}

dependencies {
    implementation(projects.contracts)
    implementation(projects.shared)
    implementation(libs.logback)

    // Ktor Server
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.netty)
    implementation(libs.ktor.server.auth)
    implementation(libs.ktor.server.auth.jwt)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json.server)

    // Dependency injection
    implementation(libs.koin.ktor)

    // AI agents (Koog)
    implementation(libs.koog.agents.core)
    implementation(libs.koog.prompt.executor.openrouter)
    implementation(libs.koog.http.client.ktor)

    // Database
    implementation(libs.exposed.core)
    implementation(libs.exposed.dao)
    implementation(libs.exposed.jdbc)
    implementation(libs.exposed.kotlin.datetime)
    implementation(libs.postgresql)
    implementation(libs.hikaricp)
    implementation(libs.dotenv.kotlin)
    implementation(libs.flyway.core)
    implementation(libs.flyway.database.postgresql)

    // Auth Utils
    implementation(libs.jbcrypt)
    implementation(libs.java.jwt)
    implementation(libs.google.auth)
    implementation(libs.google.api.client)
    implementation(libs.google.api.client.gson)
    implementation(libs.jwks.rsa)

    // Utils
    implementation(libs.kotlinx.datetime)
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.ktor.server.test.host)
    testImplementation(libs.kotlin.testJunit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.h2)
    testImplementation(libs.testcontainers.core)
    testImplementation(libs.testcontainers.postgresql)
}

tasks.withType<Tar> {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

tasks.withType<Zip> {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

// Shadow keeps only the first copy of a duplicate file by default, and so does the Zip rule above.
// Service files must be merged instead, or flyway-database-postgresql's copy hides flyway-core's
// and Flyway finds no migrations in the fat jar. This block must stay after the Zip rule.
tasks.shadowJar {
    duplicatesStrategy = DuplicatesStrategy.INCLUDE
    mergeServiceFiles()
}

// Fails the build if the fat jar lost any META-INF/services entry that a dependency ships, which
// would otherwise only show up at runtime on Render. Runs as part of :server:assemble in CI.
val verifyShadowJarServiceFiles by tasks.registering {
    val fatJar = tasks.shadowJar.flatMap { it.archiveFile }
    val runtimeJars: FileCollection = configurations.runtimeClasspath.get()
    inputs.file(fatJar)
    inputs.files(runtimeJars)
    val marker = layout.buildDirectory.file("verifyShadowJarServiceFiles/ok")
    outputs.file(marker)
    doLast {
        fun serviceEntries(file: File): Map<String, Set<String>> =
            ZipFile(file).use { zip ->
                zip
                    .entries()
                    .asSequence()
                    .filter { !it.isDirectory && it.name.startsWith("META-INF/services/") }
                    .associate { entry ->
                        entry.name to
                            zip
                                .getInputStream(entry)
                                .bufferedReader()
                                .readLines()
                                .map { it.substringBefore('#').trim() }
                                .filter { it.isNotEmpty() }
                                .toSet()
                    }
            }

        val expected =
            runtimeJars.files
                .filter { it.isFile && it.extension == "jar" }
                .flatMap { serviceEntries(it).entries }
                .groupBy({ it.key }, { it.value })
                .mapValues { (_, sets) -> sets.flatten().toSet() }
        val actual = serviceEntries(fatJar.get().asFile)
        val missing =
            expected.mapNotNull { (name, entries) ->
                (entries - actual[name].orEmpty()).takeIf { it.isNotEmpty() }?.let { "$name is missing $it" }
            }
        check(missing.isEmpty()) { "The fat jar dropped service entries:\n${missing.joinToString("\n")}" }
        marker.get().asFile.writeText("ok")
    }
}

tasks.assemble { dependsOn(verifyShadowJarServiceFiles) }

// Opt-in live OpenRouter check (see docs/ai-agents.md). Off by default so allTests never hits the network.
val liveSmoke = providers.gradleProperty("liveSmoke").isPresent

tasks.withType<Test> {
    if (liveSmoke) {
        systemProperty("scent.liveSmoke", "true")
        outputs.upToDateWhen { false }
    }
}

// The golden ask batches that AskSurfaceGoldenTest checks and :shared's client tests read.
// -PupdateAskFixtures rewrites them from AskSurfaceBuilder (see docs/ai-agents.md).
val askFixturesDir = rootProject.layout.projectDirectory.dir("contracts/src/testFixtures/a2ui/ask")
val updateAskFixtures = providers.gradleProperty("updateAskFixtures").isPresent

tasks.withType<Test> {
    // Relative to the test's working directory (this module), so the build cache works across checkouts.
    systemProperty("scent.askFixturesDir", askFixturesDir.asFile.relativeTo(projectDir).path)
    if (updateAskFixtures) {
        systemProperty("scent.updateAskFixtures", "true")
        outputs.upToDateWhen { false }
        outputs.doNotCacheIf("rewrites the golden fixtures in the source tree") { true }
    } else {
        // Without this a hand-edited fixture would leave the test up to date and unchecked.
        inputs
            .files(fileTree(askFixturesDir))
            .withPropertyName("askFixtures")
            .withPathSensitivity(PathSensitivity.RELATIVE)
    }
}

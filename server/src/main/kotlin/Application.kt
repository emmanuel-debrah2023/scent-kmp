package org.scent.project

import agent.AgentLlm
import agent.agentModule
import askback.AskBackAgent
import askback.askBackModule
import config.ServerConfig
import config.StreamConfig
import config.loadServerConfig
import data.initDatabase
import io.github.cdimascio.dotenv.dotenv
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.netty.EngineMain
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import org.koin.ktor.ext.get
import org.koin.ktor.ext.getKoin
import org.koin.ktor.plugin.KoinIsolated
import plugins.JwtTokenService
import plugins.configureSecurity
import preferences.ListingCandidateSource
import preferences.NoteVocabulary
import preferences.preferenceModule
import providers.FakeImageStore
import providers.ImageProvider
import providers.StreamProvider
import providers.providerModule
import routing.agentRoutes
import routing.askSurfaceRoutes
import routing.authRoutes
import routing.collectionStatusRoutes
import routing.devRoutes
import routing.fakeImageRoutes
import routing.fakeStreamRoutes
import routing.fragranceRoutes
import routing.listingRoutes
import routing.mediaRoutes
import routing.postRoutes
import routing.userRoutes
import surfaces.AskLayout

fun main(args: Array<String>) {
    val dotEnv =
        dotenv {
            directory = if (java.io.File(".env").exists()) "." else ".."
            ignoreIfMalformed = true
            ignoreIfMissing = true
        }

    // Load .env entries into System properties
    dotEnv.entries().forEach { entry ->
        System.setProperty(entry.key, entry.value)
    }

    // TODO(chore/server-config-env-hardening): this fallback reads only .env-loaded system properties,
    //  never real env vars, so DB_URL set on Render is ignored. Rename the local .env keys to DATABASE_*
    //  and delete it. Safe to defer: Render uses DATABASE_* (see README "Deploying to Render").
    // Mapping for local or specific naming conventions if standard keys are missing
    val fallbackUrl = System.getProperty("LOCAL_DATABASE_URL") ?: System.getProperty("DB_URL")
    val fallbackUser = System.getProperty("LOCAL_DATABASE_USER") ?: System.getProperty("DB_USER")
    val fallbackPassword = System.getProperty("LOCAL_DATABASE_PASSWORD") ?: System.getProperty("DB_PASSWORD")

    if (System.getProperty("DATABASE_URL").isNullOrBlank()) {
        fallbackUrl?.let { System.setProperty("DATABASE_URL", it) }
    }
    if (System.getProperty("DATABASE_USER").isNullOrBlank()) {
        fallbackUser?.let { System.setProperty("DATABASE_USER", it) }
    }
    if (System.getProperty("DATABASE_PASSWORD").isNullOrBlank()) {
        fallbackPassword?.let { System.setProperty("DATABASE_PASSWORD", it) }
    }

    EngineMain.main(args)
}

fun Application.module() {
    val serverConfig =
        loadServerConfig(environment.config).fold(
            ifLeft = { error ->
                val message = "Refusing to start: ${error.message}"
                environment.log.error(message)
                throw IllegalStateException(message)
            },
            ifRight = { it },
        )
    initDatabase(serverConfig.database)
    configureApp(serverConfig)
}

fun Application.configureApp(serverConfig: ServerConfig) {
    install(ContentNegotiation) {
        json()
    }
    val tokens = JwtTokenService(serverConfig.jwt)
    configureSecurity(tokens)

    val fakeMode = serverConfig.stream is StreamConfig.Fake

    // KoinIsolated keeps the container on this Application, not in Koin's global context, so
    // booting module() repeatedly in one JVM (tests) never shares or leaks bindings.
    install(KoinIsolated) {
        modules(
            preferenceModule,
            providerModule(stream = serverConfig.stream, image = serverConfig.image),
            // TODO(chore/agent-settings-in-server-config): the agent settings below bypass ServerConfig, so
            //  OPENROUTER_API_KEY and the ASK_BACK_* limits get no startup validation. Fold them in.
            agentModule(
                openRouterApiKey = System.getProperty("OPENROUTER_API_KEY"),
                ollamaBaseUrl = System.getProperty("OLLAMA_BASE_URL"),
            ),
            askBackModule(
                mode = System.getProperty("ASK_BACK_AGENT"),
                modelOverride = System.getProperty("AGENT_MODEL"),
                budgetMillis = System.getProperty("ASK_BACK_BUDGET_MS"),
                userDailyLimit = System.getProperty("ASK_USER_DAILY_LIMIT"),
                globalDailyLimit = System.getProperty("ASK_GLOBAL_DAILY_LIMIT"),
                layoutMode = System.getProperty("ASK_LAYOUT_MODE"),
            ),
        )
    }
    // Resolved here, at the composition root, so a missing binding fails at boot.
    val streamProvider: StreamProvider = get()
    val imageProvider: ImageProvider = get()
    val fakeImageStore: FakeImageStore? = getKoin().getOrNull()
    val agentLlm: AgentLlm = get()
    val askBackAgent: AskBackAgent = get()
    val noteVocabulary: NoteVocabulary = get()
    val candidateSource: ListingCandidateSource = get()
    val askLayout: AskLayout = get()

    routing {
        get("/") {
            call.respondText("Scent API is running")
        }
        agentRoutes(agentLlm)
        askSurfaceRoutes(askBackAgent, candidateSource, layout = askLayout, notes = noteVocabulary)
        authRoutes(tokens)
        collectionStatusRoutes()
        fragranceRoutes()
        listingRoutes()
        mediaRoutes(streamProvider, imageProvider)
        if (fakeMode) fakeStreamRoutes()
        fakeImageStore?.let { fakeImageRoutes(it) }
        postRoutes()
        userRoutes()
        if (serverConfig.devRoutes) devRoutes()
    }
}

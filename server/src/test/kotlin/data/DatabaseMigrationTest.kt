package data

import config.DatabaseConfig
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.junit.AfterClass
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.rules.Timeout
import org.testcontainers.DockerClientFactory
import org.testcontainers.containers.PostgreSQLContainer
import java.sql.Connection
import java.sql.DriverManager
import java.sql.SQLException
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Runs the real Flyway migrations (not SchemaUtils, not H2) against a disposable
 * Postgres container. H2-backed tests elsewhere in this module can't catch schema/
 * search_path/privilege bugs — this is what would have caught the missing
 * `.schemas("public")` config before it reached local Postgres.
 *
 * Requires a Docker daemon. The test methods below share one class-level container
 * (started once in [startContainer], not reset between tests) rather than the usual
 * one-fixture-per-test independence — starting Postgres per test would multiply this
 * file's runtime for no real isolation benefit, since `migrate()` is idempotent by
 * construction and the second test exists specifically to prove that. If a test here
 * needs a clean database, give it its own database in the container (see
 * [createSupabaseLikeDatabase]) rather than resetting the shared one mid-suite.
 */
class DatabaseMigrationTest {
    companion object {
        private const val OWNER_ROLE = "scent_owner"
        private const val OWNER_PASSWORD = "scent_owner_password"
        private const val SUPABASE_LIKE_DATABASE = "scent_supabase_like"

        private val postgres =
            PostgreSQLContainer("postgres:16-alpine")
                .withDatabaseName("scent_migration_test")
                .withUsername("scent_test_user")
                .withPassword("scent_test_password")

        @BeforeClass
        @JvmStatic
        fun startContainer() {
            // Skip rather than fail on machines/CI runners without a Docker daemon —
            // this is the one test file in :server that needs one.
            assumeTrue(
                "Docker is required for DatabaseMigrationTest and was not found — skipping",
                DockerClientFactory.instance().isDockerAvailable,
            )
            postgres.start()
        }

        @AfterClass
        @JvmStatic
        fun stopContainer() {
            postgres.stop()
        }
    }

    /** A migration that waits on a lock Flyway itself holds never finishes, so fail instead of hanging. */
    @get:Rule
    val timeout: Timeout = Timeout.seconds(60)

    private fun testConfig() =
        DatabaseConfig(
            url = postgres.jdbcUrl,
            user = postgres.username,
            password = postgres.password,
        )

    @Test
    fun `initDatabase applies V1 to V4 migrations cleanly against a real Postgres schema`() {
        initDatabase(testConfig())

        DriverManager.getConnection(postgres.jdbcUrl, postgres.username, postgres.password).use { connection ->
            connection.createStatement().use { statement ->
                val historyRs =
                    statement.executeQuery(
                        "SELECT version, success FROM public.flyway_schema_history ORDER BY version",
                    )
                val versions = mutableListOf<Pair<String, Boolean>>()
                while (historyRs.next()) {
                    versions.add(historyRs.getString("version") to historyRs.getBoolean("success"))
                }
                assertEquals(listOf("1" to true, "2" to true, "3" to true, "4" to true), versions)

                val quotaRs =
                    statement.executeQuery(
                        """
                        SELECT table_name FROM information_schema.tables
                        WHERE table_schema = 'public' AND table_name = 'ask_quota_usage'
                        """.trimIndent(),
                    )
                assertTrue(quotaRs.next(), "ask_quota_usage table should exist in public schema after V3")

                val tablesRs =
                    statement.executeQuery(
                        """
                        SELECT table_name FROM information_schema.tables
                        WHERE table_schema = 'public' AND table_name = 'listings'
                        """.trimIndent(),
                    )
                assertTrue(tablesRs.next(), "listings table should exist in public schema")

                val kindNullableRs =
                    statement.executeQuery(
                        """
                        SELECT is_nullable FROM information_schema.columns
                        WHERE table_schema = 'public' AND table_name = 'listings' AND column_name = 'kind'
                        """.trimIndent(),
                    )
                assertTrue(kindNullableRs.next())
                assertEquals("NO", kindNullableRs.getString("is_nullable"), "kind must be NOT NULL after V2")

                val garbageSchemaRs =
                    statement.executeQuery(
                        """
                        SELECT schema_name FROM information_schema.schemata
                        WHERE schema_name LIKE '%${'$'}user%'
                        """.trimIndent(),
                    )
                assertFalse(garbageSchemaRs.next(), "Flyway must not create a literal \"\$user\" schema")
            }
        }
    }

    @Test
    fun `initDatabase is idempotent across repeated startups`() {
        initDatabase(testConfig())
        initDatabase(testConfig())

        transaction {
            val count =
                exec("SELECT COUNT(*) FROM public.flyway_schema_history WHERE success = true") { rs ->
                    rs.next()
                    rs.getInt(1)
                }
            assertEquals(4, count, "re-running migrate() must not reapply already-applied versions")
        }
    }

    @Test
    fun `every table in the public schema has row level security enabled`() {
        initDatabase(testConfig())

        val unprotectedTables =
            connect(testConfig()).use { connection ->
                connection.queryStrings(
                    """
                    SELECT relname FROM pg_class
                    WHERE relnamespace = 'public'::regnamespace
                      AND relkind IN ('r', 'p')
                      AND NOT relrowsecurity
                    ORDER BY relname
                    """.trimIndent(),
                )
            }

        assertEquals(
            emptyList(),
            unprotectedTables,
            "Supabase's Data API can expose these tables; add ENABLE ROW LEVEL SECURITY to the migration",
        )
    }

    @Test
    fun `row level security blocks the Data API role but not the table owner`() {
        val ownerConfig = createSupabaseLikeDatabase()
        initDatabase(ownerConfig)
        // A second startup makes Flyway read its own history table with row level security on.
        initDatabase(ownerConfig)

        connect(ownerConfig).use { owner ->
            owner.execute("INSERT INTO ask_quota_usage (scope, day, calls) VALUES ('global', '2026-01-01', 1)")
            assertEquals(listOf("1"), owner.queryStrings("SELECT calls FROM ask_quota_usage"))
        }

        connect(testConfig().copy(url = ownerConfig.url)).use { anon ->
            anon.execute("SET ROLE anon")

            assertEquals(emptyList(), anon.queryStrings("SELECT scope FROM ask_quota_usage"))
            assertEquals(emptyList(), anon.queryStrings("SELECT version FROM flyway_schema_history"))
            assertEquals(0, anon.execute("UPDATE ask_quota_usage SET calls = 0"))
            assertEquals(0, anon.execute("DELETE FROM ask_quota_usage"))
            val insertError =
                assertFailsWith<SQLException> {
                    anon.execute("INSERT INTO ask_quota_usage (scope, day) VALUES ('user:1', '2026-01-01')")
                }
            // Not just "permission denied", which would mean the grants were missing.
            assertContains(insertError.message.orEmpty(), "row-level security")
        }
    }

    /**
     * Creates a database set up like Supabase: the app's role owns the tables without being a
     * superuser (a superuser skips row level security, which would hide a lockout), and `anon`,
     * the role behind the Data API, is granted everything on each new table.
     */
    private fun createSupabaseLikeDatabase(): DatabaseConfig {
        connect(testConfig()).use { admin ->
            admin.execute("CREATE ROLE $OWNER_ROLE LOGIN PASSWORD '$OWNER_PASSWORD'")
            admin.execute("CREATE ROLE anon")
            admin.execute("CREATE DATABASE $SUPABASE_LIKE_DATABASE OWNER $OWNER_ROLE")
        }
        val ownerConfig =
            DatabaseConfig(
                url = postgres.jdbcUrl.replace(postgres.databaseName, SUPABASE_LIKE_DATABASE),
                user = OWNER_ROLE,
                password = OWNER_PASSWORD,
            )
        connect(ownerConfig).use { owner ->
            owner.execute("GRANT USAGE ON SCHEMA public TO anon")
            owner.execute("ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON TABLES TO anon")
        }
        return ownerConfig
    }

    private fun connect(config: DatabaseConfig): Connection =
        DriverManager.getConnection(config.url, config.user, config.password)

    private fun Connection.execute(sql: String): Int = createStatement().use { it.executeUpdate(sql) }

    private fun Connection.queryStrings(sql: String): List<String> =
        createStatement().use { statement ->
            val rows = statement.executeQuery(sql)
            generateSequence { if (rows.next()) rows.getString(1) else null }.toList()
        }
}

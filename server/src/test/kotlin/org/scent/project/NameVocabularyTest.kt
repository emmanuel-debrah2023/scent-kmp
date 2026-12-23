package org.scent.project

import data.schema.FragrancesTable
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import org.scent.project.domain.error.AppError
import preferences.StoredNameVocabulary
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class NameVocabularyTest {
    @BeforeTest
    fun setUp() {
        initListingTestDatabase()
    }

    private fun names() = runBlocking { StoredNameVocabulary().names() }

    @Test
    fun `holds every fragrance name and brand lowercased and trimmed`() {
        val id = seedFragrance(seedUser("seller"))
        transaction {
            FragrancesTable.update({ FragrancesTable.id eq id }) {
                it[name] = " Sauvage "
                it[brand] = "DIOR"
            }
        }

        assertEquals(setOf("sauvage", "dior"), names().getOrNull())
    }

    @Test
    fun `is empty when there are no fragrances`() {
        assertEquals(emptySet(), names().getOrNull())
    }

    @Test
    fun `a table that cannot be read is a read failure`() {
        transaction { exec("ALTER TABLE fragrances DROP COLUMN brand") }

        assertIs<AppError.StorageError.ReadFailed>(names().leftOrNull())
    }
}

package preferences

import data.schema.FragrancesTable
import org.jetbrains.exposed.v1.jdbc.select
import org.scent.project.domain.util.Result

/** Every fragrance name and brand, lowercase, so model wording that names one can be refused. */
fun interface NameVocabulary {
    suspend fun names(): Result<Set<String>>
}

class StoredNameVocabulary : NameVocabulary {
    override suspend fun names(): Result<Set<String>> =
        readFromStorage {
            FragrancesTable
                .select(FragrancesTable.name, FragrancesTable.brand)
                .flatMap { listOf(it[FragrancesTable.name], it[FragrancesTable.brand]) }
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .toSet()
        }
}

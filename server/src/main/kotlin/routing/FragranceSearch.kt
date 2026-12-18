package routing

import data.schema.FragrancesTable
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import java.text.Normalizer

private val combiningMarks = Regex("\\p{Mn}+")
private val whitespaceRuns = Regex("\\s+")

/**
 * Lowercases, drops accents and collapses whitespace, so "Néroli" and "neroli" compare equal.
 * Letters with no Unicode decomposition (ø, œ) are left as they are.
 */
internal fun String.foldForSearch(): String =
    Normalizer
        .normalize(this, Normalizer.Form.NFD)
        .replace(combiningMarks, "")
        .lowercase()
        .replace(whitespaceRuns, " ")
        .trim()

private data class SearchMatch(
    val id: Int,
    val isExact: Boolean,
)

// TODO(chore/search-keyset-indexes): this reads every active fragrance on each search, which only
// suits a small catalogue. Past a few thousand rows, store folded name and brand columns (backfilled
// by a migration and set by every write path), index them, and match and rank in SQL.

/**
 * One page of active fragrances whose name, brand or "brand name" contains [query], which must
 * already be folded. An exact name or "brand name" comes first, then newest first. [cursor] is the
 * last id of the previous page; one that is no longer among the matches ends the results.
 *
 * Must run inside a transaction.
 */
internal fun searchFragranceRows(
    query: String,
    cursor: Int?,
    limit: Int,
): List<ResultRow> {
    val rankedIds =
        FragrancesTable
            .select(FragrancesTable.id, FragrancesTable.name, FragrancesTable.brand)
            .where { FragrancesTable.isActive eq true }
            .mapNotNull { row ->
                val name = row[FragrancesTable.name].foldForSearch()
                val brandAndName = "${row[FragrancesTable.brand].foldForSearch()} $name"
                if (query !in brandAndName) return@mapNotNull null
                SearchMatch(
                    id = row[FragrancesTable.id].value,
                    isExact = query == name || query == brandAndName,
                )
            }.sortedWith(compareByDescending<SearchMatch> { it.isExact }.thenByDescending { it.id })
            .map { it.id }

    val pageStart =
        when (cursor) {
            null -> 0
            in rankedIds -> rankedIds.indexOf(cursor) + 1
            else -> rankedIds.size
        }
    val pageIds = rankedIds.drop(pageStart).take(limit)

    val rowsById =
        FragrancesTable
            .selectAll()
            .where { FragrancesTable.id inList pageIds }
            .associateBy { it[FragrancesTable.id].value }
    return pageIds.mapNotNull(rowsById::get)
}

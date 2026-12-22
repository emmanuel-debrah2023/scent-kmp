package org.scent.project.domain.model

enum class NoteType {
    TOP,
    MIDDLE,
    BASE,
    ;

    companion object {
        fun fromString(value: String?): NoteType? = entries.firstOrNull { it.name.equals(value, ignoreCase = true) }
    }
}

/** Perfume-oil strength, weakest to strongest, then the non-spray and body formats. */
enum class Concentration {
    EAU_DE_COLOGNE,
    EAU_DE_TOILETTE,
    EAU_DE_PARFUM,
    PARFUM,
    EAU_SOLID,
    MIST,
    ;

    companion object {
        /** Null when missing or unrecognised, so a buyer is never shown a guessed strength. */
        fun fromString(value: String?): Concentration? =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) }
    }
}

data class FragranceNote(
    val note: String,
    val type: NoteType,
)

data class Fragrance(
    val id: Int,
    val name: String,
    val brand: String,
    val description: String = "",
    val imageUrls: List<String> = emptyList(),
    val price: Double = 0.0,
    val volume: Int? = null,
    val concentration: Concentration? = null,
    val condition: String = "NEW",
    val notes: List<FragranceNote> = emptyList(),
    val rating: Float = 0f,
    val reviewCount: Int = 0,
    val sellerId: Int? = null,
    val stockQuantity: Int = 1,
    val isActive: Boolean = true,
    val viewCount: Int = 0,
)

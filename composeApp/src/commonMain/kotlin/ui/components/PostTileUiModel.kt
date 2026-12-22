package ui.components

/** What a [PostTile] shows. The caller's mapper picks the variant and formats every string. */
sealed interface PostTileUiModel {
    val id: String

    /** Null hides the count. */
    val likeCountLabel: String?
    val accessibilityDescription: String

    data class Text(
        override val id: String,
        override val likeCountLabel: String?,
        override val accessibilityDescription: String,
        val excerpt: String,
    ) : PostTileUiModel

    data class Media(
        override val id: String,
        override val likeCountLabel: String?,
        override val accessibilityDescription: String,
        val thumbnailUrl: String?,
        val isVideo: Boolean,
    ) : PostTileUiModel
}

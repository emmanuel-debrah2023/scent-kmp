package ui.profile

import androidx.compose.runtime.Immutable
import ui.components.PostTileUiModel

/** Wraps the tiles so Compose treats them as stable; a bare `List` parameter never is. */
@Immutable
internal data class PostTiles(
    val items: List<PostTileUiModel>,
)

enum class ProfileTab(
    val label: String,
) {
    Posts("Posts"),
    Collection("Collection"),
    Wishlist("Wishlist"),
    Listings("Listings"),
    Reviews("Reviews"),
    Likes("Likes"),
}

package ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import ui.accessibility.clearedDescription
import ui.theme.ScentTheme
import ui.theme.ScentThemeExtras

private const val EXCERPT_MAX_LINES = 4

/** What a [PostTile] shows. The caller's mapper picks the variant and formats every string. */
sealed interface PostTileUi {
    val id: String

    /** Null hides the count. */
    val likeCountLabel: String?
    val accessibilityDescription: String

    data class Text(
        override val id: String,
        override val likeCountLabel: String?,
        override val accessibilityDescription: String,
        val excerpt: String,
    ) : PostTileUi

    data class Media(
        override val id: String,
        override val likeCountLabel: String?,
        override val accessibilityDescription: String,
        val thumbnailUrl: String?,
        val isVideo: Boolean,
    ) : PostTileUi
}

/** Square grid tile for a post, announced as a single node. */
@Composable
fun PostTile(
    tile: PostTileUi,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .clearedDescription(tile.accessibilityDescription)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        when (tile) {
            is PostTileUi.Text -> TextTileContent(tile)
            is PostTileUi.Media -> MediaTileContent(tile)
        }
    }
}

@Composable
private fun TextTileContent(tile: PostTileUi.Text) {
    Column(modifier = Modifier.fillMaxSize().padding(ScentThemeExtras.spacing.xs)) {
        // The weight bounds the height, so at large font scales the excerpt loses lines
        // instead of pushing the like count out of the tile.
        Text(
            text = tile.excerpt,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = EXCERPT_MAX_LINES,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        tile.likeCountLabel?.let { LikeCount(label = it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun BoxScope.MediaTileContent(tile: PostTileUi.Media) {
    if (tile.thumbnailUrl != null) {
        AsyncImage(
            model = tile.thumbnailUrl,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
    }
    // TODO(fix/video-post-tile-thumbnail): the white badge and count have no scrim, so they are close to
    // invisible whenever the thumbnail is missing or pale.
    if (tile.isVideo) {
        Icon(
            imageVector = Icons.Default.PlayArrow,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier =
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(ScentThemeExtras.spacing.xxs)
                    .size(ScentThemeExtras.spacing.iconSizeSmall),
        )
    }
    tile.likeCountLabel?.let {
        LikeCount(
            label = it,
            color = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.align(Alignment.BottomStart).padding(ScentThemeExtras.spacing.xxs),
        )
    }
}

@Composable
private fun LikeCount(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ScentThemeExtras.spacing.xxs),
    ) {
        Icon(
            imageVector = Icons.Default.Favorite,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(12.dp),
        )
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

@Preview(showBackground = true, widthDp = 120)
@Composable
private fun PostTileTextPreview() {
    ScentTheme {
        PostTile(
            tile =
                PostTileUi.Text(
                    id = "1",
                    likeCountLabel = "156",
                    accessibilityDescription = "",
                    excerpt = "Tested 12 ouds this weekend so you don't have to. Black Iris still wins by a mile.",
                ),
        )
    }
}

@Preview(showBackground = true, widthDp = 120)
@Composable
private fun PostTileVideoPreview() {
    ScentTheme {
        PostTile(
            tile =
                PostTileUi.Media(
                    id = "2",
                    likeCountLabel = "12",
                    accessibilityDescription = "",
                    thumbnailUrl = null,
                    isVideo = true,
                ),
        )
    }
}

package ui.profile

import org.scent.project.domain.model.ContentFormat
import org.scent.project.domain.model.Post
import ui.components.PostTileUiModel

// Comfortably more than four lines of a three-column tile, and short enough to listen to.
private const val EXCERPT_MAX_CHARS = 140
private val whitespace = Regex("\\s+")

internal fun Post.toPostTileUiModel(): PostTileUiModel {
    val excerpt = textContent.toExcerpt()
    val likes = likeCount.takeIf { it > 0 }?.toString()
    return when (contentFormat) {
        ContentFormat.TEXT ->
            PostTileUiModel.Text(
                id = id,
                likeCountLabel = likes,
                accessibilityDescription = tileDescription("Post", excerpt),
                excerpt = excerpt,
            )
        ContentFormat.PHOTO ->
            PostTileUiModel.Media(
                id = id,
                likeCountLabel = likes,
                accessibilityDescription = tileDescription("Photo post", excerpt),
                thumbnailUrl = mediaUrls.firstOrNull(),
                isVideo = false,
            )
        ContentFormat.VIDEO ->
            PostTileUiModel.Media(
                id = id,
                likeCountLabel = likes,
                accessibilityDescription = tileDescription("Video post", excerpt),
                // TODO(fix/video-post-tile-thumbnail): this is the video file, which Coil cannot decode, so
                // the tile stays blank. The server stores a thumbnail URL but does not send it with the post.
                thumbnailUrl = mediaUrls.firstOrNull(),
                isVideo = true,
            )
    }
}

private fun Post.tileDescription(
    kind: String,
    excerpt: String,
): String {
    val subject = if (excerpt.isEmpty()) kind else "$kind: $excerpt"
    return when {
        likeCount <= 0 -> subject
        likeCount == 1 -> "$subject, 1 like"
        else -> "$subject, $likeCount likes"
    }
}

/** One line of text, cut at the last whole word that fits. */
private fun String.toExcerpt(): String {
    val singleLine = trim().replace(whitespace, " ")
    if (singleLine.length <= EXCERPT_MAX_CHARS) return singleLine
    // One extra character, so a word ending exactly at the limit is kept.
    val cut =
        singleLine
            .take(EXCERPT_MAX_CHARS + 1)
            .substringBeforeLast(' ', missingDelimiterValue = singleLine.take(EXCERPT_MAX_CHARS))
            .dropLastWhile { it.isHighSurrogate() } // Half an emoji
    return "$cut…"
}

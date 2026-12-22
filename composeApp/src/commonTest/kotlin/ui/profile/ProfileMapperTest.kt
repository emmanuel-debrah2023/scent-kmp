package ui.profile

import org.scent.project.domain.model.ContentFormat
import org.scent.project.domain.model.Post
import ui.components.PostTileUi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProfileMapperTest {
    private fun post(
        contentFormat: ContentFormat = ContentFormat.TEXT,
        textContent: String = "Oud season is here",
        mediaUrls: List<String> = emptyList(),
        likeCount: Int = 0,
    ) = Post(
        id = "p1",
        userId = "u1",
        contentFormat = contentFormat,
        textContent = textContent,
        mediaUrls = mediaUrls,
        fragranceIds = emptyList(),
        likeCount = likeCount,
        createdAt = 0L,
    )

    @Test
    fun `text post maps to a text tile showing its excerpt`() {
        val tile = post(likeCount = 156).toPostTileUi()

        assertEquals(
            PostTileUi.Text(
                id = "p1",
                likeCountLabel = "156",
                accessibilityDescription = "Post: Oud season is here, 156 likes",
                excerpt = "Oud season is here",
            ),
            tile,
        )
    }

    @Test
    fun `photo post maps to a media tile without the video badge`() {
        val tile =
            post(
                contentFormat = ContentFormat.PHOTO,
                mediaUrls = listOf("https://img/1.jpg", "https://img/2.jpg"),
                likeCount = 12,
            ).toPostTileUi()

        assertEquals(
            PostTileUi.Media(
                id = "p1",
                likeCountLabel = "12",
                accessibilityDescription = "Photo post: Oud season is here, 12 likes",
                thumbnailUrl = "https://img/1.jpg",
                isVideo = false,
            ),
            tile,
        )
    }

    @Test
    fun `video post maps to a media tile with the video badge`() {
        val tile =
            post(contentFormat = ContentFormat.VIDEO, mediaUrls = listOf("https://vid/1.mp4"), likeCount = 3)
                .toPostTileUi()

        assertEquals(
            PostTileUi.Media(
                id = "p1",
                likeCountLabel = "3",
                accessibilityDescription = "Video post: Oud season is here, 3 likes",
                thumbnailUrl = "https://vid/1.mp4",
                isVideo = true,
            ),
            tile,
        )
    }

    @Test
    fun `a post with no likes neither shows nor announces a count`() {
        val tile = post(likeCount = 0).toPostTileUi()

        assertNull(tile.likeCountLabel)
        assertEquals("Post: Oud season is here", tile.accessibilityDescription)
    }

    @Test
    fun `a single like is announced in the singular`() {
        assertEquals("Post: Oud season is here, 1 like", post(likeCount = 1).toPostTileUi().accessibilityDescription)
    }

    @Test
    fun `a captionless post announces only its kind and likes`() {
        val tile = post(contentFormat = ContentFormat.PHOTO, textContent = "  ", likeCount = 2).toPostTileUi()

        assertEquals("Photo post, 2 likes", tile.accessibilityDescription)
    }

    @Test
    fun `line breaks collapse so blank lines do not use up the tile`() {
        val tile =
            assertIs<PostTileUi.Text>(post(textContent = " Top notes:\n\n\nbergamot  and\tpepper ").toPostTileUi())

        assertEquals("Top notes: bergamot and pepper", tile.excerpt)
    }

    @Test
    fun `long text is cut at a word boundary on the tile and in the announcement`() {
        val tile = assertIs<PostTileUi.Text>(post(textContent = "sillage ".repeat(60)).toPostTileUi())

        assertTrue(tile.excerpt.endsWith("sillage…"), "was: ${tile.excerpt}")
        assertTrue(tile.excerpt.length <= 141, "was ${tile.excerpt.length} characters")
        assertEquals("Post: ${tile.excerpt}", tile.accessibilityDescription)
    }

    @Test
    fun `long text without spaces is still cut`() {
        val tile = assertIs<PostTileUi.Text>(post(textContent = "a".repeat(500)).toPostTileUi())

        assertEquals("a".repeat(140) + "…", tile.excerpt)
    }

    @Test
    fun `the cut never splits an emoji`() {
        val tile = assertIs<PostTileUi.Text>(post(textContent = "a".repeat(139) + "🌹".repeat(10)).toPostTileUi())

        assertEquals("a".repeat(139) + "…", tile.excerpt)
    }
}

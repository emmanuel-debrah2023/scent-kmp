package ui.profile

import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.v2.runComposeUiTest
import ui.components.PostTileUiModel
import ui.theme.ScentTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Shared by both platforms; Android hosts it through Robolectric in a thin subclass. */
@OptIn(ExperimentalTestApi::class)
abstract class PostsGridTest {
    private val tiles =
        List(5) { index ->
            PostTileUiModel.Text(
                id = "p$index",
                likeCountLabel = "156",
                accessibilityDescription = "Post: note $index, 156 likes",
                excerpt = "note $index",
            )
        }

    private fun ComposeUiTest.show() = setContent { ScentTheme { PostsGrid(posts = PostTiles(tiles)) } }

    private fun ComposeUiTest.tileNode(index: Int): SemanticsNode =
        onNodeWithContentDescription("Post: note $index, 156 likes").fetchSemanticsNode()

    @Test
    fun `each tile is one node with no separate text or like count`() =
        runComposeUiTest {
            show()

            assertTrue(tileNode(0).children.isEmpty())
        }

    @Test
    fun `the grid reports its size and each tile its position`() =
        runComposeUiTest {
            show()

            val grid =
                onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.CollectionInfo))
                    .fetchSemanticsNode()
                    .config[SemanticsProperties.CollectionInfo]
            assertEquals(2 to 3, grid.rowCount to grid.columnCount)

            val lastTile = tileNode(4).config.getOrNull(SemanticsProperties.CollectionItemInfo)
            assertEquals(1 to 1, lastTile?.rowIndex to lastTile?.columnIndex)
        }
}

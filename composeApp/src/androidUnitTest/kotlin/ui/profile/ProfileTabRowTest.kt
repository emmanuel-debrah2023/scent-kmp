package ui.profile

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.testing.composeHostActivityRule
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ProfileTabRowTest {
    @get:Rule(order = 0)
    val hostActivity = composeHostActivityRule()

    @get:Rule(order = 1)
    val composeRule = createComposeRule()

    private val isTab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    private fun show(onTabSelected: (ProfileTab) -> Unit = {}) =
        composeRule.setContent {
            MaterialTheme { ProfileTabRow(ProfileTab.entries, ProfileTab.Collection, onTabSelected) }
        }

    private fun tab(tab: ProfileTab) = composeRule.onNodeWithText(tab.label.uppercase())

    private fun hasStateDescription(description: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, description)

    @Test
    fun `only the selected tab reports selected`() {
        show()

        tab(ProfileTab.Collection).assertIsSelected().assert(hasStateDescription("Selected"))
        tab(ProfileTab.Posts).assertIsNotSelected().assert(hasStateDescription("Not selected"))
    }

    @Test
    fun `every tab has the tab role`() {
        show()

        composeRule.onAllNodes(isTab).assertCountEquals(ProfileTab.entries.size)
    }

    @Test
    fun `the tabs are one selectable group`() {
        show()

        composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup)).assertExists()
    }

    @Test
    fun `every tab is at least 48dp in both dimensions`() {
        show()

        ProfileTab.entries.forEach {
            tab(it).assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        }
    }

    @Test
    fun `tapping a tab reports it`() {
        val tapped = mutableListOf<ProfileTab>()
        show(onTabSelected = tapped::add)

        tab(ProfileTab.Wishlist).performClick()

        assertEquals(listOf(ProfileTab.Wishlist), tapped)
    }
}

package ui.components

import android.app.Application
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.testing.composeHostActivityRule
import ui.theme.ScentTheme
import kotlin.test.assertTrue

private val HOST_HEIGHT = 400.dp
private val KEYBOARD_HEIGHT = 200.dp
private val FIELD_OFFSET = 260.dp
private const val VIEWPORT_TAG = "bringIntoView_viewport"
private const val HELPER = "Optional"

/**
 * A multi-line field under a keyboard is the case ADR-0005 names: the field must stay above the
 * keyboard when it opens and as the text grows. The host is a fixed height so imePadding() shrinks
 * the viewport by exactly the keyboard height.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ScentTextFieldBringIntoViewTest {
    @get:Rule(order = 0)
    val hostActivity = composeHostActivityRule()

    @get:Rule(order = 1)
    val composeRule = createComposeRule()

    private lateinit var view: View
    private var bio by mutableStateOf("Fragrance collector.")

    private fun setForm() {
        composeRule.setContent {
            view = LocalView.current
            ScentTheme {
                Box(modifier = Modifier.height(HOST_HEIGHT)) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .imePadding()
                                .testTag(VIEWPORT_TAG)
                                .verticalScroll(rememberScrollState()),
                    ) {
                        Spacer(modifier = Modifier.height(FIELD_OFFSET))
                        ScentTextField(
                            value = bio,
                            onValueChange = { bio = it },
                            label = "Bio",
                            helperText = HELPER,
                            singleLine = false,
                            minLines = 3,
                        )
                    }
                }
            }
        }
    }

    private fun openKeyboard() {
        val keyboardPx = with(composeRule.density) { KEYBOARD_HEIGHT.roundToPx() }
        val insets =
            WindowInsetsCompat
                .Builder()
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, keyboardPx))
                .setVisible(WindowInsetsCompat.Type.ime(), true)
                .build()
        composeRule.runOnIdle { ViewCompat.dispatchApplyWindowInsets(view, insets) }
        composeRule.waitForIdle()
    }

    /**
     * How far the helper text, the field's last row, sits below the visible viewport; <= 0 means in
     * view. Compose already keeps the focused input itself in view, so the input's own bounds would
     * pass without any help: the underline and helper or error text below it are what get covered.
     */
    private fun helperBottomOverflow(): Dp {
        val viewportBottom = composeRule.onNodeWithTag(VIEWPORT_TAG).getBoundsInRoot().bottom
        // Unclipped: getBoundsInRoot() clips to what is visible, so a node fully under the keyboard
        // reports an empty rect at the origin and would look in view.
        val helper = composeRule.onNodeWithText(HELPER).fetchSemanticsNode()
        val helperBottom = with(composeRule.density) { (helper.positionInRoot.y + helper.size.height).toDp() }
        return helperBottom - viewportBottom
    }

    @Test
    fun `a focused multi-line field keeps its helper text above the keyboard when it opens`() {
        setForm()
        composeRule.onNode(hasSetTextAction()).performClick()

        openKeyboard()

        val overflow = helperBottomOverflow()
        assertTrue(overflow <= 0.dp, "helper text is $overflow below the keyboard")
    }

    @Test
    fun `a focused multi-line field keeps its helper text above the keyboard as it grows`() {
        setForm()
        composeRule.onNode(hasSetTextAction()).performClick()
        openKeyboard()

        bio = (1..8).joinToString("\n") { "Line $it of a long bio" }
        composeRule.waitForIdle()

        val overflow = helperBottomOverflow()
        assertTrue(overflow <= 0.dp, "helper text is $overflow below the keyboard after growing")
    }
}

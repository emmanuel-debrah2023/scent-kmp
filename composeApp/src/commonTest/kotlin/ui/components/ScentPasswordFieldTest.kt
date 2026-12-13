package ui.components

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import ui.theme.ScentTheme
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
abstract class ScentPasswordFieldTest {
    // The Password key follows KeyboardType.Password, not the masking, so read what the field shows.
    private val masked =
        SemanticsMatcher("shows the password masked") {
            it.config.getOrNull(SemanticsProperties.EditableText)?.text != "hunter22"
        }

    private fun ComposeUiTest.passwordField(contentType: ContentType = ContentType.Password) {
        setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                ScentTheme {
                    var value by remember { mutableStateOf("hunter22") }
                    ScentPasswordField(
                        value = value,
                        onValueChange = { value = it },
                        label = "Password",
                        contentType = contentType,
                    )
                }
            }
        }
    }

    @Test
    fun `password field at double text size has an unchecked show password toggle with a 48dp target`() =
        runComposeUiTest {
            passwordField()

            onNodeWithContentDescription("Show password")
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Unchecked"))
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
        }

    @Test
    fun `password field masks the text until the toggle is tapped`() =
        runComposeUiTest {
            passwordField()
            onNodeWithContentDescription("Password").assert(masked)

            onNodeWithContentDescription("Show password").performClick()

            onNodeWithContentDescription("Password").assert(!masked)
            onNodeWithContentDescription("Show password")
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Checked"))
        }

    @Test
    fun `password field passes its autofill content type to the input`() =
        runComposeUiTest {
            passwordField(contentType = ContentType.NewPassword)

            onNodeWithContentDescription("Password")
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentType, ContentType.NewPassword))
        }
}

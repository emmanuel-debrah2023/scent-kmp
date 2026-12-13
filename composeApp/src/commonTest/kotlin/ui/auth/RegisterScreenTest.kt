package ui.auth

import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.input.ImeAction
import ui.theme.ScentTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
abstract class RegisterScreenTest {
    private data class Submit(
        val username: String,
        val email: String,
        val displayName: String,
        val password: String,
    )

    private fun ComposeUiTest.registerScreen(
        onCreateAccountClick: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    ) {
        setContent {
            ScentTheme {
                RegisterScreen(onCreateAccountClick = onCreateAccountClick, onNavigateToLogin = {})
            }
        }
    }

    @Test
    fun `register Done on the password submits every field once and closes the keyboard`() =
        runComposeUiTest {
            val submits = mutableListOf<Submit>()
            registerScreen(onCreateAccountClick = { username, email, displayName, password ->
                submits += Submit(username, email, displayName, password)
            })
            onNodeWithContentDescription("Username").performTextInput("ada")
            onNodeWithContentDescription("Display name").performTextInput("Ada")
            onNodeWithContentDescription("Email address").performTextInput("ada@example.com")
            onNodeWithContentDescription("Password").performTextInput("password1")

            onNodeWithContentDescription("Password").performImeAction()

            assertEquals(listOf(Submit("ada", "ada@example.com", "Ada", "password1")), submits)
            onNodeWithContentDescription("Password").assertIsNotFocused()
        }

    @Test
    fun `register fields chain Next to a Done password`() =
        runComposeUiTest {
            registerScreen()

            listOf("Username", "Display name", "Email address").forEach { label ->
                onNodeWithContentDescription(label)
                    .assert(SemanticsMatcher.expectValue(SemanticsProperties.ImeAction, ImeAction.Next))
            }
            onNodeWithContentDescription("Password")
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.ImeAction, ImeAction.Done))
        }

    @Test
    fun `register saves the email and new password as the sign-in credentials`() =
        runComposeUiTest {
            registerScreen()

            onNodeWithContentDescription("Email address")
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentType, ContentType.NewUsername))
            onNodeWithContentDescription("Password")
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentType, ContentType.NewPassword))
            onNodeWithContentDescription("Username")
                .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentType))
        }
}

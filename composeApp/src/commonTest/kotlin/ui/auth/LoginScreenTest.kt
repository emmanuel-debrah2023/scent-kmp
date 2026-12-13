package ui.auth

import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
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
abstract class LoginScreenTest {
    private fun ComposeUiTest.loginScreen(onSignInClick: (String, String) -> Unit = { _, _ -> }) {
        setContent {
            ScentTheme {
                LoginScreen(onSignInClick = onSignInClick, onNavigateToRegister = {})
            }
        }
    }

    @Test
    fun `login email field moves to password with Next`() =
        runComposeUiTest {
            loginScreen()
            onNodeWithContentDescription("Email address").performTextInput("ada@example.com")

            onNodeWithContentDescription("Email address").performImeAction()

            onNodeWithContentDescription("Password").assertIsFocused()
        }

    @Test
    fun `login Done on the password submits the typed credentials once and closes the keyboard`() =
        runComposeUiTest {
            val submits = mutableListOf<Pair<String, String>>()
            loginScreen(onSignInClick = { email, password -> submits += email to password })
            onNodeWithContentDescription("Email address").performTextInput("ada@example.com")
            onNodeWithContentDescription("Password").performTextInput("password1")

            onNodeWithContentDescription("Password").performImeAction()

            assertEquals(listOf("ada@example.com" to "password1"), submits)
            onNodeWithContentDescription("Password").assertIsNotFocused()
        }

    @Test
    fun `login fields carry the sign-in autofill types and IME actions`() =
        runComposeUiTest {
            loginScreen()

            onNodeWithContentDescription("Email address")
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentType, ContentType.Username))
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.ImeAction, ImeAction.Next))
            onNodeWithContentDescription("Password")
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentType, ContentType.Password))
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.ImeAction, ImeAction.Done))
        }
}

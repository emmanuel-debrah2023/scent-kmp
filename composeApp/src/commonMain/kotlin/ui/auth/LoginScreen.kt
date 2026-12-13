package ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ui.auth.components.AuthDivider
import ui.auth.components.BrandWordmark
import ui.auth.components.PrimaryButton
import ui.auth.components.SecondaryButton
import ui.auth.components.emailKeyboardOptions
import ui.components.ScentLinkPrompt
import ui.components.ScentPasswordField
import ui.components.ScentTextField
import ui.components.buttons.ScentButtonRow
import ui.theme.ScentTheme

@Composable
fun LoginScreen(
    onSignInClick: (String, String) -> Unit,
    onNavigateToRegister: () -> Unit,
    isLoading: Boolean = false,
    errorMessage: String? = null,
    modifier: Modifier = Modifier,
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                // TODO(fix/auth-system-bar-insets): nothing owns the bar insets outside MainGraph, so when the
                // keyboard re-centres or scrolls this form the wordmark slides under the status bar.
                .imePadding()
                .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier =
                Modifier
                    .widthIn(max = 384.dp)
                    .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BrandWordmark(modifier = Modifier.padding(bottom = 64.dp))

            Text(
                text = "Welcome back",
                style =
                    MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Normal,
                        fontSize = 24.sp,
                    ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 32.dp),
            )

            // The email is the account identifier, so password managers pair it with the password.
            ScentTextField(
                value = email,
                onValueChange = { email = it },
                label = "Email address",
                modifier = Modifier.padding(bottom = 32.dp),
                keyboardOptions = emailKeyboardOptions,
                contentType = ContentType.Username,
            )

            ScentPasswordField(
                value = password,
                onValueChange = { password = it },
                label = "Password",
                modifier = Modifier.padding(bottom = 32.dp),
                keyboardActions =
                    KeyboardActions(onDone = {
                        focusManager.clearFocus()
                        onSignInClick(email, password)
                    }),
            )

            if (errorMessage != null) {
                Text(
                    text = errorMessage,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 16.dp),
                )
            }

            PrimaryButton(
                text = if (isLoading) "Signing In…" else "Sign In",
                onClick = { onSignInClick(email, password) },
                enabled = !isLoading,
                modifier = Modifier.padding(bottom = 32.dp),
            )

            AuthDivider(
                text = "or continue with",
                modifier = Modifier.padding(bottom = 32.dp),
            )

            ScentButtonRow(modifier = Modifier.fillMaxWidth()) {
                // TODO(feature/social-signin-client-wiring): POST /auth/google and
                // POST /auth/apple are both live on the server (see docs/auth.md Phase 2/3)
                // — only the client half is missing. Separately, see
                // fix/auth-buttons-missing-logo: this SecondaryButton wrapper doesn't
                // forward an icon param, so even once wired the provider logos won't render.
                SecondaryButton(
                    text = "Google",
                    onClick = { /* TODO: Phase 2 */ },
                )
                SecondaryButton(
                    text = "Apple",
                    onClick = { /* TODO: Phase 3 */ },
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            ScentLinkPrompt(
                prompt = "Don't have an account?",
                linkText = "Register",
                onLinkClick = onNavigateToRegister,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun LoginScreenPreview() {
    ScentTheme {
        LoginScreen(
            onSignInClick = { _, _ -> },
            onNavigateToRegister = {},
        )
    }
}

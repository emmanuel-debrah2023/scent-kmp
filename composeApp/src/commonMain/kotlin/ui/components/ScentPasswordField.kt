package ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import ui.accessibility.accessibleToggle
import ui.theme.ScentTheme

/**
 * A [ScentTextField] for passwords: masked text, the password keyboard (so the IME doesn't learn it)
 * and a "Show password" toggle at the end of the input.
 *
 * Whether the text is shown is held here, not hoisted: it is element state like focus, and no screen
 * acts on it. Pass [ContentType.NewPassword] on sign-up so password managers offer to save and suggest
 * one rather than fill. [imeAction] and [keyboardActions] work as on [ScentTextField]; the last field
 * of a form uses [ImeAction.Done] and submits from `onDone`.
 */
@Composable
fun ScentPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    contentType: ContentType = ContentType.Password,
    imeAction: ImeAction = ImeAction.Done,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    ScentTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        modifier = modifier,
        error = error,
        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions =
            KeyboardOptions(
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Password,
                imeAction = imeAction,
            ),
        keyboardActions = keyboardActions,
        contentType = contentType,
        trailingContent = {
            Box(
                modifier =
                    // The toggle sits left of the size modifier so its node reports the full 48dp target.
                    Modifier
                        .accessibleToggle(
                            value = passwordVisible,
                            label = "Show password",
                            onValueChange = { passwordVisible = it },
                        ).minimumInteractiveComponentSize(),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}

@Preview(showBackground = true)
@Composable
private fun ScentPasswordFieldPreview() {
    ScentTheme {
        ScentPasswordField(value = "hunter22", onValueChange = {}, label = "Password")
    }
}

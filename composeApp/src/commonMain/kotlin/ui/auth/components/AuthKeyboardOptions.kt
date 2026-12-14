package ui.auth.components

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType

// Keyboards for the Login and Register fields. Each moves on with Next; the password field (ScentPasswordField)
// sets its own keyboard and ends the form with Done.

/** Email: the email keyboard, no autocorrect or capitals. Shared by Login and Register. */
internal val emailKeyboardOptions =
    KeyboardOptions(
        capitalization = KeyboardCapitalization.None,
        autoCorrectEnabled = false,
        keyboardType = KeyboardType.Email,
        imeAction = ImeAction.Next,
    )

/** The @handle: plain ASCII, no autocorrect or capitals, since it must match the username rules. */
internal val usernameKeyboardOptions =
    KeyboardOptions(
        capitalization = KeyboardCapitalization.None,
        autoCorrectEnabled = false,
        keyboardType = KeyboardType.Ascii,
        imeAction = ImeAction.Next,
    )

/** A person's name: capitalise each word. */
internal val displayNameKeyboardOptions =
    KeyboardOptions(
        capitalization = KeyboardCapitalization.Words,
        imeAction = ImeAction.Next,
    )

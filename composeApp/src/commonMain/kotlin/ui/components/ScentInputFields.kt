package ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import ui.accessibility.accessibleLabel
import ui.accessibility.decorative
import ui.theme.ScentTheme
import ui.theme.ScentThemeExtras

internal const val TEXT_FIELD_TEXT_TAG = "scentTextField_text"
internal const val TEXT_FIELD_UNDERLINE_TAG = "scentTextField_underline"

/**
 * A bottom-border-only text input field.
 *
 * [label] sits above the input in label-uppercase style (labelLarge, uppercased). The input
 * itself carries the label for accessibility and the visible copy is decorative, so a screen
 * reader announces it once. [accessibilityLabel] overrides it when the visible copy is too
 * terse to be understood alone (e.g. "Min" → "Minimum price in pounds").
 * Border animates outline-variant → primary on focus, → error when [error] is set.
 * When [enabled] is false the border and text are muted to outline-variant.
 * [helperText] renders below the field in the same slot [error] uses — [error] always
 * wins when both are set, so a field never shows stale help text next to a live error.
 * With [singleLine] false the field keeps [minLines] of room and the text sits on the underline,
 * so a short entry never floats above its line (e.g. a bio); past [minLines] the field grows
 * downwards. The fixed [ui.theme.ScentSpacing.buttonHeight] only applies when [singleLine] is
 * true. [keyboardActions] handles the IME action chosen in [keyboardOptions] (e.g. Send).
 * [contentType] tells autofill and password managers what the field holds (Android autofill, iOS
 * `UITextContentType`); null means the field is not autofillable. [trailingContent] sits at the end
 * of the input row, above the underline (e.g. [ScentPasswordField]'s show-password toggle).
 */
@Composable
fun ScentTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    accessibilityLabel: String = label,
    enabled: Boolean = true,
    error: String? = null,
    helperText: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    contentType: ContentType? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    var isFocused by remember { mutableStateOf(false) }

    val borderColor by animateColorAsState(
        targetValue =
            when {
                !enabled -> MaterialTheme.colorScheme.outlineVariant
                error != null -> MaterialTheme.colorScheme.error
                isFocused -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outlineVariant
            },
        animationSpec =
            tween(
                durationMillis = ScentThemeExtras.motion.durationDefault,
                easing = ScentThemeExtras.motion.easingDefault,
            ),
        label = "scentTextField_border",
    )

    val textColor =
        if (enabled) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
    val textStyle = MaterialTheme.typography.bodyLarge.copy(color = textColor)
    // A multi-line field keeps minLines of room with the text at the bottom of it, on the underline,
    // so short text never floats lines above its line.
    val reservedTextHeight = with(LocalDensity.current) { (textStyle.lineHeight * minLines).toDp() }

    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    var fieldSize by remember { mutableStateOf(IntSize.Zero) }
    var inputBottom by remember { mutableFloatStateOf(0f) }
    if (!singleLine && isFocused) {
        KeepFieldBottomAboveKeyboard(
            requester = bringIntoViewRequester,
            lineHeight = textStyle.lineHeight,
            fieldSize = { fieldSize },
            inputBottom = { inputBottom },
        )
    }

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .bringIntoViewRequester(bringIntoViewRequester)
                .onSizeChanged { fieldSize = it },
    ) {
        // The input below carries the label for accessibility, so this visible copy is hidden
        // from it: TalkBack announces "Price, edit box" once rather than the label twice.
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.decorative(),
        )

        Spacer(modifier = Modifier.height(ScentThemeExtras.spacing.xs))

        Row(
            modifier = Modifier.fillMaxWidth().onPlaced { inputBottom = it.positionInParent().y + it.size.height },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier =
                    Modifier
                        .weight(1f)
                        .let {
                            if (singleLine) {
                                // TODO(fix/text-scaling-app-wide): fixed height on a container holding text clips it at
                                // large font scale; use heightIn(min = …) per design.md Text Scaling.
                                it.height(ScentThemeExtras.spacing.buttonHeight)
                            } else {
                                it.heightIn(min = ScentThemeExtras.spacing.buttonHeight)
                            }
                        }.accessibleLabel(accessibilityLabel)
                        // Autofill, not accessibility, so no ui/accessibility helper covers it.
                        .then(
                            if (contentType !=
                                null
                            ) {
                                Modifier.semantics { this.contentType = contentType }
                            } else {
                                Modifier
                            },
                        ).onFocusChanged { isFocused = it.isFocused },
                enabled = enabled,
                textStyle = textStyle,
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                singleLine = singleLine,
                visualTransformation = visualTransformation,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                decorationBox = { innerTextField ->
                    Box(
                        modifier =
                            if (singleLine) {
                                Modifier
                            } else {
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = reservedTextHeight)
                                    .padding(bottom = ScentThemeExtras.spacing.xs)
                            },
                        contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.BottomStart,
                    ) {
                        if (value.isEmpty() && placeholder.isNotEmpty()) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            )
                        }
                        Box(modifier = Modifier.testTag(TEXT_FIELD_TEXT_TAG)) { innerTextField() }
                    }
                },
            )
            trailingContent?.invoke()
        }

        HorizontalDivider(
            modifier = Modifier.fillMaxWidth().testTag(TEXT_FIELD_UNDERLINE_TAG),
            thickness = 1.dp,
            color = borderColor,
        )

        if (error != null) {
            Text(
                text = error,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = ScentThemeExtras.spacing.xxs),
            )
        } else if (helperText != null) {
            Text(
                text = helperText,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = ScentThemeExtras.spacing.xxs),
            )
        }
    }
}

/**
 * Compose keeps a focused input in view, but only the input itself: the underline and the helper or
 * error text below it end up under the keyboard. While the field is focused this keeps the strip from
 * its last text line down to its bottom edge in view, again whenever the keyboard inset changes (it
 * animates open after focus) or the field grows by a line. The strip, not the whole field, so a field
 * taller than the space above the keyboard keeps the line being typed on screen (ADR-0005).
 */
@Composable
private fun KeepFieldBottomAboveKeyboard(
    requester: BringIntoViewRequester,
    lineHeight: TextUnit,
    fieldSize: () -> IntSize,
    inputBottom: () -> Float,
) {
    val density = LocalDensity.current
    val ime = WindowInsets.ime
    LaunchedEffect(requester) {
        // collect, not collectLatest: the inset changes every frame while the keyboard animates, and
        // cancelling each in-flight scroll to start another kept the main thread busy. snapshotFlow
        // conflates, so after each scroll this runs once more with the latest inset and size.
        snapshotFlow { ime.getBottom(density) to fieldSize() }
            .collect { (_, size) ->
                val lineHeightPx = with(density) { lineHeight.toPx() }
                val top = (inputBottom() - lineHeightPx).coerceAtLeast(0f)
                requester.bringIntoView(Rect(0f, top, size.width.toFloat(), size.height.toFloat()))
            }
    }
}

/**
 * A rounded search input with a leading search icon.
 *
 * Uses [surfaceContainerHigh] as the container background with a 1dp border that
 * animates from outline-variant to primary on focus. No label above.
 */
@Composable
fun ScentSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search",
    enabled: Boolean = true,
) {
    var isFocused by remember { mutableStateOf(false) }

    val borderColor by animateColorAsState(
        targetValue =
            if (isFocused && enabled) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        animationSpec =
            tween(
                durationMillis = ScentThemeExtras.motion.durationDefault,
                easing = ScentThemeExtras.motion.easingDefault,
            ),
        label = "scentSearchBar_border",
    )

    val textColor =
        if (enabled) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier =
            modifier
                .fillMaxWidth()
                // TODO(fix/text-scaling-app-wide): fixed height on a container holding text clips it at large font
                // scale; use heightIn(min = …) per design.md Text Scaling.
                .height(ScentThemeExtras.spacing.buttonHeight)
                .onFocusChanged { isFocused = it.isFocused },
        enabled = enabled,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = textColor),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        singleLine = true,
        decorationBox = { innerTextField ->
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(1.dp, borderColor, MaterialTheme.shapes.medium)
                        .padding(horizontal = ScentThemeExtras.spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    modifier = Modifier.size(ScentThemeExtras.spacing.iconSizeMedium),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.width(ScentThemeExtras.spacing.xs))
                Box(modifier = Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        )
                    }
                    innerTextField()
                }
            }
        },
    )
}

@Preview(showBackground = true)
@Composable
private fun ScentTextFieldEmptyPreview() {
    ScentTheme {
        ScentTextField(value = "", onValueChange = {}, label = "Email", placeholder = "you@example.com")
    }
}

@Preview(showBackground = true)
@Composable
private fun ScentTextFieldWithValuePreview() {
    ScentTheme {
        ScentTextField(value = "hello@scent.app", onValueChange = {}, label = "Email")
    }
}

@Preview(showBackground = true)
@Composable
private fun ScentTextFieldErrorPreview() {
    ScentTheme {
        ScentTextField(
            value = "bad",
            onValueChange = {},
            label = "Email",
            error = "Enter a valid email address",
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ScentTextFieldDisabledPreview() {
    ScentTheme {
        ScentTextField(value = "", onValueChange = {}, label = "Email", enabled = false)
    }
}

@Preview(showBackground = true)
@Composable
private fun ScentTextFieldHelperTextPreview() {
    ScentTheme {
        ScentTextField(
            value = "Emmanuel Debrah",
            onValueChange = {},
            label = "Display name",
            helperText = "Shown on your listings, reviews and messages",
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ScentTextFieldMultiLinePreview() {
    ScentTheme {
        ScentTextField(
            value = "Fragrance collector. Niche over designer, always.",
            onValueChange = {},
            label = "Bio",
            placeholder = "A line about your taste in fragrance",
            helperText = "Optional",
            singleLine = false,
            minLines = 3,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ScentSearchBarEmptyPreview() {
    ScentTheme {
        ScentSearchBar(value = "", onValueChange = {})
    }
}

@Preview(showBackground = true)
@Composable
private fun ScentSearchBarWithValuePreview() {
    ScentTheme {
        ScentSearchBar(value = "Sauvage", onValueChange = {})
    }
}

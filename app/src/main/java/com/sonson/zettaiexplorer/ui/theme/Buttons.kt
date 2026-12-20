package com.sonson.zettaiexplorer.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp

// The four roles of a button (docs/DESIGN.md, "Buttons"): primary (one per screen), secondary, quiet and destructive. Material's own
// buttons are pills whatever the theme says; these take the corners of the style (2 dp in Ma, square in Ink), 48 dp of height and the
// colours of the scheme, so no screen chooses a shape, a size or a colour for a button.

private val ButtonHeight = 48.dp
private val ButtonPadding = PaddingValues(horizontal = 20.dp)
private val QuietPadding = PaddingValues(horizontal = 12.dp)

@Composable
private fun disabledContent() = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)

/** The action the screen exists for: filled with the accent. Keep one per screen. */
@Composable
fun PrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = ButtonHeight),
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.primary,
            contentColor = colors.onPrimary,
            disabledContainerColor = colors.surfaceContainerHighest,
            disabledContentColor = disabledContent(),
        ),
        contentPadding = ButtonPadding,
        content = content,
    )
}

/** Another useful action, next to the primary one or alone: a thin outline, no fill. */
@Composable
fun SecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = ButtonHeight),
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onSurface, disabledContentColor = disabledContent()),
        border = BorderStroke(1.dp, if (enabled) colors.outline else colors.outlineVariant),
        contentPadding = ButtonPadding,
        content = content,
    )
}

/**
 * What is done without thinking or can be undone (Cancel, Select all, Reset, Replace the original): accent text with an underline, so it
 * still reads as something to press.
 */
@Composable
fun QuietButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = ButtonHeight),
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.textButtonColors(contentColor = colors.primary, disabledContentColor = disabledContent()),
        contentPadding = QuietPadding,
    ) {
        ProvideTextStyle(LocalTextStyle.current.copy(textDecoration = if (enabled) TextDecoration.Underline else TextDecoration.None)) {
            content()
        }
    }
}

/**
 * What deletes or throws away: an outline in the error colour. [solid] fills it, for the last confirmation of something that cannot be
 * undone only.
 */
@Composable
fun DangerButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    solid: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    if (solid) {
        Button(
            onClick = onClick,
            modifier = modifier.heightIn(min = ButtonHeight),
            enabled = enabled,
            shape = MaterialTheme.shapes.small,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.error,
                contentColor = colors.onError,
                disabledContainerColor = colors.surfaceContainerHighest,
                disabledContentColor = disabledContent(),
            ),
            contentPadding = ButtonPadding,
            content = content,
        )
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier.heightIn(min = ButtonHeight),
            enabled = enabled,
            shape = MaterialTheme.shapes.small,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.error, disabledContentColor = disabledContent()),
            border = BorderStroke(1.dp, if (enabled) colors.error else colors.outlineVariant),
            contentPadding = ButtonPadding,
            content = content,
        )
    }
}

/** The height of an outlined text field (Material's 56 dp), which a button attached to one must match. */
private val FieldHeight = 56.dp

/** A square button attached to a text field, at its height (56 dp, the field's): the action of that field ("add this tag"), an icon only. */
@Composable
fun FieldActionButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.size(FieldHeight),
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onSurface, disabledContentColor = disabledContent()),
        border = BorderStroke(1.dp, if (enabled) colors.outline else colors.outlineVariant),
        contentPadding = PaddingValues(0.dp),
    ) {
        Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(24.dp))
    }
}

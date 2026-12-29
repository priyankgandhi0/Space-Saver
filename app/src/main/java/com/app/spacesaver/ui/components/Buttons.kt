package com.app.spacesaver.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.app.spacesaver.ui.theme.Dimens
import com.app.spacesaver.ui.theme.SpaceSaverTheme
import androidx.compose.foundation.layout.Column

private val ButtonShape = RoundedCornerShape(Dimens.PillRadius)

// heightIn (not height) so text still fits at 200% font scale.
private fun Modifier.buttonSize() = fillMaxWidth().heightIn(min = Dimens.ButtonHeight)

/** Solid pill in the text colour (black in light, white in dark). */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        modifier = modifier.buttonSize(),
        enabled = enabled,
        shape = ButtonShape,
    ) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

/** Quiet text button under a primary action: Cancel, Not now, Scan again. */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = Dimens.MinTouchTarget),
        enabled = enabled,
        shape = ButtonShape,
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
    ) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

/** Final delete action only. */
@Composable
fun DangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        modifier = modifier.buttonSize(),
        enabled = enabled,
        shape = ButtonShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
        ),
    ) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

@Preview(showBackground = true)
@Composable
private fun ButtonsPreview() {
    SpaceSaverTheme {
        Column {
            PrimaryButton("Review 14 files", {})
            SecondaryButton("Not now", {})
            DangerButton("Delete 14 files", {})
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ButtonsDarkPreview() {
    SpaceSaverTheme(darkTheme = true) {
        Column {
            PrimaryButton("Review 14 files", {})
            SecondaryButton("Not now", {})
            DangerButton("Delete 14 files", {})
        }
    }
}

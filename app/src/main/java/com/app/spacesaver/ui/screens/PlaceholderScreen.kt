package com.app.spacesaver.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.app.spacesaver.ui.components.PrimaryButton
import com.app.spacesaver.ui.components.SecondaryButton
import com.app.spacesaver.ui.theme.Dimens
import com.app.spacesaver.ui.theme.SpaceSaverTheme

/** Temporary stand-in for a real screen. Remove each use as its phase is built. */
@Composable
fun PlaceholderScreen(
    title: String,
    links: List<Pair<String, String>>,
    onNavigate: (String) -> Unit,
    canGoBack: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(Dimens.ScreenGutter),
        verticalArrangement = Arrangement.spacedBy(Dimens.Md),
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Text(
            "Placeholder - built in a later phase.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        links.forEach { (route, label) ->
            PrimaryButton(text = "Go to $label", onClick = { onNavigate(route) })
        }
        if (canGoBack) SecondaryButton(text = "Back", onClick = onBack)
    }
}

@Preview(showBackground = true)
@Composable
private fun PlaceholderScreenPreview() {
    SpaceSaverTheme {
        PlaceholderScreen("Home", listOf("x" to "Category detail"), {}, canGoBack = true, onBack = {})
    }
}

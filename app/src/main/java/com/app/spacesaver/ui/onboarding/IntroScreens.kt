package com.app.spacesaver.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.app.spacesaver.R
import com.app.spacesaver.ui.components.LogoMark
import com.app.spacesaver.ui.components.PrimaryButton
import com.app.spacesaver.ui.components.SecondaryButton
import com.app.spacesaver.ui.theme.Dimens
import com.app.spacesaver.ui.theme.SpaceSaverTheme
import kotlinx.coroutines.launch

/** Brand screen shown while the first-run flag is read. No artificial delay. */
@Composable
fun SplashScreen(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Dimens.Lg)) {
            LogoMark(
                background = MaterialTheme.colorScheme.onPrimary,
                bars = MaterialTheme.colorScheme.primary,
                size = 112.dp,
            )
            Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}

private data class IntroPage(val icon: ImageVector, val title: Int, val body: Int)

private val pages = listOf(
    IntroPage(Icons.Rounded.Visibility, R.string.onboarding_1_title, R.string.onboarding_1_body),
    IntroPage(Icons.Rounded.TaskAlt, R.string.onboarding_2_title, R.string.onboarding_2_body),
)

/** Two pages: what it does; you approve every deletion. */
@Composable
fun OnboardingScreen(onFinished: () -> Unit, modifier: Modifier = Modifier) {
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == pages.lastIndex

    Column(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = Dimens.ScreenGutter),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (!last) TextButton(onClick = onFinished) { Text(stringResource(R.string.action_skip)) }
            else Spacer(Modifier.height(48.dp))
        }
        HorizontalPager(pager, Modifier.weight(1f)) { index ->
            val page = pages[index]
            Column(
                Modifier
                    .fillMaxSize()
                    .widthIn(max = Dimens.ContentMaxWidth),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    Modifier
                        .size(160.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(page.icon, null, Modifier.size(72.dp), tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(Dimens.Xxxl))
                Text(
                    stringResource(page.title),
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(Dimens.Md))
                Text(
                    stringResource(page.body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.Sm), modifier = Modifier.padding(vertical = Dimens.Lg)) {
            repeat(pages.size) { i ->
                val active = i == pager.currentPage
                Box(
                    Modifier
                        .size(if (active) 24.dp else 8.dp, 8.dp)
                        .clip(CircleShape)
                        .background(
                            if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        ),
                )
            }
        }
        PrimaryButton(
            text = stringResource(if (last) R.string.action_get_started else R.string.action_next),
            onClick = {
                if (last) onFinished() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
            },
            modifier = Modifier.widthIn(max = Dimens.ContentMaxWidth),
        )
        Spacer(Modifier.height(Dimens.Xl))
    }
}

/** Reason, Allow, Not now. Shown when a feature needs media access for the first time. */
@Composable
fun PermissionScreen(
    onAllow: () -> Unit,
    onNotNow: () -> Unit,
    deniedBefore: Boolean,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    /** Overrides for other permissions, e.g. All files access. Null keeps the media wording. */
    titleRes: Int? = null,
    bodyRes: Int? = null,
) {
    Column(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(Dimens.ScreenGutter),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier
                .weight(1f)
                .widthIn(max = Dimens.ContentMaxWidth),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier
                    .size(120.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Lock, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(Dimens.Xxl))
            Text(
                stringResource(titleRes ?: if (deniedBefore) R.string.permission_denied_title else R.string.permission_title),
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(Dimens.Md))
            Text(
                stringResource(bodyRes ?: if (deniedBefore) R.string.permission_denied_body else R.string.permission_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (!deniedBefore && titleRes == null) {
                Spacer(Modifier.height(Dimens.Md))
                Text(
                    stringResource(R.string.permission_partial_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Column(Modifier.widthIn(max = Dimens.ContentMaxWidth), verticalArrangement = Arrangement.spacedBy(Dimens.Sm)) {
            PrimaryButton(
                text = stringResource(if (deniedBefore) R.string.action_open_settings else R.string.action_allow),
                onClick = if (deniedBefore) onOpenSettings else onAllow,
            )
            SecondaryButton(stringResource(R.string.action_not_now), onNotNow)
        }
    }
}

@Preview(showBackground = true, heightDp = 700)
@Composable
private fun OnboardingPreview() {
    SpaceSaverTheme { OnboardingScreen(onFinished = {}) }
}

@Preview(showBackground = true, heightDp = 700)
@Composable
private fun SplashPreview() {
    SpaceSaverTheme { SplashScreen() }
}

@Preview(showBackground = true, heightDp = 700)
@Composable
private fun PermissionPreview() {
    SpaceSaverTheme(darkTheme = true) { PermissionScreen({}, {}, deniedBefore = false, onOpenSettings = {}) }
}

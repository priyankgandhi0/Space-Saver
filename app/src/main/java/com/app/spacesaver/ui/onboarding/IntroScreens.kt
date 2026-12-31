package com.app.spacesaver.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.spacesaver.R
import com.app.spacesaver.ui.components.IconChip
import com.app.spacesaver.ui.components.Kicker
import com.app.spacesaver.ui.components.LogoMark
import com.app.spacesaver.ui.components.PrimaryButton
import com.app.spacesaver.ui.components.SecondaryButton
import com.app.spacesaver.ui.components.SplashBackground
import com.app.spacesaver.ui.theme.Dimens
import com.app.spacesaver.ui.theme.SpaceSaverTheme
import kotlinx.coroutines.launch

/** Brand screen shown while the first-run flag is read. No artificial delay. */
@Composable
fun SplashScreen(modifier: Modifier = Modifier) {
    // The bar sits exactly where the system splash draws it, so nothing moves on hand-over.
    Box(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        SplashBackground(Modifier.fillMaxSize())
        LogoMark(
            background = Color.Transparent,
            free = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.16f),
            size = 192.dp,
        )
        Text(
            stringResource(R.string.app_name),
            modifier = Modifier.offset(y = 56.dp),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

private data class IntroPage(val title: Int, val body: Int)

private val pages = listOf(
    IntroPage(R.string.onboarding_1_title, R.string.onboarding_1_body),
    IntroPage(R.string.onboarding_2_title, R.string.onboarding_2_body),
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
        Row(
            Modifier
                .fillMaxWidth()
                .widthIn(max = Dimens.ContentMaxWidth),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LogoMark(
                background = MaterialTheme.colorScheme.primary,
                free = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f),
                size = 32.dp,
            )
            if (!last) TextButton(onClick = onFinished) { Text(stringResource(R.string.action_skip)) }
            else Spacer(Modifier.height(48.dp))
        }
        HorizontalPager(pager, Modifier.weight(1f)) { index ->
            val page = pages[index]
            Column(
                Modifier
                    .fillMaxSize()
                    .widthIn(max = Dimens.ContentMaxWidth),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.Bottom,
            ) {
                Kicker("%02d / %02d".format(index + 1, pages.size))
                Spacer(Modifier.height(Dimens.Md))
                Text(
                    stringResource(page.title),
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 42.sp,
                        lineHeight = 46.sp,
                        letterSpacing = (-1.5).sp
                    ),
                )
                Spacer(Modifier.height(Dimens.Lg))
                Text(
                    stringResource(page.body),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 16.sp,
                        lineHeight = 24.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Dimens.Xxl))
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(vertical = Dimens.Lg)
        ) {
            repeat(pages.size) { i ->
                val active = i == pager.currentPage
                Box(
                    Modifier
                        .size(22.dp, 4.dp)
                        .clip(CircleShape)
                        .background(
                            if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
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
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.Bottom,
        ) {
            IconChip(Icons.Outlined.Lock, size = 52.dp)
            Spacer(Modifier.height(Dimens.Xl))
            Text(
                stringResource(
                    titleRes
                        ?: if (deniedBefore) R.string.permission_denied_title else R.string.permission_title
                ),
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 34.sp,
                    lineHeight = 40.sp,
                    letterSpacing = (-1.2).sp
                ),
            )
            Spacer(Modifier.height(Dimens.Md))
            Text(
                stringResource(
                    bodyRes
                        ?: if (deniedBefore) R.string.permission_denied_body else R.string.permission_body
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!deniedBefore && titleRes == null) {
                Spacer(Modifier.height(Dimens.Md))
                Text(
                    stringResource(R.string.permission_partial_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(Dimens.Xxl))
        }
        Column(
            Modifier.widthIn(max = Dimens.ContentMaxWidth),
            verticalArrangement = Arrangement.spacedBy(Dimens.Xs)
        ) {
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
private fun OnboardingDarkPreview() {
    SpaceSaverTheme(darkTheme = true) { OnboardingScreen(onFinished = {}) }
}

@Preview(showBackground = true, heightDp = 700)
@Composable
private fun SplashPreview() {
    SpaceSaverTheme { SplashScreen() }
}

@Preview(showBackground = true, heightDp = 700)
@Composable
private fun SplashDarkPreview() {
    SpaceSaverTheme(darkTheme = true) { SplashScreen() }
}

@Preview(showBackground = true, heightDp = 700)
@Composable
private fun PermissionPreview() {
    SpaceSaverTheme(darkTheme = true) {
        PermissionScreen(
            {},
            {},
            deniedBefore = false,
            onOpenSettings = {})
    }
}

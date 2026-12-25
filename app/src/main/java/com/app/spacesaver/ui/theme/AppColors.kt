package com.app.spacesaver.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * The ONLY place hex colour values live. Screens use MaterialTheme.colorScheme or AppTheme.extra.
 * Values come from docs/DESIGN_SPEC.md section 2.
 */

/** Colours that have no Material 3 slot. */
@Immutable
data class ExtraColors(
    val accent: Color,
    val warning: Color,
    /** Hero card gradient and the text/ring colour drawn on it. */
    val heroStart: Color,
    val heroEnd: Color,
    val onHero: Color,
    val chartApps: Color,
    val chartVideos: Color,
    val chartPhotos: Color,
    val chartAudio: Color,
    val chartDocuments: Color,
    val chartOther: Color,
)

internal val LightExtraColors = ExtraColors(
    accent = Color(0xFF0D9488),
    warning = Color(0xFFB45309),
    heroStart = Color(0xFF4F46E5),
    heroEnd = Color(0xFF7C3AED),
    onHero = Color(0xFFFFFFFF),
    chartApps = Color(0xFF4F46E5),
    chartVideos = Color(0xFFEC4899),
    chartPhotos = Color(0xFFF59E0B),
    chartAudio = Color(0xFF0D9488),
    chartDocuments = Color(0xFF0284C7),
    chartOther = Color(0xFF94A3B8),
)

internal val DarkExtraColors = ExtraColors(
    accent = Color(0xFF2DD4BF),
    warning = Color(0xFFFBBF24),
    heroStart = Color(0xFF2D2A5E),
    heroEnd = Color(0xFF45307F),
    onHero = Color(0xFFE8E7FF),
    chartApps = Color(0xFFA5B4FC),
    chartVideos = Color(0xFFEC4899),
    chartPhotos = Color(0xFFF59E0B),
    chartAudio = Color(0xFF0D9488),
    chartDocuments = Color(0xFF38BDF8),
    chartOther = Color(0xFF94A3B8),
)

internal val LightColorScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF4F46E5),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE8E7FF),
    onPrimaryContainer = Color(0xFF1E1B4B),
    background = Color(0xFFF7F7FC),
    onBackground = Color(0xFF1A1B2E),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A1B2E),
    surfaceVariant = Color(0xFFEEEEF7),
    onSurfaceVariant = Color(0xFF5A5F78),
    outline = Color(0xFFDCDDEA),
    outlineVariant = Color(0xFFDCDDEA),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF),
)

internal val DarkColorScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFA5B4FC),
    onPrimary = Color(0xFF1E1B4B),
    primaryContainer = Color(0xFF2D2A5E),
    onPrimaryContainer = Color(0xFFE8E7FF),
    background = Color(0xFF0F1020),
    onBackground = Color(0xFFE8E8F5),
    surface = Color(0xFF191A2E),
    onSurface = Color(0xFFE8E8F5),
    surfaceVariant = Color(0xFF25273F),
    onSurfaceVariant = Color(0xFFA3A7C2),
    outline = Color(0xFF343652),
    outlineVariant = Color(0xFF343652),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
)

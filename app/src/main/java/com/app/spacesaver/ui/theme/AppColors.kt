package com.app.spacesaver.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * The ONLY place hex colour values live. Screens use MaterialTheme.colorScheme or AppTheme.extra.
 *
 * Editorial look: near-monochrome. `primary` is the text colour itself (black in light, white in dark), so primary
 * buttons and checked circles are monochrome. The indigo [ExtraColors.accent] is used sparingly: icon chips, links, switches.
 */

/** Colours that have no Material 3 slot. */
@Immutable
data class ExtraColors(
    /** Indigo for icon glyphs, links and the "on" switch. */
    val accent: Color,
    val warning: Color,
    /** Background of the storage bar track and other empty bars. */
    val track: Color,
    val chartApps: Color,
    val chartVideos: Color,
    val chartPhotos: Color,
    val chartAudio: Color,
    val chartDocuments: Color,
    val chartOther: Color,
)

internal val LightExtraColors = ExtraColors(
    accent = Color(0xFF4F46E5),
    warning = Color(0xFFB45309),
    track = Color(0xFFE6E6F0),
    chartApps = Color(0xFF6366F1),
    chartVideos = Color(0xFFF59E0B),
    chartPhotos = Color(0xFF10B981),
    chartAudio = Color(0xFFEC4899),
    chartDocuments = Color(0xFF06B6D4),
    chartOther = Color(0xFFB8BAD6),
)

internal val DarkExtraColors = ExtraColors(
    accent = Color(0xFF8B93FF),
    warning = Color(0xFFFBBF24),
    track = Color(0xFF2A2A38),
    chartApps = Color(0xFF6366F1),
    chartVideos = Color(0xFFF59E0B),
    chartPhotos = Color(0xFF10B981),
    chartAudio = Color(0xFFEC4899),
    chartDocuments = Color(0xFF06B6D4),
    chartOther = Color(0xFF555878),
)

internal val LightColorScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF16162A),
    onPrimary = Color(0xFFFAFAFC),
    primaryContainer = Color(0xFFEEEFF8),
    onPrimaryContainer = Color(0xFF16162A),
    secondaryContainer = Color(0xFFEEEFF8),
    onSecondaryContainer = Color(0xFF16162A),
    background = Color(0xFFFAFAFC),
    onBackground = Color(0xFF16162A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF16162A),
    surfaceVariant = Color(0xFFEEEFF8),
    onSurfaceVariant = Color(0xFF707088),
    outline = Color(0xFFE8E8F0),
    outlineVariant = Color(0xFFE8E8F0),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF),
)

internal val DarkColorScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFEEEEF8),
    onPrimary = Color(0xFF101017),
    primaryContainer = Color(0xFF22222E),
    onPrimaryContainer = Color(0xFFEEEEF8),
    secondaryContainer = Color(0xFF22222E),
    onSecondaryContainer = Color(0xFFEEEEF8),
    background = Color(0xFF101017),
    onBackground = Color(0xFFEEEEF8),
    surface = Color(0xFF1A1A24),
    onSurface = Color(0xFFEEEEF8),
    surfaceVariant = Color(0xFF22222E),
    onSurfaceVariant = Color(0xFF9A9AB4),
    outline = Color(0xFF25252F),
    outlineVariant = Color(0xFF25252F),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
)

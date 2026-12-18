package com.quarkmovietv.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object TvColors {
    val Background = Color(0xFF0B0E14)
    val Surface = Color(0xFF151B26)
    val SurfaceVariant = Color(0xFF1E2736)
    val Border = Color(0xFF2B374B)
    val Primary = Color(0xFF3B82F6)
    val PrimaryGlow = Color(0xFF60A5FA)
    val AccentGold = Color(0xFFF59E0B)
    val Success = Color(0xFF10B981)
    val Danger = Color(0xFFEF4444)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
}

private val CinemaDarkScheme = darkColorScheme(
    primary = TvColors.Primary,
    secondary = TvColors.AccentGold,
    background = TvColors.Background,
    surface = TvColors.Surface,
    surfaceVariant = TvColors.SurfaceVariant,
    onPrimary = Color.White,
    onBackground = TvColors.TextPrimary,
    onSurface = TvColors.TextPrimary,
    onSurfaceVariant = TvColors.TextSecondary,
    error = TvColors.Danger
)

@Composable
fun QuarkMovieTvTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CinemaDarkScheme,
        content = content
    )
}

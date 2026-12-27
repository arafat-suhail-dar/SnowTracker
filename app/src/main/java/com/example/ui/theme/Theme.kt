package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class SnowGlassTokens(
    val glassFill: Color,
    val glassFillStrong: Color,
    val glassBorder: Color,
    val scrimTop: Color,
    val scrimBottom: Color,
    val onGlassPrimary: Color,
    val onGlassSecondary: Color,
    val navBarContainer: Color,
    val isDark: Boolean,
)

private val DarkGlassTokens = SnowGlassTokens(
    glassFill = Color(0x990D2036),
    glassFillStrong = Color(0xCC0A192C),
    glassBorder = Color(0x40BAE6FD),
    scrimTop = Color(0x88040C17),
    scrimBottom = Color(0xD9050F1E),
    onGlassPrimary = SnowWhite,
    onGlassSecondary = FrostMist,
    navBarContainer = Color(0xDD071324),
    isDark = true,
)

private val LightGlassTokens = SnowGlassTokens(
    glassFill = Color(0xC7FFFFFF),
    glassFillStrong = Color(0xE8F7FBFF),
    glassBorder = Color(0x800284C7),
    scrimTop = Color(0x520C223B),
    scrimBottom = Color(0xC4EBF3FA),
    onGlassPrimary = DeepAlpineNavy,
    onGlassSecondary = AlpineMuted,
    navBarContainer = Color(0xEBEDF5FC),
    isDark = false,
)

val LocalSnowGlass = staticCompositionLocalOf { DarkGlassTokens }

private val DarkColorScheme = darkColorScheme(
    primary = IceCyan,
    onPrimary = ArcticNavyDeep,
    primaryContainer = ArcticSlate,
    onPrimaryContainer = IceCyanBright,
    secondary = AuroraTeal,
    onSecondary = ArcticNavyDeep,
    secondaryContainer = Color(0xFF134E4A),
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = ManualAmber,
    onTertiary = ArcticNavyDeep,
    background = ArcticNavyDeep,
    onBackground = SnowWhite,
    surface = ArcticNavy,
    onSurface = SnowWhite,
    surfaceVariant = ArcticNavySurface,
    onSurfaceVariant = FrostMist,
    outline = Color(0xFF314D6D),
    outlineVariant = Color(0xFF1D3552),
    error = AlertCoral,
    onError = ArcticNavyDeep,
)

private val LightColorScheme = lightColorScheme(
    primary = AlpinePrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = DeepAlpineNavy,
    secondary = AlpineSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF042F2E),
    tertiary = ManualAmberDark,
    onTertiary = Color.White,
    background = GlacierBackground,
    onBackground = DeepAlpineNavy,
    surface = GlacierSurface,
    onSurface = DeepAlpineNavy,
    surfaceVariant = GlacierSurfaceAlt,
    onSurfaceVariant = AlpineMuted,
    outline = Color(0xFFB5CCE0),
    outlineVariant = Color(0xFFD5E4F0),
    error = Color(0xFFE11D48),
    onError = Color.White,
)

val SnowTrackerShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
)

@Composable
fun SnowTrackerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val glassTokens = if (darkTheme) DarkGlassTokens else LightGlassTokens
    CompositionLocalProvider(LocalSnowGlass provides glassTokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SnowTrackerTypography,
            shapes = SnowTrackerShapes,
            content = content,
        )
    }
}

package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class ThemeMode {
    LIGHT, DARK, SYSTEM
}

private val LightColors = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = EmeraldDark,
    secondary = GoldAccent,
    onSecondary = Color.White,
    secondaryContainer = GoldContainerLight,
    onSecondaryContainer = Color(0xFF2B2000),
    tertiary = EmeraldLight,
    onTertiary = Color.White,
    background = SurfaceLight,
    onBackground = Color(0xFF0F1D17),
    surface = SurfaceCardLight,
    onSurface = Color(0xFF0F1D17),
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = Color(0xFF3E5249),
    outline = Color(0xFF70857B),
    error = ErrorRed,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = Color(0xFF410002)
)

private val DarkColors = darkColorScheme(
    primary = EmeraldLight,
    onPrimary = Color(0xFF002116),
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = Color(0xFFA3F2D4),
    secondary = GoldBright,
    onSecondary = Color(0xFF281D00),
    secondaryContainer = GoldContainerDark,
    onSecondaryContainer = Color(0xFFFFE088),
    tertiary = EmeraldPrimary,
    onTertiary = Color.White,
    background = SurfaceDark,
    onBackground = Color(0xFFE3EFE9),
    surface = SurfaceCardDark,
    onSurface = Color(0xFFE3EFE9),
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = Color(0xFFB5C9BF),
    outline = Color(0xFF5D7469),
    error = ErrorDark,
    onError = Color(0xFF690005),
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFFDAD6)
)

val BankTrackerShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun BankTrackerTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = BankTrackerTypography,
        shapes = BankTrackerShapes,
        content = content
    )
}

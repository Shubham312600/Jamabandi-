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

private val LightColorScheme = lightColorScheme(
    primary = RoyalNavyPrimary,
    onPrimary = OnRoyalNavyPrimary,
    primaryContainer = IceBlueContainer,
    onPrimaryContainer = OnIceBlueContainer,
    secondary = SecondaryBlue,
    onSecondary = OnSecondaryBlue,
    secondaryContainer = SkyBlueContainer,
    onSecondaryContainer = OnSkyBlueContainer,
    tertiary = BrightTurquoise,
    onTertiary = OnBrightTurquoise,
    tertiaryContainer = TurquoiseWashContainer,
    onTertiaryContainer = OnTurquoiseWashContainer,
    background = CoolSlateBackground,
    onBackground = PrimaryInk,
    surface = PureSurface,
    onSurface = PrimaryInk,
    surfaceVariant = CoolTintSurfaceVariant,
    onSurfaceVariant = SecondarySlateText,
    outline = CrispOutline,
    outlineVariant = SubtleDivider,
    error = CivicAlertRed,
    onError = OnCivicAlertRed,
    errorContainer = CivicAlertContainer,
    onErrorContainer = OnCivicAlertContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkSkyPrimary,
    onPrimary = OnDarkSkyPrimary,
    primaryContainer = DarkNavyContainer,
    onPrimaryContainer = OnDarkNavyContainer,
    secondary = DarkTurquoiseSecondary,
    onSecondary = OnDarkTurquoiseSecondary,
    secondaryContainer = DarkTurquoiseContainer,
    onSecondaryContainer = OnDarkTurquoiseContainer,
    tertiary = DarkIceTertiary,
    onTertiary = OnDarkIceTertiary,
    tertiaryContainer = DarkIceContainer,
    onTertiaryContainer = OnDarkIceContainer,
    background = MidnightNavyBackground,
    onBackground = CrispIceInk,
    surface = DeepSlateNavySurface,
    onSurface = CrispIceInk,
    surfaceVariant = ElevatedNavySurface,
    onSurfaceVariant = MutedSlateBlueDark,
    outline = NavyBorderDark,
    outlineVariant = NavyBorderDark,
    error = StatusError,
    onError = Color(0xFF3B0C10),
    errorContainer = StatusErrorContainer,
    onErrorContainer = Color(0xFFFCDADA)
)

val JamabandiShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun JamabandiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = JamabandiTypography,
        shapes = JamabandiShapes,
        content = content
    )
}

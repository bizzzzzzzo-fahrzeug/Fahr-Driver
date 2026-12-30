package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object FahrSpace {
    val inline = 4.dp
    val stack = 8.dp
    val item = 12.dp
    val inset = 16.dp
    val margin = 20.dp
    val group = 32.dp
    val pause = 48.dp
    val hero = 96.dp
}

object FahrRadius {
    val control = 12.dp
    val card = 20.dp
    val hero = 28.dp
}

@Immutable
data class FahrExtras(
    val isDark: Boolean,
    val signFill: Color = SignFill,
    val signInk: Color = SignInk,
    val approachRoute: Color = ApproachRouteLight,
    val approachRouteCasing: Color = ApproachRouteCasing,
    val plateFace: Color = PlateFace,
    val plateInk: Color = PlateInk,
    val plateBand: Color = PlateBand,
    val plateBandInk: Color = PlateBandInk,
    val cardContainer: Color,
    val secondaryContainer: Color,
    val mutedForeground: Color,
    val depthBorder: BorderStroke,
    val cardElevation: Dp,
)

val LocalFahrExtras = staticCompositionLocalOf {
    FahrExtras(
        isDark = false,
        cardContainer = LightCard,
        secondaryContainer = LightSecondary,
        mutedForeground = LightMutedForeground,
        depthBorder = BorderStroke(1.dp, LightDepthBorder),
        cardElevation = 4.dp,
    )
}

private val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightPrimaryForeground,
    secondary = LightSecondary,
    onSecondary = LightForeground,
    background = LightBackground,
    onBackground = LightForeground,
    surface = LightBackground,
    onSurface = LightForeground,
    surfaceVariant = LightCard,
    onSurfaceVariant = LightMutedForeground,
    surfaceContainerLowest = LightCard,
    surfaceContainerLow = LightCard,
    surfaceContainer = LightCard,
    surfaceContainerHigh = LightSecondary,
    surfaceContainerHighest = LightSecondary,
    secondaryContainer = LightSecondary,
    onSecondaryContainer = LightForeground,
    error = LightDestructive,
    onError = LightDestructiveForeground,
    outline = LightBorder,
    outlineVariant = LightBorder,
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkPrimaryForeground,
    secondary = DarkSecondary,
    onSecondary = DarkForeground,
    background = DarkBackground,
    onBackground = DarkForeground,
    surface = DarkBackground,
    onSurface = DarkForeground,
    surfaceVariant = DarkCard,
    onSurfaceVariant = DarkMutedForeground,
    surfaceContainerLowest = DarkCard,
    surfaceContainerLow = DarkCard,
    surfaceContainer = DarkCard,
    surfaceContainerHigh = DarkSecondary,
    surfaceContainerHighest = DarkSecondary,
    secondaryContainer = DarkSecondary,
    onSecondaryContainer = DarkForeground,
    error = DarkDestructive,
    onError = DarkDestructiveForeground,
    outline = DarkBorder,
    outlineVariant = DarkBorder,
)

val FahrShapes = Shapes(
    small = RoundedCornerShape(FahrRadius.control),
    medium = RoundedCornerShape(FahrRadius.control),
    large = RoundedCornerShape(FahrRadius.card),
    extraLarge = RoundedCornerShape(FahrRadius.hero),
)

@Composable
fun FahrDriverTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extras = if (darkTheme) {
        FahrExtras(
            isDark = true,
            approachRoute = ApproachRouteDark,
            cardContainer = DarkCard,
            secondaryContainer = DarkSecondary,
            mutedForeground = DarkMutedForeground,
            depthBorder = BorderStroke(1.dp, DarkDepthBorder),
            cardElevation = 0.dp,
        )
    } else {
        FahrExtras(
            isDark = false,
            approachRoute = ApproachRouteLight,
            cardContainer = LightCard,
            secondaryContainer = LightSecondary,
            mutedForeground = LightMutedForeground,
            depthBorder = BorderStroke(1.dp, LightDepthBorder),
            cardElevation = 4.dp,
        )
    }

    CompositionLocalProvider(LocalFahrExtras provides extras) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FahrTypography,
            shapes = FahrShapes,
            content = content,
        )
    }
}

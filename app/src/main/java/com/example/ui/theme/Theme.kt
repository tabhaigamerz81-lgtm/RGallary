package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = AmberGold,
    onPrimary = AmberGoldDark,
    primaryContainer = AmberGoldContainer,
    onPrimaryContainer = AmberGoldOnContainer,
    secondary = IceCyan,
    onSecondary = IceCyanDark,
    secondaryContainer = IceCyanContainer,
    onSecondaryContainer = IceCyanOnContainer,
    tertiary = EmeraldMint,
    onTertiary = EmeraldMintDark,
    tertiaryContainer = EmeraldMintContainer,
    onTertiaryContainer = EmeraldMintOnContainer,
    background = ObsidianBackground,
    onBackground = TextPrimaryDark,
    surface = ObsidianSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceVariant,
    surfaceContainerHigh = ObsidianSurfaceElevated,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineVariant,
    error = SoftCoral,
    onError = Color(0xFF2D0406),
    errorContainer = SoftCoralContainer,
    onErrorContainer = SoftCoralOnContainer
)

private val LightColorScheme = lightColorScheme(
    primary = AmberGoldLight,
    onPrimary = Color.White,
    primaryContainer = AmberGoldLightContainer,
    onPrimaryContainer = AmberGoldLightOnContainer,
    secondary = IceCyanLight,
    onSecondary = Color.White,
    secondaryContainer = IceCyanLightContainer,
    onSecondaryContainer = IceCyanLightOnContainer,
    tertiary = EmeraldMintLight,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldMintLightContainer,
    onTertiaryContainer = EmeraldMintLightOnContainer,
    background = DaylightBackground,
    onBackground = TextPrimaryLight,
    surface = DaylightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = DaylightSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    outline = DaylightOutline
)

val LuminaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
private fun animateColor(target: Color): Color {
    val color by animateColorAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 280),
        label = "theme_color"
    )
    return color
}

@Composable
private fun animatedColorScheme(target: ColorScheme): ColorScheme {
    return target.copy(
        primary = animateColor(target.primary),
        onPrimary = animateColor(target.onPrimary),
        primaryContainer = animateColor(target.primaryContainer),
        onPrimaryContainer = animateColor(target.onPrimaryContainer),
        secondary = animateColor(target.secondary),
        onSecondary = animateColor(target.onSecondary),
        secondaryContainer = animateColor(target.secondaryContainer),
        onSecondaryContainer = animateColor(target.onSecondaryContainer),
        tertiary = animateColor(target.tertiary),
        onTertiary = animateColor(target.onTertiary),
        tertiaryContainer = animateColor(target.tertiaryContainer),
        onTertiaryContainer = animateColor(target.onTertiaryContainer),
        background = animateColor(target.background),
        onBackground = animateColor(target.onBackground),
        surface = animateColor(target.surface),
        onSurface = animateColor(target.onSurface),
        surfaceVariant = animateColor(target.surfaceVariant),
        onSurfaceVariant = animateColor(target.onSurfaceVariant),
        outline = animateColor(target.outline)
    )
}

@Composable
fun LuminaVaultTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val targetScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = animatedColorScheme(targetScheme),
        typography = LuminaTypography,
        shapes = LuminaShapes,
        content = content
    )
}

package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class BoxCricketColors(
    val emerald: Color,
    val emeraldContainer: Color,
    val amber: Color,
    val amberContainer: Color,
    val red: Color,
    val redContainer: Color,
    val blue: Color,
    val blueContainer: Color,
    val runNeutralBg: Color,
    val runNeutralFg: Color,
    val runFourBg: Color,
    val runFourFg: Color,
    val runSixBg: Color,
    val runSixFg: Color,
    val extrasBg: Color,
    val extrasFg: Color,
    val wicketBg: Color,
    val wicketFg: Color,
    val surfaceElevated: Color,
    val muted: Color,
    val isDark: Boolean
)

val LocalBoxCricketColors = staticCompositionLocalOf {
    BoxCricketColors(
        emerald = EmeraldPrimary,
        emeraldContainer = EmeraldDarkContainer,
        amber = AmberExtras,
        amberContainer = AmberDarkContainer,
        red = RedWicket,
        redContainer = RedDarkContainer,
        blue = BlueBoundary,
        blueContainer = BlueDarkContainer,
        runNeutralBg = DarkSurfaceVariant,
        runNeutralFg = DarkTextPrimary,
        runFourBg = BlueDarkContainer,
        runFourFg = BlueBoundary,
        runSixBg = EmeraldDarkContainer,
        runSixFg = EmeraldPrimary,
        extrasBg = AmberDarkContainer,
        extrasFg = AmberExtras,
        wicketBg = RedDarkContainer,
        wicketFg = RedWicket,
        surfaceElevated = DarkSurfaceVariant,
        muted = DarkTextMuted,
        isDark = true
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = OnEmerald,
    primaryContainer = EmeraldDarkContainer,
    onPrimaryContainer = DarkTextPrimary,
    secondary = BlueBoundary,
    onSecondary = Color.White,
    secondaryContainer = BlueDarkContainer,
    onSecondaryContainer = DarkTextPrimary,
    tertiary = AmberExtras,
    onTertiary = OnAmber,
    tertiaryContainer = AmberDarkContainer,
    onTertiaryContainer = DarkTextPrimary,
    error = RedWicket,
    onError = Color.White,
    errorContainer = RedDarkContainer,
    onErrorContainer = DarkTextPrimary,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextMuted,
    outline = DarkOutline
)

private val LightColorScheme = lightColorScheme(
    primary = EmeraldLightButton,
    onPrimary = Color.White,
    primaryContainer = EmeraldLightContainer,
    onPrimaryContainer = LightTextPrimary,
    secondary = BlueLightButton,
    onSecondary = Color.White,
    secondaryContainer = BlueLightContainer,
    onSecondaryContainer = LightTextPrimary,
    tertiary = AmberExtras,
    onTertiary = OnAmber,
    tertiaryContainer = AmberLightContainer,
    onTertiaryContainer = LightTextPrimary,
    error = RedLightButton,
    onError = Color.White,
    errorContainer = RedLightContainer,
    onErrorContainer = LightTextPrimary,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextMuted,
    outline = LightOutline
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun BoxCricketTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val customColors = if (darkTheme) {
        BoxCricketColors(
            emerald = EmeraldPrimary,
            emeraldContainer = EmeraldDarkContainer,
            amber = AmberExtras,
            amberContainer = AmberDarkContainer,
            red = RedWicket,
            redContainer = RedDarkContainer,
            blue = BlueBoundary,
            blueContainer = BlueDarkContainer,
            runNeutralBg = DarkSurfaceVariant,
            runNeutralFg = DarkTextPrimary,
            runFourBg = BlueDarkContainer,
            runFourFg = BlueBoundary,
            runSixBg = EmeraldDarkContainer,
            runSixFg = EmeraldPrimary,
            extrasBg = AmberDarkContainer,
            extrasFg = AmberExtras,
            wicketBg = RedDarkContainer,
            wicketFg = RedWicket,
            surfaceElevated = DarkSurfaceVariant,
            muted = DarkTextMuted,
            isDark = true
        )
    } else {
        BoxCricketColors(
            emerald = EmeraldLightButton,
            emeraldContainer = EmeraldLightContainer,
            amber = Color(0xFFB45309),
            amberContainer = AmberLightContainer,
            red = RedLightButton,
            redContainer = RedLightContainer,
            blue = BlueLightButton,
            blueContainer = BlueLightContainer,
            runNeutralBg = LightNeutralRunBg,
            runNeutralFg = LightTextPrimary,
            runFourBg = BlueLightButton,
            runFourFg = Color.White,
            runSixBg = EmeraldLightButton,
            runSixFg = Color.White,
            extrasBg = AmberExtras,
            extrasFg = OnAmber,
            wicketBg = RedLightButton,
            wicketFg = Color.White,
            surfaceElevated = LightSurfaceVariant,
            muted = LightTextMuted,
            isDark = false
        )
    }

    CompositionLocalProvider(LocalBoxCricketColors provides customColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}

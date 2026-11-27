package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Immutable
data class ReunionExtendedColors(
    val gold: Color,
    val goldContainer: Color,
    val onGoldContainer: Color,
    val navyHero: Color,
    val onNavyHero: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val cardBorder: Color
)

val LocalReunionColors = staticCompositionLocalOf {
    ReunionExtendedColors(
        gold = GoldPrimary,
        goldContainer = GoldSoft,
        onGoldContainer = GoldDark,
        navyHero = NavyDeep,
        onNavyHero = WhitePure,
        success = EmeraldSuccess,
        successContainer = EmeraldSoft,
        warning = AmberWarning,
        warningContainer = AmberSoft,
        cardBorder = OutlineLight
    )
}

private val LightColorScheme = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = WhitePure,
    primaryContainer = NavySoft,
    onPrimaryContainer = NavyDeep,
    secondary = GoldPrimary,
    onSecondary = WhitePure,
    secondaryContainer = GoldSoft,
    onSecondaryContainer = GoldDark,
    tertiary = NavyElevated,
    onTertiary = WhitePure,
    tertiaryContainer = InfoSoft,
    onTertiaryContainer = NavyDeep,
    background = OffWhiteBg,
    onBackground = TextPrimaryLight,
    surface = SurfaceCardLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = TextSecondaryLight,
    outline = OutlineLight,
    outlineVariant = OutlineLight.copy(alpha = 0.6f),
    error = CrimsonError,
    onError = WhitePure,
    errorContainer = CrimsonSoft,
    onErrorContainer = CrimsonError
)

private val DarkColorScheme = darkColorScheme(
    primary = GoldBright,
    onPrimary = NavyDeep,
    primaryContainer = NavyElevated,
    onPrimaryContainer = GoldLight,
    secondary = GoldPrimary,
    onSecondary = NavyDeep,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = GoldLight,
    tertiary = NavySoft,
    onTertiary = NavyDeep,
    background = DarkBg,
    onBackground = TextPrimaryDark,
    surface = DarkSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    outline = DarkOutline,
    outlineVariant = DarkOutline.copy(alpha = 0.6f),
    error = Color(0xFFFF6B6B),
    onError = NavyDeep,
    errorContainer = CrimsonDarkSoft,
    onErrorContainer = Color(0xFFFFB3B3)
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ReunionAttendTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    val extendedColors = if (darkTheme) {
        ReunionExtendedColors(
            gold = GoldBright,
            goldContainer = DarkSurfaceVariant,
            onGoldContainer = GoldLight,
            navyHero = DarkSurfaceElevated,
            onNavyHero = WhitePure,
            success = Color(0xFF4ADE80),
            successContainer = EmeraldDarkSoft,
            warning = Color(0xFFFBBF24),
            warningContainer = AmberDarkSoft,
            cardBorder = DarkOutline
        )
    } else {
        ReunionExtendedColors(
            gold = GoldPrimary,
            goldContainer = GoldSoft,
            onGoldContainer = GoldDark,
            navyHero = NavyDeep,
            onNavyHero = WhitePure,
            success = EmeraldSuccess,
            successContainer = EmeraldSoft,
            warning = AmberWarning,
            warningContainer = AmberSoft,
            cardBorder = OutlineLight
        )
    }

    CompositionLocalProvider(LocalReunionColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}

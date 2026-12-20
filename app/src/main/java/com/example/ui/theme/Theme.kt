package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.domain.model.ThemeMode

private val SifoDarkColorScheme = darkColorScheme(
    primary = AmethystPrimary,
    onPrimary = Color(0xFF1E0538),
    primaryContainer = ImperialViolet,
    onPrimaryContainer = SoftLavender,
    secondary = VioletGlow,
    onSecondary = Color(0xFF280B47),
    secondaryContainer = MidnightPlum,
    onSecondaryContainer = SoftLavender,
    tertiary = CodeCyan,
    onTertiary = Color(0xFF002438),
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkBackground,
    onSurface = DarkOnBackground,
    surfaceVariant = DarkSurfaceHigh,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkSurfaceLowest,
    surfaceContainerLow = DarkSurfaceLow,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = DarkSurfaceHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = ErrorRedDark,
    onError = Color(0xFF450A0A),
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark,
)

private val SifoLightColorScheme = lightColorScheme(
    primary = RoyalViolet,
    onPrimary = Color.White,
    primaryContainer = IrisTint,
    onPrimaryContainer = ImperialViolet,
    secondary = DeepPurple,
    onSecondary = Color.White,
    secondaryContainer = LightSurfaceHigh,
    onSecondaryContainer = LightOnBackground,
    tertiary = Color(0xFF0284C7),
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightBackground,
    onSurface = LightOnBackground,
    surfaceVariant = LightSurfaceHigh,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurfaceLowest,
    surfaceContainerLow = LightSurfaceLow,
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurfaceHigh,
    surfaceContainerHighest = LightSurfaceHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = ErrorRedLight,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight,
)

val SifoShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Immutable
data class SifoExtendedColors(
    val userBubbleStart: Color,
    val userBubbleEnd: Color,
    val onUserBubble: Color,
    val assistantSurface: Color,
    val composerBackground: Color,
    val ambientGlow: Color,
    val successAccent: Color,
)

val LocalSifoColors = staticCompositionLocalOf {
    SifoExtendedColors(
        userBubbleStart = DeepPurple,
        userBubbleEnd = Color(0xFF7E22CE),
        onUserBubble = Color.White,
        assistantSurface = DarkSurfaceLow,
        composerBackground = DarkSurface,
        ambientGlow = Color(0x339333EA),
        successAccent = SuccessMint,
    )
}

@Composable
fun SifoAITheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    isArabic: Boolean = false,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (isDark) SifoDarkColorScheme else SifoLightColorScheme
    val typography = androidx.compose.runtime.remember(isArabic) {
        buildSifoTypography(isArabic = isArabic)
    }
    val extendedColors = androidx.compose.runtime.remember(isDark) {
        if (isDark) {
            SifoExtendedColors(
                userBubbleStart = Color(0xFF6D28D9),
                userBubbleEnd = Color(0xFF9333EA),
                onUserBubble = Color.White,
                assistantSurface = DarkSurfaceLow,
                composerBackground = DarkSurface,
                ambientGlow = Color(0x389333EA),
                successAccent = SuccessMint,
            )
        } else {
            SifoExtendedColors(
                userBubbleStart = Color(0xFF7C3AED),
                userBubbleEnd = Color(0xFF9333EA),
                onUserBubble = Color.White,
                assistantSurface = LightSurfaceLowest,
                composerBackground = LightSurfaceLowest,
                ambientGlow = Color(0x227C3AED),
                successAccent = Color(0xFF059669),
            )
        }
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !isDark
                    isAppearanceLightNavigationBars = !isDark
                }
            }
        }
    }

    CompositionLocalProvider(LocalSifoColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = SifoShapes,
            content = content,
        )
    }
}

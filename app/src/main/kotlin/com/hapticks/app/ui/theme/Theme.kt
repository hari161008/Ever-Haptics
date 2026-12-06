package com.hapticks.app.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import com.hapticks.app.data.ThemeMode
import kotlin.math.roundToInt

private val HapticksDarkColorScheme = darkColorScheme(
    primary = HapticksSage,
    onPrimary = HapticksOnPrimary,
    primaryContainer = HapticksOlive,
    onPrimaryContainer = HapticksOliveOnContainer,
    secondary = HapticksSageDim,
    onSecondary = HapticksOnPrimary,
    secondaryContainer = HapticksOliveDim,
    onSecondaryContainer = HapticksOliveOnContainer,
    tertiary = HapticksCopper,
    onTertiary = HapticksOnPrimary,
    tertiaryContainer = HapticksCopperContainer,
    onTertiaryContainer = HapticksOnCopperContainer,
    background = HapticksBlack,
    onBackground = HapticksOnSurface,
    surface = HapticksBlack,
    onSurface = HapticksOnSurface,
    surfaceVariant = HapticksSurface,
    onSurfaceVariant = HapticksOnSurfaceMuted,
    surfaceContainerLowest = HapticksSurfaceLow,
    surfaceContainerLow = HapticksSurface,
    surfaceContainer = HapticksSurfaceContainer,
    surfaceContainerHigh = HapticksSurfaceHigh,
    surfaceContainerHighest = HapticksSurfaceHighest,
    outline = HapticksOutline,
    outlineVariant = HapticksOutlineVariant,
)

private val HapticksLightColorScheme = lightColorScheme(
    primary = HapticksOlive,
    onPrimary = Color.White,
    primaryContainer = HapticksSage,
    onPrimaryContainer = HapticksOliveDim,
    secondary = HapticksOliveDim,
    onSecondary = Color.White,
    secondaryContainer = HapticksSageDim,
    onSecondaryContainer = HapticksOlive,
    tertiary = HapticksCopper,
    onTertiary = Color.White,
    tertiaryContainer = HapticksOnCopperContainer,
    onTertiaryContainer = HapticksCopperContainer,
    background = Color(0xFFFDFCFF),
    onBackground = HapticksBlack,
    surface = Color(0xFFFDFCFF),
    onSurface = HapticksBlack,
    surfaceVariant = Color(0xFFE1E2EC),
    onSurfaceVariant = Color(0xFF44474F),
    outline = Color(0xFF74777F),
)

private fun ColorScheme.withAmoledSurfaces(): ColorScheme {
    val black = Color.Black
    return copy(
        background = black,
    )
}

@Composable
fun HapticksTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    useDynamicColors: Boolean = true,
    amoledBlack: Boolean = false,
    seedColor: Int? = null,
    customFontPath: String? = null,
    displayScale: Float = 1.0f,
    fontSizeScale: Float = 1.0f,
    fontHeightScale: Float = 1.0f,
    fontWidthScale: Float = 1.0f,
    fontWeightOverride: Float = 400f,
    fontOrientation: Float = 0f,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val context = LocalContext.current
    val baseColorScheme = remember(darkTheme, useDynamicColors, seedColor, context) {
        when {
            useDynamicColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
            darkTheme -> {
                if (seedColor != null) {
                    val seed = Color(seedColor)
                    HapticksDarkColorScheme.copy(
                        primary = seed,
                        primaryContainer = seed.copy(alpha = 0.35f),
                        secondary = seed.copy(alpha = 0.8f),
                        secondaryContainer = seed.copy(alpha = 0.25f),
                        tertiary = seed.copy(red = seed.blue, blue = seed.red, alpha = 0.85f),
                        tertiaryContainer = seed.copy(red = seed.blue, blue = seed.red, alpha = 0.25f),
                    )
                } else {
                    HapticksDarkColorScheme
                }
            }
            else -> {
                if (seedColor != null) {
                    val seed = Color(seedColor)
                    HapticksLightColorScheme.copy(
                        primary = seed,
                        primaryContainer = seed.copy(alpha = 0.2f),
                        secondary = seed.copy(alpha = 0.75f),
                        secondaryContainer = seed.copy(alpha = 0.15f),
                        tertiary = seed.copy(red = seed.blue, blue = seed.red, alpha = 0.75f),
                        tertiaryContainer = seed.copy(red = seed.blue, blue = seed.red, alpha = 0.15f),
                    )
                } else {
                    HapticksLightColorScheme
                }
            }
        }
    }
    val colorScheme = remember(baseColorScheme, amoledBlack, darkTheme) {
        if (amoledBlack && darkTheme) baseColorScheme.withAmoledSurfaces() else baseColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = Color.Transparent.toArgb()
            window.navigationBarColor = Color.Transparent.toArgb()
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    val customFontFamily = remember(customFontPath) {
        AppFontHelper.resolveFontFamily(customFontPath)
    }
    val weightOffset = remember(fontWeightOverride) { (fontWeightOverride - 400f).roundToInt() }
    val skewX = remember(fontOrientation) { -fontOrientation / 60f }
    val typography = remember(customFontFamily, fontSizeScale, fontHeightScale, fontWidthScale, weightOffset, skewX) {
        buildHapticksTypography(
            fontFamily = customFontFamily,
            scale = fontSizeScale,
            heightScale = fontHeightScale,
            widthScale = fontWidthScale,
            weightOffset = weightOffset,
            skewX = skewX,
        )
    }

    val baseDensity = LocalDensity.current
    val scaledDensity = remember(baseDensity.density, baseDensity.fontScale, displayScale, fontSizeScale) {
        Density(
            density = baseDensity.density * displayScale.coerceIn(0.70f, 1.40f),
            fontScale = baseDensity.fontScale * fontSizeScale.coerceIn(0.70f, 1.40f),
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        shapes = HapticksShapes,
    ) {
        CompositionLocalProvider(LocalDensity provides scaledDensity, content = content)
    }
}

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
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowCompat
import com.hapticks.app.data.ThemeMode
import kotlin.math.roundToInt

private fun hslColor(hue: Float, saturation: Float, lightness: Float): Color {
    val h = ((hue % 360f) + 360f) % 360f
    val s = saturation.coerceIn(0f, 1f)
    val l = lightness.coerceIn(0f, 1f)
    return Color(ColorUtils.HSLToColor(floatArrayOf(h, s, l)))
}

private fun buildCustomColorScheme(primary: Color, dark: Boolean): ColorScheme {
    val argb = primary.toArgb()
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(argb, hsl)
    val hue = hsl[0]
    val sat = hsl[1].coerceIn(0.25f, 0.95f)

    val neutralHue = hue
    val secHue = hue
    val tertHue = (hue + 50f) % 360f

    val secSat = (sat * 0.45f).coerceIn(0.18f, 0.50f)
    val tertSat = (sat * 0.55f).coerceIn(0.20f, 0.60f)

    val isBright = ColorUtils.calculateLuminance(argb) > 0.45
    val onPrimaryColor = if (isBright) Color(0xFF1C1B1F) else Color.White

    return if (dark) {
        val neutralSat = (sat * 0.28f).coerceIn(0.12f, 0.28f)
        val variantSat = (sat * 0.35f).coerceIn(0.16f, 0.35f)
        val containerSat = (sat * 0.35f).coerceIn(0.18f, 0.42f)

        darkColorScheme(
            primary = primary,
            onPrimary = onPrimaryColor,
            primaryContainer = hslColor(hue, (sat * 0.80f).coerceIn(0.35f, 0.85f), 0.30f),
            onPrimaryContainer = hslColor(hue, (sat * 0.80f).coerceIn(0.35f, 0.85f), 0.90f),
            inversePrimary = hslColor(hue, sat, 0.80f),

            secondary = hslColor(secHue, secSat, 0.80f),
            onSecondary = hslColor(secHue, secSat, 0.20f),
            secondaryContainer = hslColor(secHue, secSat, 0.28f),
            onSecondaryContainer = hslColor(secHue, secSat, 0.90f),

            tertiary = hslColor(tertHue, tertSat, 0.80f),
            onTertiary = hslColor(tertHue, tertSat, 0.20f),
            tertiaryContainer = hslColor(tertHue, tertSat, 0.28f),
            onTertiaryContainer = hslColor(tertHue, tertSat, 0.90f),

            background = hslColor(neutralHue, neutralSat, 0.06f),
            onBackground = hslColor(neutralHue, (neutralSat * 0.4f).coerceIn(0.04f, 0.12f), 0.90f),
            surface = hslColor(neutralHue, neutralSat, 0.06f),
            onSurface = hslColor(neutralHue, (neutralSat * 0.4f).coerceIn(0.04f, 0.12f), 0.90f),
            surfaceVariant = hslColor(neutralHue, variantSat, 0.22f),
            onSurfaceVariant = hslColor(neutralHue, variantSat, 0.80f),

            surfaceContainerLowest = hslColor(neutralHue, neutralSat, 0.04f),
            surfaceContainerLow = hslColor(neutralHue, containerSat, 0.10f),
            surfaceContainer = hslColor(neutralHue, containerSat, 0.14f),
            surfaceContainerHigh = hslColor(neutralHue, containerSat, 0.18f),
            surfaceContainerHighest = hslColor(neutralHue, containerSat, 0.22f),

            outline = hslColor(neutralHue, variantSat, 0.58f),
            outlineVariant = hslColor(neutralHue, variantSat, 0.28f),
            inverseSurface = hslColor(neutralHue, (neutralSat * 0.4f).coerceIn(0.04f, 0.12f), 0.90f),
            inverseOnSurface = hslColor(neutralHue, neutralSat, 0.15f),
        )
    } else {
        val neutralSat = (sat * 0.30f).coerceIn(0.12f, 0.30f)
        val variantSat = (sat * 0.38f).coerceIn(0.18f, 0.40f)
        val containerSat = (sat * 0.38f).coerceIn(0.18f, 0.45f)

        lightColorScheme(
            primary = primary,
            onPrimary = onPrimaryColor,
            primaryContainer = hslColor(hue, (sat * 0.75f).coerceIn(0.30f, 0.85f), 0.90f),
            onPrimaryContainer = hslColor(hue, sat, 0.10f),
            inversePrimary = hslColor(hue, sat, 0.40f),

            secondary = hslColor(secHue, secSat, 0.40f),
            onSecondary = Color.White,
            secondaryContainer = hslColor(secHue, secSat, 0.90f),
            onSecondaryContainer = hslColor(secHue, secSat, 0.10f),

            tertiary = hslColor(tertHue, tertSat, 0.40f),
            onTertiary = Color.White,
            tertiaryContainer = hslColor(tertHue, tertSat, 0.90f),
            onTertiaryContainer = hslColor(tertHue, tertSat, 0.10f),

            background = hslColor(neutralHue, neutralSat, 0.98f),
            onBackground = hslColor(neutralHue, (neutralSat * 0.4f).coerceIn(0.04f, 0.12f), 0.10f),
            surface = hslColor(neutralHue, neutralSat, 0.98f),
            onSurface = hslColor(neutralHue, (neutralSat * 0.4f).coerceIn(0.04f, 0.12f), 0.10f),
            surfaceVariant = hslColor(neutralHue, variantSat, 0.88f),
            onSurfaceVariant = hslColor(neutralHue, variantSat, 0.30f),

            surfaceContainerLowest = Color.White,
            surfaceContainerLow = hslColor(neutralHue, containerSat, 0.95f),
            surfaceContainer = hslColor(neutralHue, containerSat, 0.92f),
            surfaceContainerHigh = hslColor(neutralHue, containerSat, 0.88f),
            surfaceContainerHighest = hslColor(neutralHue, containerSat, 0.84f),

            outline = hslColor(neutralHue, variantSat, 0.50f),
            outlineVariant = hslColor(neutralHue, variantSat, 0.80f),
            inverseSurface = hslColor(neutralHue, (neutralSat * 0.4f).coerceIn(0.04f, 0.12f), 0.20f),
            inverseOnSurface = hslColor(neutralHue, (neutralSat * 0.4f).coerceIn(0.04f, 0.12f), 0.95f),
        )
    }
}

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
                if (seedColor != null) buildCustomColorScheme(Color(seedColor), dark = true) else HapticksDarkColorScheme
            }
            else -> {
                if (seedColor != null) buildCustomColorScheme(Color(seedColor), dark = false) else HapticksLightColorScheme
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

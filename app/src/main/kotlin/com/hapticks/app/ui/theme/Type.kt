package com.hapticks.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.unit.sp

private val Display = FontFamily.Default

fun buildHapticksTypography(
    fontFamily: FontFamily = Display,
    scale: Float = 1.0f,
    heightScale: Float = 1.0f,
    widthScale: Float = 1.0f,
    weightOffset: Int = 0,
    skewX: Float = 0.0f,
): Typography {
    val effectiveScaleX = if (heightScale > 0.01f) widthScale / heightScale else widthScale
    val transform = if (effectiveScaleX != 1.0f || skewX != 0.0f) {
        TextGeometricTransform(scaleX = effectiveScaleX, skewX = skewX)
    } else {
        null
    }

    fun style(
        baseWeight: FontWeight,
        baseSize: Int,
        baseLine: Int,
        baseSpacing: Double,
    ): TextStyle {
        val effectiveWeight = FontWeight((baseWeight.weight + weightOffset).coerceIn(100, 900))
        val effectiveFontSize = (baseSize * scale * heightScale).sp
        val effectiveLineHeight = (baseLine * scale * heightScale).sp
        return TextStyle(
            fontFamily = fontFamily,
            fontWeight = effectiveWeight,
            fontSize = effectiveFontSize,
            lineHeight = effectiveLineHeight,
            letterSpacing = baseSpacing.sp,
            textGeometricTransform = transform,
        )
    }

    return Typography(
        displayLarge   = style(FontWeight.Black, 44, 48, -0.5),
        displayMedium  = style(FontWeight.ExtraBold, 34, 40, -0.4),
        displaySmall   = style(FontWeight.Bold, 28, 34, -0.2),
        headlineLarge  = style(FontWeight.Bold, 26, 32, 0.0),
        headlineMedium = style(FontWeight.Bold, 22, 28, 0.0),
        headlineSmall  = style(FontWeight.SemiBold, 20, 26, 0.0),
        titleLarge     = style(FontWeight.SemiBold, 20, 26, 0.0),
        titleMedium    = style(FontWeight.SemiBold, 16, 22, 0.1),
        titleSmall     = style(FontWeight.Medium, 14, 20, 0.1),
        bodyLarge      = style(FontWeight.Normal, 16, 22, 0.2),
        bodyMedium     = style(FontWeight.Normal, 14, 20, 0.2),
        bodySmall      = style(FontWeight.Normal, 12, 16, 0.3),
        labelLarge     = style(FontWeight.SemiBold, 14, 20, 0.1),
        labelMedium    = style(FontWeight.SemiBold, 12, 16, 0.4),
        labelSmall     = style(FontWeight.SemiBold, 11, 16, 0.4),
    )
}

internal val HapticksTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = Display,
        fontWeight = FontWeight.Black,
        fontSize = 44.sp,
        lineHeight = 48.sp,
        letterSpacing = (-0.5).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = Display,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.4).sp,
    ),
    displaySmall = TextStyle(
        fontFamily = Display,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.2).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = Display,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = Display,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = Display,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.1.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = Display,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = Display,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 23.sp,
        letterSpacing = 0.2.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = Display,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.2.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = Display,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = Display,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.2.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = Display,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = Display,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.5.sp,
    ),
)

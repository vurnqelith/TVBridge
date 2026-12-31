package com.tvbridge.launcher.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Typography
import androidx.tv.material3.darkColorScheme
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object TVColors {
    val Background = Color(0xFF070B14)
    val BackgroundElevated = Color(0xFF0D1424)
    val Surface = Color(0xFF131B2E)
    val SurfaceHigh = Color(0xFF1B2742)
    val SurfaceBorder = Color(0xFF28375A)
    val Primary = Color(0xFF00E5FF)
    val PrimaryDim = Color(0xFF0097A7)
    val Secondary = Color(0xFF7C4DFF)
    val AccentGreen = Color(0xFF00E676)
    val AccentAmber = Color(0xFFFFB300)
    val AccentRed = Color(0xFFFF5252)
    val TextPrimary = Color(0xFFF3F7FF)
    val TextSecondary = Color(0xFF9AA8C7)
    val TextMuted = Color(0xFF6B7999)
    val OledBlack = Color(0xFF000000)
}

private val TVBridgeDarkColors = darkColorScheme(
    primary = TVColors.Primary,
    onPrimary = Color(0xFF06101B),
    primaryContainer = Color(0xFF093446),
    onPrimaryContainer = TVColors.Primary,
    secondary = TVColors.Secondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF271B4B),
    onSecondaryContainer = Color(0xFFD1C4FF),
    background = TVColors.Background,
    onBackground = TVColors.TextPrimary,
    surface = TVColors.Surface,
    onSurface = TVColors.TextPrimary,
    surfaceVariant = TVColors.SurfaceHigh,
    onSurfaceVariant = TVColors.TextSecondary,
    error = TVColors.AccentRed,
    onError = Color.White,
    border = TVColors.SurfaceBorder
)

private val TVBridgeTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        color = TVColors.TextPrimary
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        color = TVColors.TextPrimary
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        color = TVColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        color = TVColors.TextPrimary
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        color = TVColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        color = TVColors.TextSecondary
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        color = TVColors.TextPrimary
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = TVColors.TextSecondary
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        color = TVColors.TextPrimary
    )
)

@Composable
fun TVBridgeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TVBridgeDarkColors,
        typography = TVBridgeTypography,
        content = content
    )
}

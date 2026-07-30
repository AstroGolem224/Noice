package de.noice.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

private val NoiceHotGlassColors = darkColorScheme(
    primary = Color(0xFFFFD447),
    onPrimary = Color(0xFF291D08),
    primaryContainer = Color(0xFF4B3A16),
    onPrimaryContainer = Color(0xFFFFE9A0),
    secondary = Color(0xFFF4B83F),
    onSecondary = Color(0xFF271B08),
    secondaryContainer = Color(0xFFFFD447),
    onSecondaryContainer = Color(0xFF291D08),
    tertiary = Color(0xFFF27A52),
    onTertiary = Color(0xFF2B120A),
    tertiaryContainer = Color(0xFF542819),
    onTertiaryContainer = Color(0xFFFFDCCF),
    background = Color(0xFF171411),
    onBackground = Color(0xFFFFF8EC),
    surface = Color(0xFF211D18),
    onSurface = Color(0xFFFFF8EC),
    surfaceVariant = Color(0xFF342D24),
    onSurfaceVariant = Color(0xFFD8CCBA),
    outline = Color(0xFF9F8F78),
    outlineVariant = Color(0xFF5A4B38),
    error = Color(0xFFFF6B5F),
    onError = Color(0xFF2D0A07),
    errorContainer = Color(0xFF5A1712),
    onErrorContainer = Color(0xFFFFDAD5),
)

private val NoiceTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.015).em,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.01).em,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        lineHeight = 21.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.02.em,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.04.em,
    ),
)

@Composable
fun NoiceTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NoiceHotGlassColors,
        typography = NoiceTypography,
        content = content,
    )
}

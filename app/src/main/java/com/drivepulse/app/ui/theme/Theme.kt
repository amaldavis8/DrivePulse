package com.drivepulse.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val DrivePulseDarkColors = darkColorScheme(
    primary = OrchidSoft,
    onPrimary = TextPrimary,
    secondary = LavenderAccent,
    onSecondary = ObsidianBg,
    tertiary = DustyRosePlum,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = IndigoSurface,
    onSurface = TextPrimary,
    surfaceVariant = IndigoSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = HairlineBorder,
    error = CoralSoft
)

private val DrivePulseTypography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 27.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.3).sp,
        color = TextPrimary
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        color = TextPrimary
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        color = TextPrimary
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        color = TextSecondary
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = TextMuted
    )
)

@Composable
fun DrivePulseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DrivePulseDarkColors,
        typography = DrivePulseTypography,
        content = content
    )
}

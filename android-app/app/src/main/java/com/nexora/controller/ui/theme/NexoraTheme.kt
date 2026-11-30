package com.nexora.controller.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object NexoraPalette {
    val ObsidianBg = Color(0xFF070811)
    val ChassisSurface = Color(0xFF0E1020)
    val CardSurface = Color(0xFF15182E)
    val CardElevated = Color(0xFF1D2240)
    val BorderSubtle = Color(0xFF2A3158)
    val ElectricViolet = Color(0xFF7C3AED)
    val VioletGlow = Color(0xFFA78BFA)
    val CyberCyan = Color(0xFF22D3EE)
    val EmeraldReady = Color(0xFF10B981)
    val CrimsonAlert = Color(0xFFF43F5E)
    val SolarAmber = Color(0xFFF59E0B)
    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
}

private val NexoraDarkColors = darkColorScheme(
    primary = NexoraPalette.ElectricViolet,
    onPrimary = Color.White,
    secondary = NexoraPalette.CyberCyan,
    onSecondary = NexoraPalette.ObsidianBg,
    tertiary = NexoraPalette.CrimsonAlert,
    background = NexoraPalette.ObsidianBg,
    onBackground = NexoraPalette.TextPrimary,
    surface = NexoraPalette.ChassisSurface,
    onSurface = NexoraPalette.TextPrimary,
    surfaceVariant = NexoraPalette.CardSurface,
    onSurfaceVariant = NexoraPalette.TextSecondary,
    outline = NexoraPalette.BorderSubtle,
)

private val NexoraTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 24.sp,
        letterSpacing = 2.5.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        letterSpacing = 1.1.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        letterSpacing = 0.8.sp,
    ),
)

@Composable
fun NexoraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NexoraDarkColors,
        typography = NexoraTypography,
        content = content,
    )
}

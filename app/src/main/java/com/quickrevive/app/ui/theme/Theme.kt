package com.quickrevive.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val QrColorScheme = darkColorScheme(
    primary = QrColors.Accent,
    onPrimary = QrColors.OnAccent,
    primaryContainer = QrColors.AccentDeep,
    onPrimaryContainer = QrColors.Text,
    secondary = QrColors.AccentDeep,
    onSecondary = QrColors.Text,
    secondaryContainer = QrColors.AccentDeeper,
    onSecondaryContainer = QrColors.Text,
    tertiary = QrColors.Positive,
    background = QrColors.Background,
    onBackground = QrColors.Text,
    surface = QrColors.Surface,
    onSurface = QrColors.Text,
    surfaceVariant = QrColors.SurfaceHigh,
    onSurfaceVariant = QrColors.TextDim,
    surfaceContainer = QrColors.Surface,
    surfaceContainerHigh = QrColors.SurfaceHigh,
    surfaceContainerHighest = QrColors.SurfaceHigh,
    surfaceContainerLow = QrColors.Surface,
    outline = QrColors.Outline,
    outlineVariant = QrColors.Outline,
    error = QrColors.Danger,
    onError = QrColors.Text,
)

private val QrShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
)

private val QrTypography = Typography(
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 26.sp, letterSpacing = 0.5.sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = 0.4.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 20.sp, letterSpacing = 0.3.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, letterSpacing = 0.2.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = 1.2.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, letterSpacing = 0.4.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, letterSpacing = 0.6.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 0.8.sp),
)

/** Valor monoespaçado (versões, contagens). */
val MonoValue = TextStyle(
    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
    fontWeight = FontWeight.SemiBold,
    fontSize = 15.sp,
)

@Composable
fun QuickReviveTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = QrColorScheme,
        typography = QrTypography,
        shapes = QrShapes,
        content = content,
    )
}

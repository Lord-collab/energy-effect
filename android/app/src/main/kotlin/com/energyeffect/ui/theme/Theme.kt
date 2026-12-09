package com.energyeffect.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object EcoColors {
    val Canvas = Color(0xFF121212)
    val Surface = Color(0xFF1C1C1E)
    val SurfaceRaised = Color(0xFF242426)
    val Stroke = Color(0xFF3A3A3C)
    val TextPrimary = Color(0xFFF5F5F7)
    val TextSecondary = Color(0xFF9B9B9F)
    val TextMuted = Color(0xFF6F6F73)

    val Accent = Color(0xFF3FB950)
    val AccentMuted = Color(0xFF2F9C43)
    val AccentPressed = Color(0xFF248A36)

    val Amber = Color(0xFFF59E0B)
    val Azure = Color(0xFF3B82F6)
    val Danger = Color(0xFFEF4444)
    val Warning = Color(0xFFF59E0B)
    val Success = Color(0xFF3FB950)

    val Emerald = Accent
    val EmeraldDeep = AccentMuted
    val EmeraldBright = Color(0xFF4CC85A)
    val EmeraldDark = AccentPressed

    val AmberBright = Color(0xFFFBBF24)
    val AmberDark = Color(0xFFD97706)

    val AzureBright = Color(0xFF60A5FA)

    fun energyClass(letter: String): Color = when (letter.trim().uppercase()) {
        "A+++", "A++", "A+" -> Color(0xFF2F9C43)
        "A" -> Color(0xFF3FB950)
        "B" -> Color(0xFF84CC16)
        "C" -> Color(0xFFEAB308)
        "D" -> Color(0xFFF97316)
        "E", "F" -> Danger
        else -> Color(0xFF991B1B)
    }
}

private val EcoScheme = darkColorScheme(
    primary = EcoColors.Accent,
    onPrimary = Color(0xFF0F1F12),
    primaryContainer = Color(0xFF1F2F23),
    onPrimaryContainer = Color(0xFFB7F5C0),
    secondary = EcoColors.Amber,
    onSecondary = Color(0xFF1F1500),
    secondaryContainer = Color(0xFF2F2510),
    onSecondaryContainer = Color(0xFFFFDDB8),
    tertiary = EcoColors.Azure,
    onTertiary = Color(0xFF0F1525),
    tertiaryContainer = Color(0xFF1F2535),
    onTertiaryContainer = Color(0xFFD8E2FF),
    error = EcoColors.Danger,
    onError = Color(0xFF1F0F0F),
    background = EcoColors.Canvas,
    onBackground = EcoColors.TextPrimary,
    surface = EcoColors.Surface,
    onSurface = EcoColors.TextPrimary,
    surfaceVariant = EcoColors.SurfaceRaised,
    onSurfaceVariant = EcoColors.TextSecondary,
    outline = EcoColors.Stroke,
    outlineVariant = Color(0xFF2A2A2C),
    surfaceContainerLowest = Color(0xFF0F0F0F),
    surfaceContainerLow = Color(0xFF171717),
    surfaceContainer = EcoColors.Surface,
    surfaceContainerHigh = EcoColors.SurfaceRaised,
    surfaceContainerHighest = Color(0xFF2C2C2E),
    inverseSurface = EcoColors.TextPrimary,
    inverseOnSurface = Color(0xFF1C1C1E),
)

private val EcoTypography = Typography(
    displayLarge = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 40.sp,
        lineHeight = 46.sp,
        letterSpacing = (-0.5).sp,
    ),
    displayMedium = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.4).sp,
    ),
    headlineLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.3).sp,
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.5.sp,
    ),
)

private val EcoShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(16.dp),
)

@Composable
fun EnergyEffectTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = EcoScheme,
        typography = EcoTypography,
        shapes = EcoShapes,
        content = content,
    )
}

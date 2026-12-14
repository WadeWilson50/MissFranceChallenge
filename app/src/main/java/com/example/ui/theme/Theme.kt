package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

val PlayfairDisplayFontFamily = FontFamily(
    Font(R.font.playfair_display, FontWeight.SemiBold),
    Font(R.font.playfair_display, FontWeight.Bold),
    Font(R.font.playfair_display, FontWeight.ExtraBold)
)

val PlusJakartaSansFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
    Font(R.font.plus_jakarta_sans, FontWeight.ExtraBold)
)

val GoldGradientBrush = Brush.linearGradient(
    colors = listOf(GalaChampagne, GalaGold, Color(0xFFB89028))
)

@Immutable
data class GalaExtendedColors(
    val isDark: Boolean,
    val background: Color,
    val card: Color,
    val elevated: Color,
    val cardBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val gold: Color,
    val champagne: Color
)

val LocalGalaColors = staticCompositionLocalOf {
    GalaExtendedColors(
        isDark = true,
        background = GalaBgDark,
        card = GalaCardDark,
        elevated = GalaElevatedDark,
        cardBorder = Color.White.copy(alpha = 0.10f),
        textPrimary = Color(0xFFF1F5F9),
        textSecondary = GalaSlate400,
        gold = GalaGold,
        champagne = GalaChampagne
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = GalaGold,
    onPrimary = GalaBgDark,
    primaryContainer = GalaGold.copy(alpha = 0.16f),
    onPrimaryContainer = GalaChampagne,
    secondary = GalaChampagne,
    onSecondary = GalaBgDark,
    background = GalaBgDark,
    onBackground = Color(0xFFF1F5F9),
    surface = GalaCardDark,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = GalaElevatedDark,
    onSurfaceVariant = GalaSlate300,
    outline = Color.White.copy(alpha = 0.14f),
    error = GalaRose,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = GalaGoldDark,
    onPrimary = Color.White,
    primaryContainer = GalaChampagne.copy(alpha = 0.45f),
    onPrimaryContainer = Color(0xFF422006),
    secondary = GalaBronze,
    onSecondary = Color.White,
    background = GalaBgLight,
    onBackground = Color(0xFF0F172A),
    surface = GalaCardLight,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = GalaElevatedLight,
    onSurfaceVariant = Color(0xFF475569),
    outline = GalaBorderLight,
    error = Color(0xFFE11D48),
    onError = Color.White
)

val AppTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = PlayfairDisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = PlayfairDisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = PlayfairDisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleLarge = TextStyle(
        fontFamily = PlayfairDisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MissFranceTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val galaColors = if (darkTheme) {
        GalaExtendedColors(
            isDark = true,
            background = GalaBgDark,
            card = GalaCardDark,
            elevated = GalaElevatedDark,
            cardBorder = Color.White.copy(alpha = 0.10f),
            textPrimary = Color(0xFFF1F5F9),
            textSecondary = GalaSlate400,
            gold = GalaGold,
            champagne = GalaChampagne
        )
    } else {
        GalaExtendedColors(
            isDark = false,
            background = GalaBgLight,
            card = GalaCardLight,
            elevated = GalaElevatedLight,
            cardBorder = GalaBorderLight,
            textPrimary = Color(0xFF0F172A),
            textSecondary = Color(0xFF475569),
            gold = GalaGoldDark,
            champagne = GalaBronze
        )
    }

    CompositionLocalProvider(LocalGalaColors provides galaColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}

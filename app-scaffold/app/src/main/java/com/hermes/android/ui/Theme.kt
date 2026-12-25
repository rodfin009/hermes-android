package com.hermes.android.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** اختيار المظهر من الإعدادات. */
enum class ThemeMode(val label: String) {
    SYSTEM("النظام"), DARK("داكن"), LIGHT("فاتح")
}

private val Accent = Color(0xFF7C5CFF)
private val Accent2 = Color(0xFF00B8A9)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB7A6FF),
    onPrimary = Color(0xFF241547),
    primaryContainer = Color(0xFF3D2A7A),
    onPrimaryContainer = Color(0xFFE7DEFF),
    secondary = Color(0xFF5EEAD4),
    onSecondary = Color(0xFF00332E),
    secondaryContainer = Color(0xFF0B4F47),
    onSecondaryContainer = Color(0xFFC9FFF6),
    background = Color(0xFF0E0F16),
    onBackground = Color(0xFFE7E8F2),
    surface = Color(0xFF171926),
    onSurface = Color(0xFFE7E8F2),
    surfaceVariant = Color(0xFF23263A),
    onSurfaceVariant = Color(0xFFC3C6DA),
    outline = Color(0xFF4A4E6B),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF5C1A16),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val LightColors = lightColorScheme(
    primary = Accent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7DEFF),
    onPrimaryContainer = Color(0xFF2A1660),
    secondary = Accent2,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC9FFF6),
    onSecondaryContainer = Color(0xFF00332E),
    background = Color(0xFFF6F6FB),
    onBackground = Color(0xFF191B28),
    surface = Color.White,
    onSurface = Color(0xFF191B28),
    surfaceVariant = Color(0xFFE9EAF4),
    onSurfaceVariant = Color(0xFF454960),
    outline = Color(0xFF9A9DB5),
    error = Color(0xFFBA1A1A),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val HermesTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Default, fontWeight = FontWeight.Bold, fontSize = 24.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default, fontWeight = FontWeight.Bold, fontSize = 20.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = 16.sp
    ),
    bodyLarge = TextStyle(fontFamily = FontFamily.Default, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.Default, fontSize = 14.sp, lineHeight = 21.sp),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = 14.sp
    )
)

@Composable
fun HermesTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = HermesTypography,
        content = content
    )
}

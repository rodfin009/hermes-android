// ===== app/src/main/java/com/hermes/android/ui/Theme.kt =====
package com.hermes.android.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

enum class HermesThemeMode { SYSTEM, LIGHT, DARK }

enum class VisualDirection(val labelAr: String, val halo: Color) {
    NIGHT_INK("حبر الليل", Color(0xFF818CF8)),
    PAPER_DAY("ورق النهار", Color(0xFF6366F1)),
    PHOSPHOR("فوسفور", Color(0xFF22C55E))
}

@Immutable
data class HermesAccentOption(
    val id: String,
    val labelAr: String,
    val primary: Color,
    val primaryDark: Color,
    val onPrimaryDark: Color,
    val containerLight: Color,
    val containerDark: Color,
    val onContainerLight: Color,
    val onContainerDark: Color,
    val gradientPartner: Color
)

val hermesAccentOptions: List<HermesAccentOption> = listOf(
    HermesAccentOption(
        id = "indigo", labelAr = "نيلي",
        primary = Color(0xFF4F46E5), primaryDark = Color(0xFF818CF8), onPrimaryDark = Color(0xFF0B0D14),
        containerLight = Color(0xFFE0E7FF), containerDark = Color(0xFF262A3A),
        onContainerLight = Color(0xFF1E1B4B), onContainerDark = Color(0xFFE0E7FF),
        gradientPartner = Color(0xFF6D28D9)
    ),
    HermesAccentOption(
        id = "cyan", labelAr = "فيروزي",
        primary = Color(0xFF0E7490), primaryDark = Color(0xFF22D3EE), onPrimaryDark = Color(0xFF0B0D14),
        containerLight = Color(0xFFCFFAFE), containerDark = Color(0xFF083344),
        onContainerLight = Color(0xFF0E4C5E), onContainerDark = Color(0xFFCFFAFE),
        gradientPartner = Color(0xFF0369A1)
    ),
    HermesAccentOption(
        id = "violet", labelAr = "بنفسجي",
        primary = Color(0xFF6D28D9), primaryDark = Color(0xFFA78BFA), onPrimaryDark = Color(0xFF0B0D14),
        containerLight = Color(0xFFEDE9FE), containerDark = Color(0xFF2A2440),
        onContainerLight = Color(0xFF2E1065), onContainerDark = Color(0xFFEDE9FE),
        gradientPartner = Color(0xFF86198F)
    ),
    HermesAccentOption(
        id = "rose", labelAr = "وردي",
        primary = Color(0xFFBE123C), primaryDark = Color(0xFFFB7185), onPrimaryDark = Color(0xFF0B0D14),
        containerLight = Color(0xFFFFE4E6), containerDark = Color(0xFF4C0519),
        onContainerLight = Color(0xFF4C0519), onContainerDark = Color(0xFFFFE4E6),
        gradientPartner = Color(0xFF9F1239)
    ),
    HermesAccentOption(
        id = "emerald", labelAr = "زمردي",
        primary = Color(0xFF047857), primaryDark = Color(0xFF34D399), onPrimaryDark = Color(0xFF0B0D14),
        containerLight = Color(0xFFD1FAE5), containerDark = Color(0xFF022C22),
        onContainerLight = Color(0xFF022C22), onContainerDark = Color(0xFFD1FAE5),
        gradientPartner = Color(0xFF065F46)
    ),
    HermesAccentOption(
        id = "amber", labelAr = "عنبري",
        primary = Color(0xFFB45309), primaryDark = Color(0xFFFBBF24), onPrimaryDark = Color(0xFF0B0D14),
        containerLight = Color(0xFFFEF3C7), containerDark = Color(0xFF451A03),
        onContainerLight = Color(0xFF451A03), onContainerDark = Color(0xFFFEF3C7),
        gradientPartner = Color(0xFF92400E)
    )
)

val LocalHermesAccent = compositionLocalOf { hermesAccentOptions.first() }

@Immutable
data class HermesSemanticColors(val success: Color, val warning: Color, val info: Color)

private val LightSemanticColors = HermesSemanticColors(
    success = Color(0xFF15803D), warning = Color(0xFFB45309), info = Color(0xFF1D4ED8)
)
private val DarkSemanticColors = HermesSemanticColors(
    success = Color(0xFF4ADE80), warning = Color(0xFFFBBF24), info = Color(0xFF60A5FA)
)
val LocalHermesSemanticColors = compositionLocalOf { LightSemanticColors }

val MaterialTheme.semanticColors: HermesSemanticColors
    @Composable @ReadOnlyComposable get() = LocalHermesSemanticColors.current

/** سطح الكود/الطرفية: داكن عمدًا في الوضعين — محرر أكود لا يتبدّل مع الثيم. */
object HermesCodeSurface {
    val background = Color(0xFF0B0D14)
    val text = Color(0xFFD6E4FF)
    val muted = Color(0xFF9FB4D8)
    val keyword = Color(0xFFC4B5FD)
    val string = Color(0xFF86EFAC)
    val number = Color(0xFFFBBF24)
    val comment = Color(0xFF7C8DB0)
}

private val NightInkDark = darkColorScheme(
    primary = Color(0xFF818CF8), onPrimary = Color(0xFF0B0D14),
    primaryContainer = Color(0xFF262A3A), onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = Color(0xFFA78BFA), onSecondary = Color(0xFF0B0D14),
    secondaryContainer = Color(0xFF2D304D), onSecondaryContainer = Color(0xFFE6E8EE),
    tertiary = Color(0xFFA78BFA), onTertiary = Color(0xFF0B0D14),
    tertiaryContainer = Color(0xFF2A2440), onTertiaryContainer = Color(0xFFEDE9FE),
    background = Color(0xFF0A0B0F), onBackground = Color(0xFFE6E8EE),
    surface = Color(0xFF12141C), onSurface = Color(0xFFE6E8EE),
    surfaceVariant = Color(0xFF1E2130), onSurfaceVariant = Color(0xFF9BA2B8),
    surfaceContainerLowest = Color(0xFF0D0E14), surfaceContainerLow = Color(0xFF15171F),
    surfaceContainer = Color(0xFF181B24), surfaceContainerHigh = Color(0xFF1F2230),
    surfaceContainerHighest = Color(0xFF262A3A),
    outline = Color(0xFF3A4157), outlineVariant = Color(0xFF2A3045),
    error = Color(0xFFF87171), onError = Color(0xFF0B0D14),
    errorContainer = Color(0xFF4C0519), onErrorContainer = Color(0xFFFECACA),
    scrim = Color(0xCC000000),
    inverseSurface = Color(0xFFE6E8EE), inverseOnSurface = Color(0xFF0A0B0F),
    inversePrimary = Color(0xFF4F46E5)
)

private val PaperDayLight = lightColorScheme(
    primary = Color(0xFF4F46E5), onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E7FF), onPrimaryContainer = Color(0xFF1E1B4B),
    secondary = Color(0xFF6D28D9), onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE9FE), onSecondaryContainer = Color(0xFF2E1065),
    tertiary = Color(0xFF6D28D9), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEDE9FE), onTertiaryContainer = Color(0xFF2E1065),
    background = Color(0xFFFAFBFD), onBackground = Color(0xFF12141C),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF12141C),
    surfaceVariant = Color(0xFFEEF0F6), onSurfaceVariant = Color(0xFF475069),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF5F6FA),
    surfaceContainer = Color(0xFFF2F4F8), surfaceContainerHigh = Color(0xFFE9ECF2),
    surfaceContainerHighest = Color(0xFFE3E5EC),
    outline = Color(0xFF8A92A8), outlineVariant = Color(0xFFB9BFCF),
    error = Color(0xFFDC2626), onError = Color.White,
    errorContainer = Color(0xFFFFE4E6), onErrorContainer = Color(0xFF4C0519),
    scrim = Color(0x99000000),
    inverseSurface = Color(0xFF1E2130), inverseOnSurface = Color(0xFFF2F4F8),
    inversePrimary = Color(0xFF818CF8)
)

private val PhosphorDark = darkColorScheme(
    primary = Color(0xFF22C55E), onPrimary = Color(0xFF021A10),
    primaryContainer = Color(0xFF0A3D24), onPrimaryContainer = Color(0xFFD1FAE5),
    secondary = Color(0xFF34D399), onSecondary = Color(0xFF021A10),
    secondaryContainer = Color(0xFF064E3B), onSecondaryContainer = Color(0xFFD1FAE5),
    tertiary = Color(0xFFFBBF24), onTertiary = Color(0xFF021A10),
    tertiaryContainer = Color(0xFF451A03), onTertiaryContainer = Color(0xFFFEF3C7),
    background = Color(0xFF041A0F), onBackground = Color(0xFFD1FAE5),
    surface = Color(0xFF0A2418), onSurface = Color(0xFFD1FAE5),
    surfaceVariant = Color(0xFF143627), onSurfaceVariant = Color(0xFF86C8A5),
    surfaceContainerLowest = Color(0xFF03120A), surfaceContainerLow = Color(0xFF0D1F15),
    surfaceContainer = Color(0xFF0F2418), surfaceContainerHigh = Color(0xFF183A28),
    surfaceContainerHighest = Color(0xFF1F4A33),
    outline = Color(0xFF2D5740), outlineVariant = Color(0xFF1F3E2C),
    error = Color(0xFFF87171), onError = Color(0xFF021A10),
    errorContainer = Color(0xFF4C0519), onErrorContainer = Color(0xFFFECACA),
    scrim = Color(0xCC000000),
    inverseSurface = Color(0xFFD1FAE5), inverseOnSurface = Color(0xFF041A0F),
    inversePrimary = Color(0xFF059669)
)

private val HermesTypography = Typography(
    headlineSmall = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 30.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 24.sp),
    titleSmall = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp)
)

private val HermesShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

object HermesLayout { const val DRAWER_WIDTH_FRACTION = 0.85f }

object HermesRadius {
    val sm = 8.dp; val md = 12.dp; val lg = 16.dp; val xl = 20.dp
    val xxl = 24.dp; val xxxl = 32.dp; val drawer = 28.dp; val settingsCard = 24.dp
}

object HermesSpacing {
    val xxs = 2.dp; val xs = 4.dp; val sm = 8.dp; val md = 12.dp
    val lg = 16.dp; val xl = 20.dp; val xxl = 24.dp; val xxxl = 32.dp
    val card = 16.dp; val screen = 16.dp; val section = 12.dp
}

object HermesIconSize { val touchTarget = 48.dp; val standard = 24.dp; val compact = 18.dp }

object HermesMotion {
    const val PRESS_MS = 90
    const val ENTER_MS = 220
    const val EXIT_MS = 180
    const val STANDARD_MS = 250
    const val IDENTITY_PULSE_MS = 2400
    fun <T> standardSpring(): SpringSpec<T> = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 400f)
}

@Composable
fun hermesAccentBrush(): Brush {
    val a = LocalHermesAccent.current
    val c = MaterialTheme.colorScheme
    // الداكن: تدرج هادئ من primaryDark نحو سطح الحاوية — لا بنفسجي مشبع يكسر الأسطح.
    return if (c.background.luminance() < 0.5f) {
        Brush.linearGradient(listOf(a.primaryDark, lerp(a.primaryDark, c.surfaceContainerHigh, 0.15f)))
    } else {
        Brush.linearGradient(listOf(a.primary, a.gradientPartner))
    }
}

@Composable
fun hermesOnAccent(): Color =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) LocalHermesAccent.current.onPrimaryDark else Color.White

@Composable
fun hermesUserBubbleBrush(): Brush = hermesAccentBrush()

/**
 * مصدر الحقيقة الوحيد للوضع الداكن هو المعامل القادم من HermesUiState.
 * لا قراءة SharedPreferences داخل الـcomposition (كانت مصدراً ثانياً صامتاً).
 */
@Composable
fun hermesIsDark(mode: HermesThemeMode, direction: VisualDirection): Boolean = when (mode) {
    HermesThemeMode.LIGHT -> false
    HermesThemeMode.DARK -> true
    HermesThemeMode.SYSTEM -> when (direction) {
        VisualDirection.PAPER_DAY -> false
        VisualDirection.PHOSPHOR -> true
        VisualDirection.NIGHT_INK -> isSystemInDarkTheme()
    }
}

@Composable
fun HermesTheme(mode: HermesThemeMode, direction: VisualDirection, content: @Composable () -> Unit) {
    val dark = hermesIsDark(mode, direction)
    val colorScheme = when {
        dark && direction == VisualDirection.PHOSPHOR -> PhosphorDark
        dark -> NightInkDark
        else -> PaperDayLight
    }
    val semantic = if (dark) DarkSemanticColors else LightSemanticColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? android.app.Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !dark
                controller.isAppearanceLightNavigationBars = !dark
            }
        }
    }
    MaterialTheme(colorScheme = colorScheme, typography = HermesTypography, shapes = HermesShapes) {
        CompositionLocalProvider(LocalHermesSemanticColors provides semantic) { content() }
    }
}
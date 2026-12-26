package com.hermes.android.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * نظام تصميم Hermes.
 *
 * هوية خاصة بالتطبيق: حبر مزرقّ هادئ + نيلي عميق + فيروزي، على أسطح
 * ضبابية فاتحة نهاراً وحبرية شبه سوداء ليلاً. كل القيم هنا tokens:
 * ألوان، مسافات، زوايا، حركة وتدرّجات — والمكوّنات في Components.kt
 * تستهلكها بدل الأرقام المبعثرة، فيتغيّر المظهر كله من مكان واحد.
 */

/** اختيار المظهر من الإعدادات. */
enum class ThemeMode(val label: String) {
    SYSTEM("النظام"), DARK("داكن"), LIGHT("فاتح")
}

// ---------------------------------------------------------------------------
// ألوان العلامة الثابتة (للتدرّجات التي تحمل نصاً أبيض في الوضعين)
// ---------------------------------------------------------------------------

object HermesBrand {
    /** نيلي عميق — بداية التدرّج الرئيسي. */
    val Indigo = Color(0xFF3B5BDB)

    /** فيروزي عميق — نهاية التدرّج الرئيسي. */
    val Teal = Color(0xFF0B7A75)

    /** بنفسجي هادئ — لمسات ثالثة عند الحاجة. */
    val Plum = Color(0xFF8E4FA3)

    /** تدرّج الإجراءات الرئيسية والأيقونات المميزة. */
    val heroBrush: Brush
        get() = Brush.linearGradient(
            colors = listOf(Indigo, Teal),
            start = Offset.Zero,
            end = Offset.Infinite
        )
}

/** تدرّج ناعم من حاويات الألوان الحالية — للخلفيات الهادئة داخل البطاقات. */
/**
 * تدرّج الإجراءات الرئيسية من لونَي الثيم الحاليين (يحترم لون التمييز
 * المختار من الإعدادات والوضع الداكن) — بديل heroBrush الثابت في
 * المكوّنات، فلا يبقى زر بلون بينما التمييز المختار لون آخر.
 */
@Composable
fun hermesAccentBrush(): Brush {
    val colors = MaterialTheme.colorScheme
    return Brush.linearGradient(
        colors = listOf(colors.primary, colors.secondary),
        start = Offset.Zero,
        end = Offset.Infinite
    )
}

@Composable
fun hermesSoftBrush(): Brush {
    val colors = MaterialTheme.colorScheme
    return Brush.linearGradient(
        colors = listOf(colors.primaryContainer, colors.secondaryContainer),
        start = Offset.Zero,
        end = Offset.Infinite
    )
}

// ---------------------------------------------------------------------------
// لوحتا الألوان — فاتح ضبابي وداكن حبري حقيقي، بكل أدوار Material 3
// ---------------------------------------------------------------------------

private val LightColors = lightColorScheme(
    primary = Color(0xFF3B5BDB),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6FF),
    onPrimaryContainer = Color(0xFF12265E),
    inversePrimary = Color(0xFF9DB8FF),
    secondary = Color(0xFF0B7A75),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC7ECE8),
    onSecondaryContainer = Color(0xFF053B38),
    tertiary = Color(0xFF8E4FA3),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF2DFF5),
    onTertiaryContainer = Color(0xFF3A1445),
    background = Color(0xFFF4F6F8),
    onBackground = Color(0xFF17202A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF17202A),
    surfaceVariant = Color(0xFFE1E8EE),
    onSurfaceVariant = Color(0xFF55636F),
    surfaceTint = Color(0xFF3B5BDB),
    inverseSurface = Color(0xFF232E3A),
    inverseOnSurface = Color(0xFFEAF1F6),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    outline = Color(0xFF8A99A6),
    outlineVariant = Color(0xFFCBD6DE),
    scrim = Color(0xFF0B0F14),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFDCE5EC),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEEF2F5),
    surfaceContainer = Color(0xFFE6ECF1),
    surfaceContainerHigh = Color(0xFFDCE5EC),
    surfaceContainerHighest = Color(0xFFD2DDE6)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9DB8FF),
    onPrimary = Color(0xFF0B2350),
    primaryContainer = Color(0xFF25407E),
    onPrimaryContainer = Color(0xFFDCE6FF),
    inversePrimary = Color(0xFF3B5BDB),
    secondary = Color(0xFF6FD3CB),
    onSecondary = Color(0xFF00332F),
    secondaryContainer = Color(0xFF0B4A46),
    onSecondaryContainer = Color(0xFFC7ECE8),
    tertiary = Color(0xFFD9A8E6),
    onTertiary = Color(0xFF3A1445),
    tertiaryContainer = Color(0xFF5B2E6E),
    onTertiaryContainer = Color(0xFFF2DFF5),
    background = Color(0xFF0B0F14),
    onBackground = Color(0xFFE6EDF3),
    surface = Color(0xFF10161D),
    onSurface = Color(0xFFE6EDF3),
    surfaceVariant = Color(0xFF223140),
    onSurfaceVariant = Color(0xFFA7B4C0),
    surfaceTint = Color(0xFF9DB8FF),
    inverseSurface = Color(0xFFE6EDF3),
    inverseOnSurface = Color(0xFF17202A),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF5C6F7F),
    outlineVariant = Color(0xFF2C3D4D),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF2A3947),
    surfaceDim = Color(0xFF0B0F14),
    surfaceContainerLowest = Color(0xFF070A0E),
    surfaceContainerLow = Color(0xFF121A22),
    surfaceContainer = Color(0xFF16202A),
    surfaceContainerHigh = Color(0xFF1C2936),
    surfaceContainerHighest = Color(0xFF243343)
)

// ---------------------------------------------------------------------------
// مسافات وزوايا موحّدة
// ---------------------------------------------------------------------------

/** سلّم مسافات واحد لكل الواجهة (مضاعفات ٤). */
object HermesSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val xxxl = 32.dp

    /** حشوة الشاشة الجانبية الموصى بها. */
    val screen = 16.dp

    /** حشوة البطاقات الداخلية. */
    val card = 20.dp

    /** الفاصل الرأسي بين أقسام الشاشة. */
    val section = 16.dp
}

/** زوايا سخية ومتدرّجة — من الشارات الصغيرة إلى البطاقات الكبيرة. */
object HermesRadius {
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 24.dp
    val xxl = 28.dp
}

private val HermesShapes = Shapes(
    extraSmall = RoundedCornerShape(HermesRadius.xs),
    small = RoundedCornerShape(HermesRadius.sm),
    medium = RoundedCornerShape(HermesRadius.md),
    large = RoundedCornerShape(HermesRadius.xl),
    extraLarge = RoundedCornerShape(HermesRadius.xxl)
)

// ---------------------------------------------------------------------------
// حركة موحّدة — نابضية ناعمة بدل القصّات الحادة
// ---------------------------------------------------------------------------

object HermesMotion {
    /** مدد الظهور والاختفاء بالملي ثانية. */
    const val ENTER_MS = 260
    const val EXIT_MS = 180
    const val PRESS_MS = 120

    /** نابض قياسي لتغيّر الحجم والمواضع. */
    fun <T> standardSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    /** نابض بلمسة ارتداد خفيفة لظهور العناصر. */
    fun <T> gentleSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = Spring.StiffnessMediumLow
    )
}

// ---------------------------------------------------------------------------
// خطوط — ارتفاع سطر سخي للعربية، وبلا تباعد أحرف حتى لا تنكسر الوصلات
// ---------------------------------------------------------------------------

private fun hermesStyle(
    weight: FontWeight,
    size: Int,
    lineHeight: Int
) = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = 0.sp
)

private val HermesTypography = Typography(
    displaySmall = hermesStyle(FontWeight.Bold, 36, 44),
    headlineLarge = hermesStyle(FontWeight.Bold, 30, 38),
    headlineMedium = hermesStyle(FontWeight.Bold, 26, 34),
    headlineSmall = hermesStyle(FontWeight.Bold, 23, 31),
    titleLarge = hermesStyle(FontWeight.Bold, 20, 28),
    titleMedium = hermesStyle(FontWeight.SemiBold, 16, 24),
    titleSmall = hermesStyle(FontWeight.SemiBold, 14, 20),
    bodyLarge = hermesStyle(FontWeight.Normal, 16, 26),
    bodyMedium = hermesStyle(FontWeight.Normal, 14, 22),
    bodySmall = hermesStyle(FontWeight.Normal, 12, 18),
    labelLarge = hermesStyle(FontWeight.SemiBold, 14, 20),
    labelMedium = hermesStyle(FontWeight.SemiBold, 12, 16),
    labelSmall = hermesStyle(FontWeight.SemiBold, 11, 15)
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
        shapes = HermesShapes,
        content = content
    )
}

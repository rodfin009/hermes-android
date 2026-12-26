package com.hermes.android.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * نظام تصميم Hermes — الاتجاه الافتراضي «حبر الليل» Night Ink.
 *
 * حبر ليلي عميق (خلفية #070B12) + فقاعة مستخدم متدرّجة نيلي→بنفسجي
 * (#4059E8→#6B4FE0، وتدرّج مناظر لكل لون تمييز) + هالة سماوية
 * (#39D5FF) خلف الشريط العائم ونبض الهوية أثناء العمل. اتجاها
 * «ورق النهار» و«فوسفور» محفوظان كخيارات مظهر قابلة للتبديل من
 * الإعدادات ([VisualDirection])، ولكل اتجاه قيمه الأساسية للفاتح
 * والداكن معاً حتى يبقى وضع المظهر (نظام/داكن/فاتح) فعّالاً فوقها:
 * «النظام» يأخذ طبيعة الاتجاه (حبر الليل وفوسفور داكنان، ورق النهار
 * فاتح)، و«داكن»/«فاتح» يفرضان درجتهما من الاتجاه نفسه.
 * كل القيم هنا tokens تستهلكها المكوّنات بدل الأرقام المبعثرة.
 * تباين كل نص على خلفيته ≥4.5:1 في الاتجاهات الثلاثة ودرجتيها.
 */

/** اختيار المظهر من الإعدادات. */
enum class ThemeMode(val label: String) {
    SYSTEM("النظام"), DARK("داكن"), LIGHT("فاتح")
}

/**
 * اتجاه بصري كامل بألوانه الأساسية. الحاويات والحدود تُشتق في
 * [HermesTheme] بمزج الخلفية نحو لون النص، فتكفي هذه القيم الأساسية
 * لتبديل المظهر كله دون لوحة كاملة لكل اتجاه.
 */
enum class VisualDirection(
    val label: String,
    /** طبيعة الاتجاه عند وضع «النظام». */
    val darkByDefault: Boolean,
    /** لون الهالة خلف الشريط العائم ونبض الهوية. */
    val halo: Color,
    val backgroundDark: Color,
    val surfaceDark: Color,
    val onDark: Color,
    val onVariantDark: Color,
    val backgroundLight: Color,
    val surfaceLight: Color,
    val onLight: Color,
    val onVariantLight: Color
) {
    /** الافتراضي: حبر ليلي #070B12 وهالة سماوية #39D5FF. */
    NIGHT_INK(
        "حبر الليل", true, Color(0xFF39D5FF),
        Color(0xFF070B12), Color(0xFF0C1220),
        Color(0xFFE8EEF7), Color(0xFFA9B8CC),
        Color(0xFFF2F5FA), Color(0xFFFFFFFF),
        Color(0xFF141C2A), Color(0xFF4C5B6E)
    ),

    /** ورق دافئ فاتح نهاراً وبنّي حبري داكناً، هالة كهرمانية. */
    DAY_PAPER(
        "ورق النهار", false, Color(0xFFF2B04C),
        Color(0xFF171208), Color(0xFF211A10),
        Color(0xFFF3E9D7), Color(0xFFC9B79C),
        Color(0xFFF7F1E5), Color(0xFFFFFDF7),
        Color(0xFF2A2118), Color(0xFF6B5B47)
    ),

    /** أخضر فوسفوري على أسود مخضرّ، هالة خضراء مضيئة. */
    PHOSPHOR(
        "فوسفور", true, Color(0xFF39FF88),
        Color(0xFF031207), Color(0xFF071A0C),
        Color(0xFFD9F7DC), Color(0xFF9BD8A6),
        Color(0xFFEAF6EA), Color(0xFFF7FCF7),
        Color(0xFF122B16), Color(0xFF3F5C44)
    )
}

/** هل الدرجة الداكنة فعّالة؟ «النظام» يتبع طبيعة الاتجاه البصري. */
@Composable
fun hermesIsDark(mode: ThemeMode, direction: VisualDirection): Boolean =
    when (mode) {
        ThemeMode.SYSTEM -> direction.darkByDefault
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

// ---------------------------------------------------------------------------
// ألوان العلامة الثابتة (للتدرّجات التي تحمل نصاً أبيض في الوضعين)
// ---------------------------------------------------------------------------

object HermesBrand {
    /** نيلي حبر الليل — بداية تدرّج فقاعة المستخدم والهوية. */
    val Indigo = Color(0xFF4059E8)

    /** بنفسجي حبر الليل — نهاية التدرّج (نص أبيض فوق الطرفين ≥5.5:1). */
    val Violet = Color(0xFF6B4FE0)

    /** هالة سماوية خلف الشريط العائم ونبض الهوية أثناء العمل. */
    val Halo = Color(0xFF39D5FF)

    /** تدرّج العلامة الافتراضي (النيلي)؛ بقية التمييزات في [hermesAccentOptions]. */
    val heroBrush: Brush
        get() = Brush.linearGradient(
            colors = listOf(Indigo, Violet),
            start = Offset.Zero,
            end = Offset.Infinite
        )
}

/**
 * تدرّج الإجراءات الرئيسية مشتقّ كلياً من لون التمييز الحالي.
 *
 * الإصلاح: كان التدرّج primary ← secondary، وsecondary فيروزي ثابت لا
 * يتغيّر مع لون التمييز المختار من الإعدادات، فاختيار المرجاني أو
 * الكهرماني كان يمزجه بالفيروزي. الآن الطرف الثاني مزج من primary نحو
 * onPrimaryContainer (درجة عميقة من عائلة اللون نفسه في الفاتح، وفاتحة
 * في الداكن)، فيبقى التدرّج داخل عائلة accent واحدة ويحافظ على تباين
 * النص فوقه (onPrimary) في الوضعين ولكل ألوان التمييز.
 */
@Composable
fun hermesAccentBrush(): Brush {
    val colors = MaterialTheme.colorScheme
    return Brush.linearGradient(
        colors = listOf(
            colors.primary,
            lerp(colors.primary, colors.onPrimaryContainer, 0.45f)
        ),
        start = Offset.Zero,
        end = Offset.Infinite
    )
}

/** تدرّج ناعم من حاويات الألوان الحالية — للخلفيات الهادئة داخل البطاقات. */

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
// ألوان دلالية — نجاح/تحذير/معلومة بأدوار Material نفسها (لون/عليه/حاوية)
// ---------------------------------------------------------------------------

/**
 * ألوان الحالات الدلالية التي لا يوفرها Material 3 (فيه error فقط).
 * المكوّنات تستهلكها من هنا بدل قيم hex مبعثرة، فتتكيّف مع الفاتح/الداكن.
 * الاستعمال: `MaterialTheme.semanticColors.success` أو
 * `LocalHermesSemanticColors.current.warning`.
 */
data class HermesSemanticColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val info: Color,
    val onInfo: Color,
    val infoContainer: Color,
    val onInfoContainer: Color
)

private val LightSemanticColors = HermesSemanticColors(
    success = Color(0xFF177245),
    onSuccess = Color.White,
    successContainer = Color(0xFFD3F0DF),
    onSuccessContainer = Color(0xFF0B3D24),
    warning = Color(0xFF9A6206),
    onWarning = Color.White,
    warningContainer = Color(0xFFF7E3B8),
    onWarningContainer = Color(0xFF4A3205),
    info = Color(0xFF1D6FB8),
    onInfo = Color.White,
    infoContainer = Color(0xFFD6EBF7),
    onInfoContainer = Color(0xFF0C3A54)
)

private val DarkSemanticColors = HermesSemanticColors(
    success = Color(0xFF6FD598),
    onSuccess = Color(0xFF0B3D24),
    successContainer = Color(0xFF14532D),
    onSuccessContainer = Color(0xFFD3F0DF),
    warning = Color(0xFFF2C94C),
    onWarning = Color(0xFF4A3205),
    warningContainer = Color(0xFF5E420C),
    onWarningContainer = Color(0xFFF7E3B8),
    info = Color(0xFF8FCBEE),
    onInfo = Color(0xFF0C3A54),
    infoContainer = Color(0xFF144A66),
    onInfoContainer = Color(0xFFD6EBF7)
)

/** الألوان الدلالية الحالية؛ يوفرها [HermesTheme] حسب الوضع. */
val LocalHermesSemanticColors =
    staticCompositionLocalOf { LightSemanticColors }

/** اختصار قراءة: `MaterialTheme.semanticColors`. */
val MaterialTheme.semanticColors: HermesSemanticColors
    @Composable get() = LocalHermesSemanticColors.current

// ---------------------------------------------------------------------------
// ألوان التمييز القابلة للاختيار من الإعدادات (Appearance)
// ---------------------------------------------------------------------------

/**
 * لون تمييز واحد بدرجاته للفاتح والداكن. تعيش القيم هنا في نظام
 * التصميم حتى لا تحمل المكوّنات أي hex.
 */
data class HermesAccentOption(
    val id: String,
    val label: String,
    /** الأساسي في الفاتح (نص أبيض فوقه ≥4.5:1). */
    val primary: Color,
    /** الأساسي في الداكن: درجة فاتحة من اللون نفسه حتى لا ينهار التباين
     *  على الخلفية شبه السوداء (النيلي المشبع = 3.4:1 فقط). */
    val primaryDark: Color,
    val onPrimaryDark: Color,
    val containerLight: Color,
    val onContainerLight: Color,
    val containerDark: Color,
    val onContainerDark: Color,
    /** طرفا تدرّج فقاعة المستخدم والهوية لهذا التمييز؛ نص أبيض
     *  فوق كل طرف ≥4.5:1 (النيلي #4059E8→#6B4FE0 هو الأصل). */
    val gradientStart: Color,
    val gradientEnd: Color
)

val hermesAccentOptions = listOf(
    HermesAccentOption(
        "indigo", "نيلي", Color(0xFF3B5BDB), Color(0xFF9DB8FF), Color(0xFF0B2350),
        Color(0xFFDCE6FF), Color(0xFF12265E), Color(0xFF25407E), Color(0xFFDCE6FF),
        Color(0xFF4059E8), Color(0xFF6B4FE0)
    ),
    HermesAccentOption(
        "teal", "فيروزي", Color(0xFF0B7A75), Color(0xFF6FD3CB), Color(0xFF00332F),
        Color(0xFFC7ECE8), Color(0xFF053B38), Color(0xFF0B4A46), Color(0xFFC7ECE8),
        Color(0xFF0B7A75), Color(0xFF0E5FA8)
    ),
    HermesAccentOption(
        "plum", "بنفسجي", Color(0xFF8E4FA3), Color(0xFFD9A8E6), Color(0xFF3A1445),
        Color(0xFFF2DFF5), Color(0xFF3A1445), Color(0xFF5B2E6E), Color(0xFFF2DFF5),
        Color(0xFF8E4FA3), Color(0xFF5B3FA8)
    ),
    HermesAccentOption(
        "coral", "مرجاني", Color(0xFFC93A3A), Color(0xFFFFB4AB), Color(0xFF690005),
        Color(0xFFFFDAD6), Color(0xFF5C1A16), Color(0xFF7A2A24), Color(0xFFFFDAD6),
        Color(0xFFC93A3A), Color(0xFFA83A6B)
    ),
    HermesAccentOption(
        "amber", "كهرماني", Color(0xFF9A6206), Color(0xFFF2C94C), Color(0xFF4A3205),
        Color(0xFFF7E3B8), Color(0xFF4A3205), Color(0xFF5E420C), Color(0xFFF7E3B8),
        Color(0xFF9A6206), Color(0xFFB84A1B)
    ),
    HermesAccentOption(
        "green", "أخضر", Color(0xFF2E7D32), Color(0xFFA5D6A7), Color(0xFF0C3B10),
        Color(0xFFCDE8CE), Color(0xFF0C3B10), Color(0xFF1E5230), Color(0xFFCDE8CE),
        Color(0xFF2E7D32), Color(0xFF0B7A75)
    )
)

/** لون التمييز الحالي؛ يوفره HermesApp من إعدادات المظهر المحفوظة. */
val LocalHermesAccent =
    staticCompositionLocalOf { hermesAccentOptions.first() }

/**
 * تدرّج فقاعة المستخدم وهوية الترويسة من لون التمييز الحالي
 * (نيلي→بنفسجي افتراضياً). النص فوقه أبيض دائماً في الوضعين،
 * وكل طرف من كل تدرّج ≥4.5:1 مع الأبيض.
 */
@Composable
fun hermesUserBubbleBrush(): Brush {
    val accent = LocalHermesAccent.current
    return Brush.linearGradient(
        colors = listOf(accent.gradientStart, accent.gradientEnd),
        start = Offset.Zero,
        end = Offset.Infinite
    )
}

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

/** مقاسات أيقونات موحّدة وهدف لمس قياسي لكل زر أيقوني. */
object HermesIconSize {
    /** الأيقونة القياسية داخل الأزرار والصفوف. */
    val standard = 24.dp

    /** أيقونة مضغوطة داخل الحبوب والشرائح. */
    val compact = 22.dp

    /** أدنى هدف لمس لأي عنصر قابل للضغط. */
    val touchTarget = 48.dp
}

/** زوايا سخية ومتدرّجة — من الشارات الصغيرة إلى البطاقات الكبيرة. */
object HermesRadius {
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 24.dp

    /** بطاقات الإعدادات والأقسام (SectionCard يستهلك هذا التوكن). */
    val xxl = 24.dp
    val settingsCard = 24.dp

    /** زاويتا الدرج الجانبي الحرتان. */
    val drawer = 28.dp
}

/** مقاسات هيكلية ثابتة لاتجاه حبر الليل. */
object HermesLayout {
    /** ارتفاع الشريط العائم السفلي. */
    val floatingBarHeight = 64.dp

    /** عرض الدرج الجانبي من عرض الشاشة. */
    const val DRAWER_WIDTH_FRACTION = 0.85f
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
    /** مدد الحركة بالملي ثانية — كلها ضمن نطاق 150–300. */
    const val ENTER_MS = 260
    const val EXIT_MS = 180
    const val PRESS_MS = 150

    /** مدة قياسية لتغيّر اللون/الحجم في عناصر التنقّل. */
    const val STANDARD_MS = 220

    /** نبض هالة الهوية أثناء عمل الوكيل فقط (chatBusy). */
    const val IDENTITY_PULSE_MS = 2400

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

/**
 * خط التطبيق العربي: خط النظام الافتراضي، وهو على أجهزة أندرويد خط
 * عربي أصيل (Noto Naskh Arabic غالباً) بأوزان كاملة، فلا حاجة لملف
 * خط خارجي ولا لتنزيل أي خط.
 *
 * إن أُريد خط مدمج لاحقاً: ضع ملفاته في `res/font/` مع ملف عائلة
 * `res/font/hermes_arabic.xml`، ثم بدّل هذا السطر وحده إلى
 * `FontFamily(Font(R.font.hermes_arabic))` — كل الأنماط تمرّ من هنا.
 */
val HermesFontFamily: FontFamily = FontFamily.Default

private fun hermesStyle(
    weight: FontWeight,
    size: Int,
    lineHeight: Int
) = TextStyle(
    fontFamily = HermesFontFamily,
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
    // نص عربي أساسي 16/28 — ارتفاع سطر سخي لتشكيل الحروف العربية.
    bodyLarge = hermesStyle(FontWeight.Normal, 16, 28),
    bodyMedium = hermesStyle(FontWeight.Normal, 14, 22),
    bodySmall = hermesStyle(FontWeight.Normal, 12, 18),
    labelLarge = hermesStyle(FontWeight.SemiBold, 14, 20),
    labelMedium = hermesStyle(FontWeight.SemiBold, 12, 16),
    labelSmall = hermesStyle(FontWeight.SemiBold, 11, 15)
)

@Composable
fun HermesTheme(
    mode: ThemeMode,
    direction: VisualDirection = VisualDirection.NIGHT_INK,
    content: @Composable () -> Unit
) {
    val dark = hermesIsDark(mode, direction)
    val base = if (dark) DarkColors else LightColors
    val background =
        if (dark) direction.backgroundDark else direction.backgroundLight
    val onSurface = if (dark) direction.onDark else direction.onLight
    // أسطح الاتجاه فوق لوحة Material الكاملة: الخلفية والسطح والنصوص
    // من الاتجاه، والحاويات/الحدود مشتقة بمزج الخلفية نحو النص حتى
    // تبقى متناسقة في الاتجاهات الثلاثة ودرجتيها دون لوحات إضافية.
    val colors = base.copy(
        background = background,
        onBackground = onSurface,
        surface = if (dark) direction.surfaceDark else direction.surfaceLight,
        onSurface = onSurface,
        surfaceVariant = lerp(background, onSurface, 0.12f),
        onSurfaceVariant =
            if (dark) direction.onVariantDark else direction.onVariantLight,
        surfaceDim = background,
        surfaceBright = lerp(background, onSurface, 0.16f),
        surfaceContainerLowest = background,
        surfaceContainerLow = lerp(background, onSurface, 0.04f),
        surfaceContainer = lerp(background, onSurface, 0.07f),
        surfaceContainerHigh = lerp(background, onSurface, 0.10f),
        surfaceContainerHighest = lerp(background, onSurface, 0.13f),
        outline = lerp(background, onSurface, 0.45f),
        outlineVariant = lerp(background, onSurface, 0.22f)
    )
    CompositionLocalProvider(
        LocalHermesSemanticColors provides
            if (dark) DarkSemanticColors else LightSemanticColors
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = HermesTypography,
            shapes = HermesShapes,
            content = content
        )
    }
}

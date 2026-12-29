package com.hermes.android.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.annotation.DrawableRes
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin
import org.json.JSONObject

/**
 * قاعدة الشعارات: الأصل من assets/provider-logos/ يفوز دائماً.
 * العلامات المرسومة والحروف بديل فقط عند غياب الأصل — لا تقليد يحل محل أصل موجود.
 *
 * الحجر الصحي أدناه يقتصر على أصول ثبت فسادها بصرياً فقط:
 *  - fireworks: مسار الأصل ضئيل/مبعثر؛ البديل علامة انفجار متجهية نظيفة بنفس لون العلامة.
 *
 * nous-portal و zai لم يعودا محجورين: أصولهما الأصلية موجودة في assets/provider-logos/
 * ويجب أن تُعرض بدلاً من الحرف N أو Z. anthropic يُعرض بأصله إن وجد، وإلا بعلامة Claude
 * المتجهية — لا حرف AI.
 */
enum class ProviderMark {
    OPENAI, CLAUDE, GEMINI, XAI, MISTRAL, META, MOONSHOT,
    NVIDIA, FIREWORKS, ZAI, LETTER
}

@Immutable
data class ProviderBrand(
    val name: String,
    val fg: Color,
    val mark: ProviderMark,
    val letter: String = ""
)

/** بلاطة موحّدة لكل الشعارات في الثيمين — خلفية الشعار لا تتغيّر بتغيّر المزوّد. */
private val LogoTile = Color(0xFF14171F)
private val NvidiaGreen = Color(0xFF76B900)
private val FireworksPurple = Color(0xFFB794F6)
private val ZaiBlue = Color(0xFF6D8DFF)

/**
 * لا نحجر nous-portal ولا zai ولا anthropic: أصولها الأصلية هي المطلوبة.
 * fireworks فقط ما زال محجوراً لأن أصله المرفق غير مقروء بصرياً.
 */
private val BAD_ASSET_IDS = setOf("fireworks")

/**
 * أسماء بديلة لمفاتيح logos.json — نجرّبها قبل slug الاسم المعروض.
 * لا ننشئ أصولاً ولا نخمّن ملفات غير موجودة؛ إن غاب الأصل نرجع للعلامة المتجهية.
 */
private val ASSET_ALIASES: Map<String, List<String>> = mapOf(
    "nous-portal" to listOf("nous-portal", "nous", "nousresearch", "nous-research"),
    "zai" to listOf("zai", "z-ai", "zai-org", "z-ai-org"),
    "anthropic" to listOf("anthropic", "claude", "anthropic-ai"),
    "openai" to listOf("openai", "openai-codex"),
    "openai-codex" to listOf("openai-codex", "openai"),
    "nvidia" to listOf("nvidia", "nvidia-build"),
    "fireworks" to listOf("fireworks", "fireworks-ai"),
    "novita" to listOf("novita", "novita-ai"),
    "ai-gateway" to listOf("ai-gateway", "gateway"),
    "ramp-router" to listOf("ramp-router", "ramp"),
    "openrouter" to listOf("openrouter", "open-router")
)

fun providerBrand(id: String, displayName: String = ""): ProviderBrand {
    val white = Color(0xFFEDEFF5)
    return when (id) {
        "nous-portal" -> ProviderBrand("Nous", white, ProviderMark.LETTER, "N")
        "openai", "openai-codex", "azure-ai-foundry" ->
            ProviderBrand("OpenAI", white, ProviderMark.OPENAI)
        "anthropic" -> ProviderBrand("Anthropic", Color(0xFFD97757), ProviderMark.CLAUDE)
        "openrouter" -> ProviderBrand("OpenRouter", white, ProviderMark.LETTER, "R")
        "ramp-router" -> ProviderBrand("Ramp", Color(0xFFFFE95C), ProviderMark.LETTER, "R")
        "fireworks" -> ProviderBrand("Fireworks", FireworksPurple, ProviderMark.FIREWORKS)
        "novita" -> ProviderBrand("Novita", Color(0xFF38BDF8), ProviderMark.LETTER, "N")
        "ai-gateway" -> ProviderBrand("AI Gateway", white, ProviderMark.LETTER, "▲")
        "zai" -> ProviderBrand("z.ai", ZaiBlue, ProviderMark.ZAI)
        "kimi", "kimi-china" -> ProviderBrand("Moonshot", white, ProviderMark.MOONSHOT)
        "arcee" -> ProviderBrand("Arcee", Color(0xFFA78BFA), ProviderMark.LETTER, "A")
        "gmi-cloud" -> ProviderBrand("GMI", Color(0xFF22D3EE), ProviderMark.LETTER, "G")
        "nebius" -> ProviderBrand("Nebius", white, ProviderMark.LETTER, "N")
        "actual-computer" -> ProviderBrand("Actual", white, ProviderMark.LETTER, "A")
        "minimax", "minimax-china", "minimax-oauth" ->
            ProviderBrand("MiniMax", Color(0xFFFF6A3D), ProviderMark.LETTER, "M")
        "xai", "xai-oauth" -> ProviderBrand("xAI", white, ProviderMark.XAI)
        "qwen-cloud", "alibaba-coding-plan", "alibaba-token-plan" ->
            ProviderBrand("Qwen", Color(0xFF8B87FF), ProviderMark.LETTER, "Q")
        "kilo-code" -> ProviderBrand("Kilo", Color(0xFFFBBF24), ProviderMark.LETTER, "K")
        "xiaomi-mimo" -> ProviderBrand("Xiaomi", Color(0xFFFF6900), ProviderMark.LETTER, "Mi")
        "tencent-tokenhub", "tencent-tokenplan" ->
            ProviderBrand("Tencent", Color(0xFF4C8DFF), ProviderMark.LETTER, "T")
        "opencode-zen", "opencode-go" -> ProviderBrand("OpenCode", white, ProviderMark.LETTER, "O")
        "commandcode" -> ProviderBrand("CommandCode", white, ProviderMark.LETTER, "C")
        "deepseek" -> ProviderBrand("DeepSeek", Color(0xFF4D6BFE), ProviderMark.LETTER, "D")
        "huggingface" -> ProviderBrand("Hugging Face", Color(0xFFFFD21E), ProviderMark.LETTER, "HF")
        "gemini", "vertex-ai" -> ProviderBrand("Gemini", Color(0xFF4285F4), ProviderMark.GEMINI)
        "aws-bedrock" -> ProviderBrand("AWS", Color(0xFFFF9900), ProviderMark.LETTER, "aws")
        "nvidia" -> ProviderBrand("NVIDIA", NvidiaGreen, ProviderMark.LETTER, "N")
        "ollama-cloud" -> ProviderBrand("Ollama", white, ProviderMark.LETTER, "O")
        "stepfun" -> ProviderBrand("StepFun", Color(0xFF60A5FA), ProviderMark.LETTER, "S")
        "lm-studio" -> ProviderBrand("LM Studio", Color(0xFFA5B4FC), ProviderMark.LETTER, "LM")
        "custom" -> ProviderBrand("Custom", white, ProviderMark.LETTER, "+")
        else -> {
            val k = (id + " " + displayName).lowercase()
            when {
                k.contains("openai") || k.contains("azure") ->
                    ProviderBrand("OpenAI", white, ProviderMark.OPENAI)
                k.contains("anthropic") || k.contains("claude") ->
                    ProviderBrand("Anthropic", Color(0xFFD97757), ProviderMark.CLAUDE)
                k.contains("gemini") || k.contains("google") ->
                    ProviderBrand("Gemini", Color(0xFF4285F4), ProviderMark.GEMINI)
                k.contains("nvidia") -> ProviderBrand("NVIDIA", NvidiaGreen, ProviderMark.LETTER, "N")
                k.contains("xai") || k.contains("grok") -> ProviderBrand("xAI", white, ProviderMark.XAI)
                k.contains("moonshot") || k.contains("kimi") ->
                    ProviderBrand("Moonshot", white, ProviderMark.MOONSHOT)
                k.contains("mistral") -> ProviderBrand("Mistral", Color(0xFFFF8205), ProviderMark.MISTRAL)
                k.contains("meta") || k.contains("llama") ->
                    ProviderBrand("Meta", Color(0xFF0082FB), ProviderMark.META)
                else -> ProviderBrand(
                    displayName.ifBlank { id }, white, ProviderMark.LETTER,
                    (displayName.ifBlank { id }).firstOrNull()?.uppercase() ?: "?"
                )
            }
        }
    }
}

/** بديل فقط عند غياب الأصل — الأصل من assets يفوز دائماً في ProviderLogo. */
private fun DrawScope.drawBrandMark(brand: ProviderBrand) {
    val r = size.minDimension / 2f
    val c = center
    fun dir(deg: Double) =
        Offset(cos(Math.toRadians(deg)).toFloat(), sin(Math.toRadians(deg)).toFloat())

    when (brand.mark) {
        ProviderMark.OPENAI -> {
            val path = Path()
            for (i in 0 until 6) {
                val a1 = (i * 60 - 90).toDouble()
                val a2 = ((i + 1) * 60 - 90).toDouble()
                val pIn = c + dir(a1) * (r * 0.18f)
                val pOut = c + dir(a1) * (r * 0.82f)
                val pNext = c + dir(a2) * (r * 0.82f)
                path.moveTo(pIn.x, pIn.y)
                path.lineTo(pOut.x, pOut.y)
                path.lineTo(pNext.x, pNext.y)
            }
            drawPath(
                path,
                brand.fg,
                style = Stroke(width = r * 0.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        ProviderMark.CLAUDE -> {
            for (i in 0 until 12) {
                val d = dir((i * 30).toDouble())
                val len = if (i % 2 == 0) 0.95f else 0.68f
                drawLine(
                    brand.fg,
                    c + d * (r * 0.22f),
                    c + d * (r * len),
                    strokeWidth = r * 0.17f,
                    cap = StrokeCap.Round
                )
            }
        }

        ProviderMark.GEMINI -> {
            val path = Path().apply {
                moveTo(c.x, c.y - r)
                quadraticBezierTo(c.x, c.y, c.x + r, c.y)
                quadraticBezierTo(c.x, c.y, c.x, c.y + r)
                quadraticBezierTo(c.x, c.y, c.x - r, c.y)
                quadraticBezierTo(c.x, c.y, c.x, c.y - r)
                close()
            }
            drawPath(
                path,
                Brush.sweepGradient(
                    listOf(Color(0xFF4285F4), Color(0xFF9B72CB), Color(0xFFD96570), Color(0xFF4285F4)),
                    center = c
                )
            )
        }

        ProviderMark.XAI -> {
            drawLine(
                brand.fg,
                c + Offset(-r * 0.72f, -r * 0.78f),
                c + Offset(r * 0.72f, r * 0.78f),
                strokeWidth = r * 0.34f,
                cap = StrokeCap.Butt
            )
            drawLine(
                brand.fg,
                c + Offset(r * 0.72f, -r * 0.78f),
                c + Offset(-r * 0.72f, r * 0.78f),
                strokeWidth = r * 0.16f,
                cap = StrokeCap.Butt
            )
        }

        ProviderMark.MISTRAL -> {
            val colors = listOf(
                Color(0xFFFFD800), Color(0xFFFFAF00), Color(0xFFFF8205),
                Color(0xFFFA500F), Color(0xFFE10500)
            )
            val heights = listOf(0.45f, 0.7f, 1f, 0.7f, 0.45f)
            val w = size.width / 5f
            for (i in 0 until 5) {
                val h = size.height * heights[i]
                drawRect(
                    colors[i],
                    topLeft = Offset(i * w + w * 0.06f, size.height - h),
                    size = androidx.compose.ui.geometry.Size(w * 0.88f, h)
                )
            }
        }

        ProviderMark.META -> {
            val path = Path().apply {
                moveTo(c.x - r, c.y)
                cubicTo(c.x - r, c.y - r * 0.95f, c.x - r * 0.1f, c.y - r * 0.95f, c.x, c.y)
                cubicTo(c.x + r * 0.1f, c.y + r * 0.95f, c.x + r, c.y + r * 0.95f, c.x + r, c.y)
                cubicTo(c.x + r, c.y - r * 0.95f, c.x + r * 0.1f, c.y - r * 0.95f, c.x, c.y)
                cubicTo(c.x - r * 0.1f, c.y + r * 0.95f, c.x - r, c.y + r * 0.95f, c.x - r, c.y)
                close()
            }
            drawPath(
                path,
                brand.fg,
                style = Stroke(width = r * 0.22f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        ProviderMark.MOONSHOT -> {
            drawCircle(brand.fg, radius = r * 0.92f, center = c)
            drawCircle(LogoTile, radius = r * 0.78f, center = c + Offset(r * 0.48f, -r * 0.18f))
        }

        ProviderMark.FIREWORKS -> {
            for (i in 0 until 10) {
                val d = dir((i * 36 - 90).toDouble())
                val inner = if (i % 2 == 0) 0.16f else 0.30f
                val outer = if (i % 2 == 0) 0.94f else 0.68f
                drawLine(
                    brand.fg,
                    c + d * (r * inner),
                    c + d * (r * outer),
                    strokeWidth = r * 0.16f,
                    cap = StrokeCap.Round
                )
            }
            drawCircle(brand.fg, radius = r * 0.15f, center = c)
        }

        ProviderMark.ZAI -> {
            val path = Path().apply {
                moveTo(c.x - r * 0.72f, c.y - r * 0.62f)
                lineTo(c.x + r * 0.72f, c.y - r * 0.62f)
                lineTo(c.x - r * 0.72f, c.y + r * 0.62f)
                lineTo(c.x + r * 0.72f, c.y + r * 0.62f)
            }
            drawPath(
                path,
                brand.fg,
                style = Stroke(width = r * 0.24f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawCircle(
                brand.fg,
                radius = r * 0.12f,
                center = Offset(c.x + r * 0.68f, c.y + r * 0.72f)
            )
        }

        ProviderMark.NVIDIA -> Unit
        ProviderMark.LETTER -> Unit
    }
}

private data class LogoPath(val path: Path, val color: Color?)

private data class LogoAsset(
    val paths: List<LogoPath>,
    val vbX: Float, val vbY: Float, val vbW: Float, val vbH: Float,
    val bitmap: ImageBitmap?
)

private val logoCache = mutableMapOf<String, LogoAsset?>()
private val servicePathCache =
    mutableMapOf<String, List<Pair<androidx.compose.ui.graphics.Path, Color?>>>()
private val servicePngCache = mutableMapOf<String, androidx.compose.ui.graphics.ImageBitmap?>()
private var logoIndex: Map<String, String>? = null

private fun svgAttr(tag: String, name: String): String? =
    Regex("""\b$name\s*=\s*"([^"]*)"""").find(tag)?.groupValues?.get(1)
        ?: Regex("""\b$name\s*=\s*'([^']*)'""").find(tag)?.groupValues?.get(1)

private fun parseSvgColor(raw: String?): Color? {
    val v = raw?.trim()?.lowercase() ?: return null
    if (v.isEmpty() || v == "none" || v == "transparent" || v == "currentcolor") return null
    if (v.startsWith("#")) {
        val hex = v.removePrefix("#")
        return when (hex.length) {
            3 -> runCatching {
                Color(
                    Integer.parseInt(hex[0].toString().repeat(2), 16),
                    Integer.parseInt(hex[1].toString().repeat(2), 16),
                    Integer.parseInt(hex[2].toString().repeat(2), 16)
                )
            }.getOrNull()
            6, 8 -> runCatching {
                Color(
                    Integer.parseInt(hex.substring(0, 2), 16),
                    Integer.parseInt(hex.substring(2, 4), 16),
                    Integer.parseInt(hex.substring(4, 6), 16)
                )
            }.getOrNull()
            else -> null
        }
    }
    if (v.startsWith("rgb")) {
        val nums = Regex("""[\d.]+""").findAll(v).mapNotNull { it.value.toFloatOrNull() }.toList()
        if (nums.size >= 3) return Color(nums[0].toInt(), nums[1].toInt(), nums[2].toInt())
    }
    return when (v) {
        "white" -> Color.White
        "black" -> Color.Black
        else -> null
    }
}

private fun loadLogo(
    context: android.content.Context,
    providerId: String,
    displayName: String
): LogoAsset? {
    val key = providerId.lowercase()
    if (key in BAD_ASSET_IDS) return null
    if (logoCache.containsKey(key)) return logoCache[key]

    val result = runCatching {
        val index = logoIndex ?: run {
            val json = context.assets.open("provider-logos/logos.json").bufferedReader().readText()
            val obj = JSONObject(json)
            val map = mutableMapOf<String, String>()
            obj.keys().forEach { k ->
                map[k.lowercase()] = obj.getJSONObject(k).getString("file")
            }
            logoIndex = map
            map
        }
        val slug = displayName.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
        val candidates = buildList {
            addAll(ASSET_ALIASES[key].orEmpty())
            add(key)
            if (slug.isNotBlank()) add(slug)
        }
        val file = candidates.firstNotNullOfOrNull { index[it] } ?: return@runCatching null
        val bytes = context.assets.open("provider-logos/$file").readBytes()
        if (file.endsWith(".svg")) {
            val text = bytes.decodeToString()
            val vb = Regex("""viewBox\s*=\s*["']\s*([\d.\-]+)[\s,]+([\d.\-]+)[\s,]+([\d.\-]+)[\s,]+([\d.\-]+)""")
                .find(text)?.groupValues
            val vbX = vb?.get(1)?.toFloatOrNull() ?: 0f
            val vbY = vb?.get(2)?.toFloatOrNull() ?: 0f
            val vbW = vb?.get(3)?.toFloatOrNull()?.takeIf { it > 0 } ?: 24f
            val vbH = vb?.get(4)?.toFloatOrNull()?.takeIf { it > 0 } ?: vbW
            val svgFill = svgAttr(
                Regex("""<svg\b[^>]*>""", RegexOption.IGNORE_CASE).find(text)?.value ?: "",
                "fill"
            )
            val paths = mutableListOf<LogoPath>()
            Regex("""<path\b[^>]*>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .findAll(text).forEach { m ->
                    val tag = m.value
                    val d = svgAttr(tag, "d") ?: return@forEach
                    val styleFill = Regex("""fill\s*:\s*([^;"}']+)""").find(tag)?.groupValues?.get(1)
                    val fill = svgAttr(tag, "fill") ?: styleFill ?: svgFill
                    val normalizedFill = fill?.trim()?.lowercase()
                    if (normalizedFill == "none" || normalizedFill == "transparent") return@forEach
                    val path = PathParser().parsePathString(d).toPath()
                    if (tag.contains("evenodd", ignoreCase = true)) path.fillType = PathFillType.EvenOdd
                    paths.add(LogoPath(path, parseSvgColor(fill)))
                }
            if (paths.isEmpty()) return@runCatching null
            LogoAsset(paths, vbX, vbY, vbW, vbH, null)
        } else {
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: return@runCatching null
            LogoAsset(emptyList(), 0f, 0f, 24f, 24f, bmp.asImageBitmap())
        }
    }.getOrNull()

    logoCache[key] = result
    return result
}

/** بلاطة شعار المزوّد: الأصل من assets بألوانه الحقيقية دائماً، وبديله علامة/حرف فقط عند غياب الأصل. */
@Composable
fun ProviderLogo(
    providerId: String,
    displayName: String = "",
    size: Dp = 32.dp,
    modifier: Modifier = Modifier
) {
    val brand = remember(providerId, displayName) { providerBrand(providerId, displayName) }
    val context = LocalContext.current
    val logo = remember(providerId, displayName) { loadLogo(context, providerId, displayName) }
    val forceColor: Color? = if (providerId.equals("nvidia", true)) NvidiaGreen else null
    val shape = RoundedCornerShape(size * 0.26f)

    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(LogoTile)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), shape),
        contentAlignment = Alignment.Center
    ) {
        when {
            logo?.bitmap != null -> Image(
                logo.bitmap,
                contentDescription = displayName.ifBlank { providerId },
                modifier = Modifier.matchParentSize().padding(size * 0.12f),
                contentScale = ContentScale.Fit,
                filterQuality = FilterQuality.High
            )

            logo != null && logo.paths.isNotEmpty() -> Canvas(
                Modifier.matchParentSize().padding(size * 0.16f)
            ) {
                val s = minOf(this.size.width / logo.vbW, this.size.height / logo.vbH)
                val dx = (this.size.width - logo.vbW * s) / 2f
                val dy = (this.size.height - logo.vbH * s) / 2f
                withTransform({
                    translate(dx, dy)
                    scale(s, s, Offset.Zero)
                    translate(-logo.vbX, -logo.vbY)
                }) {
                    logo.paths.forEach { p ->
                        drawPath(p.path, forceColor ?: p.color ?: brand.fg)
                    }
                }
            }

            brand.mark == ProviderMark.LETTER -> Text(
                brand.letter,
                color = brand.fg,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * when {
                    brand.letter.length > 2 -> 0.26f
                    brand.letter.length > 1 -> 0.32f
                    else -> 0.44f
                }).sp,
                fontFamily = if (brand.letter == ">_") FontFamily.Monospace else FontFamily.Default,
                maxLines = 1
            )

            else -> Canvas(Modifier.matchParentSize().padding(size * 0.2f)) {
                drawBrandMark(brand)
            }
        }
    }
}
private val serviceIconColors = mapOf(
    "github" to Color(0xFFEDEFF5),
    "gitlab" to Color(0xFFFC6D26),
    "notion" to Color(0xFFEDEFF5),
    "linear" to Color(0xFF5E6AD2),
    "drive" to Color(0xFF4285F4),
    "telegram" to Color(0xFF26A5E4),
    "discord" to Color(0xFF5865F2),
    "whatsapp" to Color(0xFF25D366),
    "matrix" to Color(0xFFEDEFF5),
    "signal" to Color(0xFF3A76F0),
    "slack" to Color(0xFF611F69),
    "gmail" to Color(0xFFEA4335),
    "calendar" to Color(0xFF4285F4),
    "sheets" to Color(0xFF34A853),
    "docs" to Color(0xFF4285F4),
    "tasks" to Color(0xFF4285F4),
    "metaai" to Color(0xFF0082FB),
    "contacts" to Color(0xFF4285F4),
    "outlook" to Color(0xFF0078D4),
    "wabi" to Color(0xFF14B8A6)
)

/**
 * أيقونات تُرسم من vector drawables لا من PathParser: مسارات Simple Icons
 * لـDiscord/WhatsApp تحمل أعلام أقواس مضغوطة يسيء PathParser تحليلها فتُقصّ،
 * بينما aapt يحلّلها صحيحة. Slack علامة hash بألوان العلامة.
 */
@DrawableRes
private fun serviceVectorRes(key: String): Int? = when (key) {
    "discord" -> com.hermes.android.R.drawable.ic_service_discord
    "whatsapp" -> com.hermes.android.R.drawable.ic_service_whatsapp
    "linear" -> com.hermes.android.R.drawable.ic_service_linear
    "slack" -> com.hermes.android.R.drawable.ic_service_slack
    else -> null
}

fun hasServiceIcon(id: String): Boolean = id.lowercase() in serviceIconColors

/** أيقونة خدمة أصلية من assets/service-icons/ بألوانها، داخل بلاطة موحّدة. */
@Composable
fun ServiceIcon(
    id: String,
    displayName: String,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val key = id.lowercase()
    val vectorRes = serviceVectorRes(key)
    // PNG الرسمي أولاً (جهات الاتصال/Outlook)؛ لا تحليل SVG إن وُجد بديل.
    val png = remember(key) {
        if (vectorRes != null) null
        else if (servicePngCache.containsKey(key)) servicePngCache[key]
        else runCatching {
            context.assets.open("service-icons/$key.png").use {
                BitmapFactory.decodeStream(it)?.asImageBitmap()
            }
        }.getOrNull().also { servicePngCache[key] = it }
    }
    val paths = remember(key, png, vectorRes) {
        if (png != null || vectorRes != null) return@remember emptyList()
        servicePathCache[key]?.let { return@remember it }
        runCatching {
            val text = context.assets.open("service-icons/$key.svg").bufferedReader().readText()
            Regex("""<path\b[^>]*>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .findAll(text).mapNotNull { m ->
                    svgAttr(m.value, "d")?.let { d ->
                        val path = PathParser().parsePathString(d).toPath()
                        if (m.value.contains("evenodd", ignoreCase = true)) {
                            path.fillType = PathFillType.EvenOdd
                        }
                        val rawFill = svgAttr(m.value, "fill")?.trim()?.lowercase()
                        val fill = when {
                            rawFill == null || rawFill == "none" ||
                                rawFill == "transparent" -> null
                            rawFill.startsWith("#") && rawFill.length == 4 ->
                                rawFill.drop(1).map { "$it$it" }.joinToString("")
                                    .toLongOrNull(16)?.let { Color(0xFF000000 or it) }
                            else -> rawFill.removePrefix("#").toLongOrNull(16)
                                ?.let { Color(0xFF000000 or it) }
                        }
                        path to fill
                    }
                }.toList()
        }.getOrDefault(emptyList()).also { servicePathCache[key] = it }
    }
    val shape = RoundedCornerShape(size * 0.32f)
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(LogoTile)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), shape),
        contentAlignment = Alignment.Center
    ) {
        if (key == "linear") {
            // مسار Simple Icons لـLinear يُقصّ في PathParser وaapt معاً
            // (ثبت بالمحاكي مرتين)؛ تُرسم العلامة: دائرة وخطوط قطرية مقصوصة بها.
            Canvas(Modifier.matchParentSize().padding(size * 0.20f)) {
                val r = minOf(this.size.width, this.size.height) / 2f
                val c = Offset(this.size.width / 2f, this.size.height / 2f)
                drawCircle(Color(0xFF5E6AD2), radius = r, center = c)
                val circle = Path().apply {
                    addOval(androidx.compose.ui.geometry.Rect(c.x - r, c.y - r, c.x + r, c.y + r))
                }
                clipPath(circle) {
                    for (i in -1..2) {
                        val off = i * r * 0.52f
                        drawLine(
                            LogoTile,
                            Offset(c.x - r + off, c.y + r),
                            Offset(c.x + off, c.y),
                            strokeWidth = r * 0.20f
                        )
                    }
                }
            }
        } else if (png != null) {
            Image(
                bitmap = png,
                contentDescription = null,
                modifier = Modifier.matchParentSize().padding(size * 0.16f),
                contentScale = ContentScale.Fit,
                filterQuality = FilterQuality.High
            )
        } else if (vectorRes != null) {
            Icon(
                painter = painterResource(vectorRes),
                contentDescription = null,
                modifier = Modifier.matchParentSize().padding(size * 0.20f),
                tint = Color.Unspecified
            )
        } else if (paths.isNotEmpty()) {
            Canvas(Modifier.matchParentSize().padding(size * 0.20f)) {
                val s = minOf(this.size.width / 24f, this.size.height / 24f)
                withTransform({ scale(s, s, Offset.Zero) }) {
                    paths.forEach { (path, fill) ->
                        drawPath(path, fill ?: serviceIconColors[key] ?: Color(0xFFEDEFF5))
                    }
                }
            }
        } else {
            Text(
                displayName.take(1).uppercase(),
                color = Color(0xFFEDEFF5),
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.42f).sp
            )
        }
    }
}

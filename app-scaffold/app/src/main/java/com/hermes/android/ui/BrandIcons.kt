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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin
import org.json.JSONObject

/**
 * شعارات المزوّدين بألوان العلامات الرسمية — لا تلوين عشوائي أبداً.
 * بلاطة موحّدة داكنة لكل الشعارات (اتساق بصري)، واللون الرسمي في الرمز نفسه.
 * NVIDIA أخضر #76B900 دائماً: أصلها المربعي المعطوب يُتجاهل، وتُرسم العين
 * كاملة كعلامة متجهية مخصّصة على البلاطة الداكنة — لا قص ولا مربع أخضر صلب.
 * أصول SVG تُرسم بمساراتها وألوانها الأصلية (متعددة المسارات، viewBox كامل،
 * تحجيم Fit بلا قص)، والصور النقطية Fit.
 * أصول رديئة معروفة (صورة شخص/Nous، نص AI/Anthropic، بقعة/z.ai، مربع/NVIDIA)
 * تُتجاهل لصالح علامة مرسومة أو حرف بلون العلامة.
 */
enum class ProviderMark { OPENAI, CLAUDE, GEMINI, XAI, MISTRAL, META, MOONSHOT, NVIDIA, LETTER }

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

private val BAD_ASSET_IDS = setOf("nous-portal", "anthropic", "zai", "z-ai", "nvidia", "fireworks")

fun providerBrand(id: String, displayName: String = ""): ProviderBrand {
    val white = Color(0xFFEDEFF5)
    return when (id) {
        "nous-portal" -> ProviderBrand("Nous", white, ProviderMark.LETTER, "N")
        "openai", "openai-codex", "azure-ai-foundry" ->
            ProviderBrand("OpenAI", white, ProviderMark.OPENAI)
        "anthropic" -> ProviderBrand("Anthropic", Color(0xFFD97757), ProviderMark.CLAUDE)
        "openrouter" -> ProviderBrand("OpenRouter", white, ProviderMark.LETTER, "R")
        "ramp-router" -> ProviderBrand("Ramp", Color(0xFFFFE95C), ProviderMark.LETTER, "R")
        "fireworks" -> ProviderBrand("Fireworks", Color(0xFFB794F6), ProviderMark.LETTER, "F")
        "novita" -> ProviderBrand("Novita", Color(0xFF38BDF8), ProviderMark.LETTER, "N")
        "ai-gateway" -> ProviderBrand("AI Gateway", white, ProviderMark.LETTER, "▲")
        "zai" -> ProviderBrand("z.ai", Color(0xFF6D8DFF), ProviderMark.LETTER, "Z")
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
        "nvidia" -> ProviderBrand("NVIDIA", NvidiaGreen, ProviderMark.NVIDIA)
        "ollama-cloud" -> ProviderBrand("Ollama", white, ProviderMark.LETTER, "O")
        "stepfun" -> ProviderBrand("StepFun", Color(0xFF60A5FA), ProviderMark.LETTER, "S")
        "lm-studio" -> ProviderBrand("LM Studio", Color(0xFFA5B4FC), ProviderMark.LETTER, "LM")
        "custom" -> ProviderBrand("Custom", white, ProviderMark.LETTER, "+")
        else -> {
            val k = (id + " " + displayName).lowercase()
            when {
                k.contains("openai") || k.contains("azure") -> ProviderBrand("OpenAI", white, ProviderMark.OPENAI)
                k.contains("anthropic") || k.contains("claude") -> ProviderBrand("Anthropic", Color(0xFFD97757), ProviderMark.CLAUDE)
                k.contains("gemini") || k.contains("google") -> ProviderBrand("Gemini", Color(0xFF4285F4), ProviderMark.GEMINI)
                k.contains("nvidia") -> ProviderBrand("NVIDIA", NvidiaGreen, ProviderMark.NVIDIA)
                k.contains("xai") || k.contains("grok") -> ProviderBrand("xAI", white, ProviderMark.XAI)
                k.contains("moonshot") || k.contains("kimi") -> ProviderBrand("Moonshot", white, ProviderMark.MOONSHOT)
                k.contains("mistral") -> ProviderBrand("Mistral", Color(0xFFFF8205), ProviderMark.MISTRAL)
                k.contains("meta") || k.contains("llama") -> ProviderBrand("Meta", Color(0xFF0082FB), ProviderMark.META)
                else -> ProviderBrand(
                    displayName.ifBlank { id }, white, ProviderMark.LETTER,
                    (displayName.ifBlank { id }).firstOrNull()?.uppercase() ?: "?"
                )
            }
        }
    }
}

private fun DrawScope.drawBrandMark(brand: ProviderBrand) {
    val r = size.minDimension / 2f
    val c = center
    fun dir(deg: Double) = Offset(cos(Math.toRadians(deg)).toFloat(), sin(Math.toRadians(deg)).toFloat())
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
            drawPath(path, brand.fg, style = Stroke(width = r * 0.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        ProviderMark.CLAUDE -> {
            for (i in 0 until 12) {
                val d = dir((i * 30).toDouble())
                val len = if (i % 2 == 0) 0.95f else 0.68f
                drawLine(brand.fg, c + d * (r * 0.22f), c + d * (r * len), strokeWidth = r * 0.17f, cap = StrokeCap.Round)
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
            drawLine(brand.fg, c + Offset(-r * 0.72f, -r * 0.78f), c + Offset(r * 0.72f, r * 0.78f), strokeWidth = r * 0.34f, cap = StrokeCap.Butt)
            drawLine(brand.fg, c + Offset(r * 0.72f, -r * 0.78f), c + Offset(-r * 0.72f, r * 0.78f), strokeWidth = r * 0.16f, cap = StrokeCap.Butt)
        }
        ProviderMark.MISTRAL -> {
            val colors = listOf(Color(0xFFFFD800), Color(0xFFFFAF00), Color(0xFFFF8205), Color(0xFFFA500F), Color(0xFFE10500))
            val heights = listOf(0.45f, 0.7f, 1f, 0.7f, 0.45f)
            val w = size.width / 5f
            for (i in 0 until 5) {
                val h = size.height * heights[i]
                drawRect(colors[i], topLeft = Offset(i * w + w * 0.06f, size.height - h), size = androidx.compose.ui.geometry.Size(w * 0.88f, h))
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
            drawPath(path, brand.fg, style = Stroke(width = r * 0.22f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        ProviderMark.MOONSHOT -> {
            drawCircle(brand.fg, radius = r * 0.92f, center = c)
            drawCircle(LogoTile, radius = r * 0.78f, center = c + Offset(r * 0.48f, -r * 0.18f))
        }
        ProviderMark.NVIDIA -> {
            // عين NVIDIA كاملة: جفن لوزي مدبّب يساراً + بؤبؤ حلزوني يتصل بالجفن العلوي.
            // مرسومة متجهياً لأن أصل المربع الأخضر يقصّ العين — هنا العلامة كاملة دائماً.
            val stroke = r * 0.17f
            val eye = Path().apply {
                moveTo(c.x - r * 0.95f, c.y + r * 0.02f)
                cubicTo(
                    c.x - r * 0.55f, c.y - r * 0.80f,
                    c.x + r * 0.45f, c.y - r * 0.88f,
                    c.x + r * 0.92f, c.y - r * 0.10f
                )
                cubicTo(
                    c.x + r * 0.55f, c.y + r * 0.72f,
                    c.x - r * 0.45f, c.y + r * 0.82f,
                    c.x - r * 0.95f, c.y + r * 0.02f
                )
                close()
            }
            drawPath(eye, brand.fg, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
            val spiral = Path().apply {
                moveTo(c.x + r * 0.05f, c.y - r * 0.60f)
                cubicTo(
                    c.x + r * 0.52f, c.y - r * 0.50f,
                    c.x + r * 0.60f, c.y + r * 0.18f,
                    c.x + r * 0.18f, c.y + r * 0.38f
                )
                cubicTo(
                    c.x - r * 0.16f, c.y + r * 0.52f,
                    c.x - r * 0.38f, c.y + r * 0.20f,
                    c.x - r * 0.16f, c.y
                )
                cubicTo(
                    c.x - r * 0.02f, c.y - r * 0.12f,
                    c.x + r * 0.14f, c.y - r * 0.04f,
                    c.x + r * 0.10f, c.y + r * 0.10f
                )
            }
            drawPath(spiral, brand.fg, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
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

private fun loadLogo(context: android.content.Context, providerId: String, displayName: String): LogoAsset? {
    val key = providerId.lowercase()
    if (key in BAD_ASSET_IDS) return null
    if (logoCache.containsKey(key)) return logoCache[key]
    val result = runCatching {
        val index = logoIndex ?: run {
            val json = context.assets.open("provider-logos/logos.json").bufferedReader().readText()
            val obj = JSONObject(json)
            val map = mutableMapOf<String, String>()
            obj.keys().forEach { k -> map[k] = obj.getJSONObject(k).getString("file") }
            logoIndex = map
            map
        }
        val slug = displayName.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
        val file = index[key] ?: index[slug] ?: return@runCatching null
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
                Regex("""<svg\b[^>]*>""", RegexOption.IGNORE_CASE).find(text)?.value ?: "", "fill"
            )
            val paths = mutableListOf<LogoPath>()
            Regex("""<path\b[^>]*>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .findAll(text).forEach { m ->
                    val tag = m.value
                    val d = svgAttr(tag, "d") ?: return@forEach
                    val styleFill = Regex("""fill\s*:\s*([^;"}']+)""").find(tag)?.groupValues?.get(1)
                    val fill = svgAttr(tag, "fill") ?: styleFill ?: svgFill
                    val path = PathParser().parsePathString(d).toPath()
                    if (tag.contains("evenodd")) path.fillType = PathFillType.EvenOdd
                    paths.add(LogoPath(path, parseSvgColor(fill)))
                }
            if (paths.isEmpty()) return@runCatching null
            LogoAsset(paths, vbX, vbY, vbW, vbH, null)
        } else {
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@runCatching null
            LogoAsset(emptyList(), 0f, 0f, 24f, 24f, bmp.asImageBitmap())
        }
    }.getOrNull()
    logoCache[key] = result
    return result
}

/** بلاطة شعار المزوّد: الأصل من assets بألوانه الحقيقية، وبديله علامة/حرف بلون العلامة الرسمي. */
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
    // NVIDIA: اللون الرسمي إلزامي حتى لو كان الأصل أحادي اللون.
    val forceColor: Color? = if (providerId.equals("nvidia", true)) NvidiaGreen else null
    val shape = RoundedCornerShape(size * 0.26f)
    Box(
        modifier.size(size).clip(shape).background(LogoTile)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), shape),
        contentAlignment = Alignment.Center
    ) {
        when {
            logo?.bitmap != null -> Image(
                logo.bitmap,
                contentDescription = displayName.ifBlank { providerId },
                modifier = Modifier.matchParentSize().padding(size * 0.12f),
                contentScale = ContentScale.Fit
            )
            logo != null && logo.paths.isNotEmpty() -> Canvas(
                Modifier.matchParentSize().padding(size * 0.16f)
            ) {
                val s = minOf(this.size.width / logo.vbW, this.size.height / logo.vbH)
                val tx = (this.size.width - logo.vbW * s) / 2f - logo.vbX * s
                val ty = (this.size.height - logo.vbH * s) / 2f - logo.vbY * s
                withTransform({ scale(s, s, Offset.Zero); translate(tx, ty) }) {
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
            else -> Canvas(Modifier.matchParentSize().padding(size * 0.2f)) { drawBrandMark(brand) }
        }
    }
}
// ===== app-scaffold/app/src/main/java/com/hermes/android/ui/BrandIcons.kt =====
package com.hermes.android.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import org.json.JSONObject
import kotlin.math.absoluteValue
import kotlin.math.cos
import kotlin.math.sin

/**
 * Provider brand system.
 *
 * Rules:
 *  - Official/recognised brand colour is used as a base; the tile is never
 *    tinted by MaterialTheme or by the current accent.
 *  - NVIDIA uses the official two-colour mark: green #76B900 on rich black.
 *  - Assets may be multicolour; explicit SVG fills are preserved.
 *  - When no asset exists, a drawn mark or a brand-coloured letter is used.
 */
enum class ProviderMark {
    OPENAI, CLAUDE, GEMINI, XAI, MISTRAL, META, MOONSHOT, NVIDIA, LETTER
}

@Immutable
data class ProviderBrand(
    val name: String,
    val bg: Color,
    val fg: Color,
    val mark: ProviderMark,
    val letter: String = ""
)

private val NvidiaGreen = Color(0xFF76B900)
private val NvidiaBlack = Color(0xFF111111)

fun providerBrand(id: String, displayName: String = ""): ProviderBrand {
    val k = (id + " " + displayName).lowercase()
    fun has(vararg s: String) = s.any { k.contains(it) }

    return when {
        // ---------- explicitly corrected brands ----------
        has("nvidia") -> ProviderBrand("NVIDIA", NvidiaBlack, NvidiaGreen, ProviderMark.NVIDIA, "NVIDIA")

        has("azure") -> ProviderBrand("Azure AI", Color(0xFF0078D4), Color.White, ProviderMark.LETTER, "AZ")
        has("openai", "codex") -> ProviderBrand("OpenAI", Color(0xFF10A37F), Color.White, ProviderMark.OPENAI)
        has("anthropic", "claude") -> ProviderBrand("Anthropic", Color(0xFFD97757), Color(0xFFF8F4EC), ProviderMark.CLAUDE)
        has("google", "gemini", "vertex") -> ProviderBrand("Gemini", Color(0xFF1A1A1A), Color(0xFF4285F4), ProviderMark.GEMINI)
        has("xai", "grok") -> ProviderBrand("xAI", Color(0xFF000000), Color.White, ProviderMark.XAI)
        has("mistral", "codestral", "magistral") -> ProviderBrand("Mistral", Color(0xFF141414), Color(0xFFFF8205), ProviderMark.MISTRAL)
        has("meta", "llama") && !has("ollama", "lm-studio", "llama.cpp") ->
            ProviderBrand("Meta", Color(0xFF0064E0), Color.White, ProviderMark.META)
        has("moonshot", "kimi") -> ProviderBrand("Moonshot", Color(0xFF000000), Color.White, ProviderMark.MOONSHOT)

        // ---------- official-ish brand colours for the remaining catalogue ----------
        has("deepseek") -> ProviderBrand("DeepSeek", Color(0xFF4D6BFE), Color.White, ProviderMark.LETTER, "DS")
        has("qwen", "alibaba", "dashscope", "modelstudio") ->
            ProviderBrand("Qwen", Color(0xFF615CED), Color.White, ProviderMark.LETTER, "Q")
        has("zhipu", "glm", "zai", "bigmodel") -> ProviderBrand("Zhipu", Color(0xFF3859FF), Color.White, ProviderMark.LETTER, "Z")
        has("groq") -> ProviderBrand("Groq", Color(0xFFF55036), Color.White, ProviderMark.LETTER, "G")
        has("perplexity", "sonar") -> ProviderBrand("Perplexity", Color(0xFF20808D), Color.White, ProviderMark.LETTER, "P")
        has("cohere") -> ProviderBrand("Cohere", Color(0xFF39594D), Color.White, ProviderMark.LETTER, "C")
        has("ollama") -> ProviderBrand("Ollama", Color(0xFFF7F7F7), Color(0xFF111827), ProviderMark.LETTER, "O")
        has("openrouter") -> ProviderBrand("OpenRouter", Color(0xFF6467F2), Color.White, ProviderMark.LETTER, "R")
        has("together") -> ProviderBrand("Together", Color(0xFF0F6FFF), Color.White, ProviderMark.LETTER, "T")
        has("fireworks") -> ProviderBrand("Fireworks", Color(0xFF6720FF), Color.White, ProviderMark.LETTER, "F")
        has("novita") -> ProviderBrand("Novita", Color(0xFFFF5C00), Color.White, ProviderMark.LETTER, "N")
        has("kilo") -> ProviderBrand("Kilo", Color(0xFFFF6D00), Color.White, ProviderMark.LETTER, "K")
        has("xiaomi", "mimo") -> ProviderBrand("Xiaomi", Color(0xFFFF6900), Color.White, ProviderMark.LETTER, "MI")
        has("tencent") -> ProviderBrand("Tencent", Color(0xFF0052D9), Color.White, ProviderMark.LETTER, "T")
        has("minimax") -> ProviderBrand("MiniMax", Color(0xFFE2167E), Color.White, ProviderMark.LETTER, "MM")
        has("stepfun") -> ProviderBrand("StepFun", Color(0xFF00A3FF), Color.White, ProviderMark.LETTER, "S")
        has("nebius") -> ProviderBrand("Nebius", Color(0xFF0066FF), Color.White, ProviderMark.LETTER, "N")
        has("arcee") -> ProviderBrand("Arcee", Color(0xFF7C3AED), Color.White, ProviderMark.LETTER, "A")
        has("gmi") -> ProviderBrand("GMI", Color(0xFF00B3A4), Color.White, ProviderMark.LETTER, "G")
        has("ramp") -> ProviderBrand("Ramp", Color(0xFF111111), Color(0xFFE4FF1A), ProviderMark.LETTER, "R")
        has("huggingface", "hf") -> ProviderBrand("Hugging Face", Color(0xFFFFD21E), Color(0xFF111111), ProviderMark.LETTER, "HF")
        has("aws", "bedrock") -> ProviderBrand("AWS Bedrock", Color(0xFF232F3E), Color(0xFFFF9900), ProviderMark.LETTER, "AWS")
        has("lmstudio", "lm studio") -> ProviderBrand("LM Studio", Color(0xFF4338CA), Color.White, ProviderMark.LETTER, "LM")
        has("llamacpp", "llama.cpp", "local") -> ProviderBrand("محلي", Color(0xFF1F2937), Color(0xFFA7F3D0), ProviderMark.LETTER, ">_")
        has("custom") -> ProviderBrand("Custom", Color(0xFF3A4157), Color.White, ProviderMark.LETTER, "+")
        has("nous") -> ProviderBrand("Nous Portal", Color(0xFF111111), Color.White, ProviderMark.LETTER, "N")
        has("ai-gateway", "ai gateway") -> ProviderBrand("AI Gateway", Color(0xFF111111), Color.White, ProviderMark.LETTER, "AI")
        has("opencode") -> ProviderBrand("OpenCode", Color(0xFF111111), Color.White, ProviderMark.LETTER, "OC")
        has("commandcode") -> ProviderBrand("CommandCode", Color(0xFF111111), Color.White, ProviderMark.LETTER, "CC")
        has("actual") -> ProviderBrand("Actual", Color(0xFF111111), Color.White, ProviderMark.LETTER, "A")

        else -> {
            val palette = listOf(
                Color(0xFF4F46E5), Color(0xFF0891B2), Color(0xFF7C3AED),
                Color(0xFF059669), Color(0xFFD97706), Color(0xFFE11D48),
                Color(0xFFEA580C), Color(0xFF0284C7)
            )
            val name = displayName.ifBlank { id }
            ProviderBrand(
                name,
                palette[(id.ifBlank { name }).hashCode().absoluteValue % palette.size],
                Color.White,
                ProviderMark.LETTER,
                name.firstOrNull()?.uppercase() ?: "?"
            )
        }
    }
}

private fun DrawScope.drawNvidiaMark(green: Color) {
    val r = size.minDimension / 2f
    val c = center
    // Official NVIDIA eye, simplified but never recoloured.
    val eye = Path().apply {
        moveTo(c.x - r * 0.92f, c.y + r * 0.12f)
        cubicTo(
            c.x - r * 0.62f, c.y - r * 0.62f,
            c.x + r * 0.18f, c.y - r * 0.72f,
            c.x + r * 0.88f, c.y - r * 0.18f
        )
        cubicTo(
            c.x + r * 0.58f, c.y + r * 0.58f,
            c.x - r * 0.18f, c.y + r * 0.64f,
            c.x - r * 0.92f, c.y + r * 0.12f
        )
        close()
    }
    drawPath(eye, green)
    drawCircle(NvidiaBlack, radius = r * 0.30f, center = Offset(c.x - r * 0.10f, c.y + r * 0.02f))
    drawCircle(green, radius = r * 0.14f, center = Offset(c.x - r * 0.10f, c.y + r * 0.02f))
}

private fun DrawScope.drawBrandMark(brand: ProviderBrand) {
    val r = size.minDimension / 2f
    val c = center
    fun dir(deg: Double) = Offset(
        cos(Math.toRadians(deg)).toFloat(),
        sin(Math.toRadians(deg)).toFloat()
    )

    when (brand.mark) {
        ProviderMark.NVIDIA -> drawNvidiaMark(brand.fg)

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
                path, brand.fg,
                style = Stroke(width = r * 0.20f, cap = StrokeCap.Round, join = StrokeJoin.Round)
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
                    listOf(
                        Color(0xFF4285F4), Color(0xFF9B72CB),
                        Color(0xFFD96570), Color(0xFF4285F4)
                    ),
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
                path, brand.fg,
                style = Stroke(width = r * 0.22f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        ProviderMark.MOONSHOT -> {
            drawCircle(brand.fg, radius = r * 0.92f, center = c)
            drawCircle(brand.bg, radius = r * 0.78f, center = c + Offset(r * 0.48f, -r * 0.18f))
        }

        ProviderMark.LETTER -> Unit
    }
}

private data class SvgPaint(val path: Path, val color: Color?)

private data class LogoAsset(
    val viewBox: Float,
    val paths: List<SvgPaint> = emptyList(),
    val bitmap: ImageBitmap? = null
)

private val logoCache = mutableMapOf<String, LogoAsset?>()
private var logoIndex: Map<String, String>? = null

private fun loadLogo(
    context: android.content.Context,
    providerId: String,
    displayName: String
): LogoAsset? {
    val key = providerId.lowercase()
    if (logoCache.containsKey(key)) return logoCache[key]

    val result = runCatching {
        val index = logoIndex ?: run {
            val json = context.assets.open("provider-logos/logos.json")
                .bufferedReader().readText()
            val obj = JSONObject(json)
            val map = mutableMapOf<String, String>()
            obj.keys().forEach { k ->
                map[k] = obj.getJSONObject(k).getString("file")
            }
            logoIndex = map
            map
        }

        val slug = displayName.lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
        val file = index[key]
            ?: index[slug]
            ?: index.entries.firstOrNull { key.contains(it.key) || it.key.contains(key) }?.value
            ?: return@runCatching null

        val bytes = context.assets.open("provider-logos/$file").readBytes()
        if (file.endsWith(".svg", ignoreCase = true)) {
            val text = bytes.decodeToString()
            val viewBox = Regex("""viewBox="([\d.]+) ([\d.]+) ([\d.]+) ([\d.]+)"""")
                .find(text)?.groupValues?.get(3)?.toFloatOrNull() ?: 24f

            val pathTag = Regex("""<path\b[^>]*>""", RegexOption.DOT_MATCHES_ALL)
            val dAttr = Regex("""\bd\s*=\s*"([^"]+)"""")
            val fillAttr = Regex("""\bfill\s*=\s*"([^"]+)"""")
            val styleFill = Regex("""fill\s*:\s*([^;"\s]+)""")

            val paths = pathTag.findAll(text).mapNotNull { match ->
                val tag = match.value
                val d = dAttr.find(tag)?.groupValues?.get(1) ?: return@mapNotNull null
                val rawFill = fillAttr.find(tag)?.groupValues?.get(1)
                    ?: styleFill.find(tag)?.groupValues?.get(1)
                if (rawFill.equals("none", ignoreCase = true)) return@mapNotNull null

                val path = PathParser().parsePathString(d).toPath()
                if (tag.contains("evenodd", ignoreCase = true)) {
                    path.fillType = PathFillType.EvenOdd
                }
                SvgPaint(path, svgColor(rawFill))
            }.toList()

            if (paths.isEmpty()) return@runCatching null
            LogoAsset(viewBox, paths, null)
        } else {
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: return@runCatching null
            LogoAsset(24f, emptyList(), bmp.asImageBitmap())
        }
    }.getOrNull()

    logoCache[key] = result
    return result
}

private fun svgColor(raw: String?): Color? {
    if (raw.isNullOrBlank()) return null
    val v = raw.trim()
    if (v.equals("currentColor", true) || v.equals("inherit", true)) return null
    if (v.equals("none", true)) return null

    if (v.startsWith("#")) {
        val hex = v.removePrefix("#")
        return when (hex.length) {
            3 -> {
                val r = hex[0].digitToIntOrNull(16) ?: return null
                val g = hex[1].digitToIntOrNull(16) ?: return null
                val b = hex[2].digitToIntOrNull(16) ?: return null
                Color(0xFF000000L or (r * 17L shl 16) or (g * 17L shl 8) or (b * 17L))
            }
            6 -> Color(0xFF000000 or (hex.toLongOrNull(16) ?: return null))
            8 -> Color(hex.toLongOrNull(16) ?: return null)
            else -> null
        }
    }

    return when (v.lowercase()) {
        "white" -> Color.White
        "black" -> Color.Black
        else -> null
    }
}

/**
 * Provider logo tile.
 *
 * IMPORTANT:
 *  - NVIDIA is never rendered from the monochrome SVG fallback; it uses the
 *    official green/black mark.
 *  - Bitmaps are not tinted.
 *  - Explicit SVG fills are preserved; `currentColor` falls back to brand.fg.
 */
@Composable
fun ProviderLogo(
    providerId: String,
    displayName: String = "",
    size: Dp = 32.dp,
    modifier: Modifier = Modifier
) {
    val brand = remember(providerId, displayName) {
        providerBrand(providerId, displayName)
    }
    val context = LocalContext.current
    val logo = remember(providerId, displayName) {
        if (brand.mark == ProviderMark.NVIDIA) null
        else loadLogo(context, providerId, displayName)
    }

    val shape = RoundedCornerShape(size * 0.28f)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(brand.bg)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                shape
            ),
        contentAlignment = Alignment.Center
    ) {
        when {
            brand.mark == ProviderMark.NVIDIA -> {
                Canvas(
                    Modifier
                        .fillMaxSize()
                        .padding(size * 0.14f)
                ) {
                    drawNvidiaMark(brand.fg)
                }
            }

            logo?.bitmap != null -> {
                Image(
                    bitmap = logo.bitmap,
                    contentDescription = displayName.ifBlank { providerId },
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }

            logo != null && logo.paths.isNotEmpty() -> {
                Canvas(
                    Modifier
                        .fillMaxSize()
                        .padding(size * 0.16f)
                ) {
                    val scale = this.size.minDimension / logo.viewBox
                    withTransform({
                        scale(scale, scale, Offset.Zero)
                    }) {
                        logo.paths.forEach { paint ->
                            drawPath(paint.path, paint.color ?: brand.fg)
                        }
                    }
                }
            }

            brand.mark == ProviderMark.LETTER -> {
                Text(
                    text = brand.letter,
                    color = brand.fg,
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * if (brand.letter.length > 1) 0.30f else 0.44f).sp,
                    fontFamily = if (brand.letter == ">_") FontFamily.Monospace else FontFamily.Default,
                    maxLines = 1
                )
            }

            else -> {
                Canvas(
                    Modifier
                        .fillMaxSize()
                        .padding(size * 0.20f)
                ) {
                    drawBrandMark(brand)
                }
            }
        }
    }
}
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import org.json.JSONObject
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.absoluteValue
import kotlin.math.cos
import kotlin.math.sin

/**
 * شعارات المزوّدين: علامات مرسومة بالـCanvas لأصحاب العلامات البسيطة
 * (OpenAI، Claude، Gemini، xAI، Mistral، Meta، Moonshot)، وحرف مميز
 * بلون العلامة الرسمي للبقية. كل صف يحمل اسم المزوّد نصياً دائماً.
 */
enum class ProviderMark { OPENAI, CLAUDE, GEMINI, XAI, MISTRAL, META, MOONSHOT, LETTER }

@Immutable
data class ProviderBrand(
    val name: String,
    val bg: Color,
    val fg: Color,
    val mark: ProviderMark,
    val letter: String = ""
)

fun providerBrand(id: String, displayName: String = ""): ProviderBrand {
    val k = (id + " " + displayName).lowercase()
    fun has(vararg s: String) = s.any { k.contains(it) }
    return when {
        has("openai", "azure") -> ProviderBrand("OpenAI", Color(0xFF10A37F), Color.White, ProviderMark.OPENAI)
        has("anthropic", "claude") -> ProviderBrand("Anthropic", Color(0xFFD97757), Color(0xFFF8F4EC), ProviderMark.CLAUDE)
        has("google", "gemini", "vertex") -> ProviderBrand("Gemini", Color(0xFF23263A), Color(0xFF4285F4), ProviderMark.GEMINI)
        has("xai", "grok") -> ProviderBrand("xAI", Color(0xFF0D0D0D), Color.White, ProviderMark.XAI)
        has("mistral", "codestral", "magistral") -> ProviderBrand("Mistral", Color(0xFF141414), Color(0xFFFF8205), ProviderMark.MISTRAL)
        has("meta", "llama") && !has("ollama", "lmstudio", "llamacpp", "llama.cpp") ->
            ProviderBrand("Meta", Color(0xFF0064E0), Color.White, ProviderMark.META)
        has("moonshot", "kimi") -> ProviderBrand("Moonshot", Color(0xFF101014), Color.White, ProviderMark.MOONSHOT)
        has("deepseek") -> ProviderBrand("DeepSeek", Color(0xFF4D6BFE), Color.White, ProviderMark.LETTER, "DS")
        has("qwen", "alibaba", "dashscope", "modelstudio") -> ProviderBrand("Qwen", Color(0xFF615CED), Color.White, ProviderMark.LETTER, "Q")
        has("zhipu", "glm", "bigmodel") -> ProviderBrand("Zhipu", Color(0xFF3859FF), Color.White, ProviderMark.LETTER, "Z")
        has("groq") -> ProviderBrand("Groq", Color(0xFFF55036), Color.White, ProviderMark.LETTER, "G")
        has("perplexity", "sonar") -> ProviderBrand("Perplexity", Color(0xFF20808D), Color.White, ProviderMark.LETTER, "P")
        has("cohere") -> ProviderBrand("Cohere", Color(0xFF39594D), Color.White, ProviderMark.LETTER, "C")
        has("ollama") -> ProviderBrand("Ollama", Color(0xFFF7F7F7), Color(0xFF111827), ProviderMark.LETTER, "O")
        has("openrouter") -> ProviderBrand("OpenRouter", Color(0xFF6467F2), Color.White, ProviderMark.LETTER, "R")
        has("together") -> ProviderBrand("Together", Color(0xFF0F6FFF), Color.White, ProviderMark.LETTER, "T")
        has("fireworks") -> ProviderBrand("Fireworks", Color(0xFF6720FF), Color.White, ProviderMark.LETTER, "F")
        has("lmstudio", "lm studio") -> ProviderBrand("LM Studio", Color(0xFF4338CA), Color.White, ProviderMark.LETTER, "LM")
        has("llamacpp", "llama.cpp", "local") -> ProviderBrand("محلي", Color(0xFF1F2937), Color(0xFFA7F3D0), ProviderMark.LETTER, ">_")
        has("custom") -> ProviderBrand("Custom", Color(0xFF3A4157), Color.White, ProviderMark.LETTER, "+")
        else -> {
            val palette = listOf(
                Color(0xFF4F46E5), Color(0xFF0891B2), Color(0xFF7C3AED), Color(0xFF059669),
                Color(0xFFD97706), Color(0xFFE11D48), Color(0xFFEA580C), Color(0xFF0284C7)
            )
            val name = displayName.ifBlank { id }
            ProviderBrand(
                name,
                palette[(id.ifBlank { name }).hashCode().absoluteValue % palette.size],
                Color.White, ProviderMark.LETTER,
                name.firstOrNull()?.uppercase() ?: "?"
            )
        }
    }
}

private fun DrawScope.drawBrandMark(brand: ProviderBrand) {
    val r = size.minDimension / 2f
    val c = center
    fun dir(deg: Double) = Offset(cos(Math.toRadians(deg)).toFloat(), sin(Math.toRadians(deg)).toFloat())
    when (brand.mark) {
        ProviderMark.OPENAI -> {
            // عقدة سداسية: ستة أضلاع مع أشعة داخلية — صورة علامة OpenAI المبسّطة.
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
            // نجمة شعاعية بأطوال متبادلة — علامة Claude.
            for (i in 0 until 12) {
                val d = dir((i * 30).toDouble())
                val len = if (i % 2 == 0) 0.95f else 0.68f
                drawLine(brand.fg, c + d * (r * 0.22f), c + d * (r * len), strokeWidth = r * 0.17f, cap = StrokeCap.Round)
            }
        }
        ProviderMark.GEMINI -> {
            // نجمة رباعية بتدرّج Gemini الرسمي.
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
            // لانهاية Meta.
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
            drawCircle(brand.bg, radius = r * 0.78f, center = c + Offset(r * 0.48f, -r * 0.18f))
        }
        ProviderMark.LETTER -> Unit
    }
}

private data class LogoAsset(val file: String, val svgPath: Path?, val viewBox: Float, val bitmap: androidx.compose.ui.graphics.ImageBitmap?)

private val logoCache = mutableMapOf<String, LogoAsset?>()
private var logoIndex: Map<String, String>? = null

private fun loadLogo(context: android.content.Context, providerId: String, displayName: String): LogoAsset? {
    val key = providerId.lowercase()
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
        val file = index[key] ?: index[slug]
            ?: index.entries.firstOrNull { key.contains(it.key) || it.key.contains(key) }?.value
            ?: return@runCatching null
        val bytes = context.assets.open("provider-logos/$file").readBytes()
        if (file.endsWith(".svg")) {
            val text = bytes.decodeToString()
            val d = Regex("""<path[^>]*\bd="([^"]+)"""").find(text)?.groupValues?.get(1)
                ?: return@runCatching null
            val vb = Regex("""viewBox="([\d.]+) ([\d.]+) ([\d.]+) ([\d.]+)"""").find(text)
            val size = vb?.groupValues?.get(3)?.toFloatOrNull() ?: 24f
            val path = PathParser().parsePathString(d).toPath()
            if (text.contains("evenodd")) path.fillType = PathFillType.EvenOdd
            LogoAsset(file, path, size, null)
        } else {
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@runCatching null
            LogoAsset(file, null, 24f, bmp.asImageBitmap())
        }
    }.getOrNull()
    logoCache[key] = result
    return result
}

/** بلاطة شعار المزوّد: الشعار الأصلي من assets/provider-logos (logos.json)،
 *  وبديله علامة مرسومة أو حرف بلون العلامة عند غياب الملف. */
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
    val shape = RoundedCornerShape(size * 0.28f)
    Box(
        modifier.size(size).clip(shape).background(brand.bg)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), shape),
        contentAlignment = Alignment.Center
    ) {
        when {
            logo?.bitmap != null -> Image(
                logo.bitmap, contentDescription = displayName.ifBlank { providerId },
                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
            )
            logo?.svgPath != null -> Canvas(Modifier.fillMaxSize().padding(size * 0.18f)) {
                val scale = this.size.minDimension / logo.viewBox
                withTransform({ scale(scale, scale, Offset.Zero) }) {
                    drawPath(logo.svgPath, brand.fg)
                }
            }
            brand.mark == ProviderMark.LETTER -> Text(
                brand.letter,
                color = brand.fg,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * if (brand.letter.length > 1) 0.32f else 0.44f).sp,
                fontFamily = if (brand.letter == ">_") FontFamily.Monospace else FontFamily.Default,
                maxLines = 1
            )
            else -> Canvas(Modifier.fillMaxSize().padding(size * 0.2f)) { drawBrandMark(brand) }
        }
    }
}

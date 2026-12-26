package com.hermes.android.ui

import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

enum class Destination(val label: String, val glyph: String) {
    HERMES("Hermes", "◉"),
    TERMINAL("Terminal", ">_"),
    PREVIEW("معاينة", "◎"),
    TASKS("مهام", "☰"),
    MORE("المزيد", "⋯"),
    SKILLS("Skills وذاكرة", "✦"),
    GATEWAYS("بوابات", "⇄"),
    SETTINGS("إعدادات", "⚙")
}

/** شاشة Hermes: حالة الطبقات، إجراءات سريعة، نموذج وأدوات، ومحادثة. */
@Composable
fun HermesScreen(state: HermesUiState, go: (Destination) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(HermesSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(HermesSpacing.section)
    ) {
        ScreenTitle("Hermes", "وكيلك داخل Ubuntu على هاتفك — Gateway وAPI حقيقيون، وكل شيء من الواجهة.")

        SectionCard("حالة النظام", "Ubuntu معزول عبر PRoot، وHermes داخله، والخدمة تحرسهما.") {
            StatusLine("Ubuntu 24.04 ARM64", state.ubuntuState)
            StatusLine("Hermes Agent", state.hermesState)
            StatusLine("Gateway + Cron + API", state.gatewayState)
            StatusLine("خدمة الخلفية", state.serviceState)
            AnimatedVisibility(state.gatewayState == RunState.STARTING) {
                LoadingRow("جارٍ إقلاع Gateway…")
            }
            AnimatedVisibility(state.ubuntuState == RunState.NOT_INSTALLED) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "لم يُثبَّت Ubuntu بعد. أول تشغيل سينزّل rootfs رسمياً ويتحقق من بصمته ثم يثبّت Hermes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LinearProgressIndicator(
                        progress = { state.installProgress },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (state.installLog.isNotEmpty()) {
                        Text(state.installLog, style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryAction(
                            if (state.installing) "جارٍ التثبيت…" else "بدء التثبيت",
                            Modifier.weight(1f)
                        ) { state.startInstall() }
                        OutlinedButton(onClick = { go(Destination.SETTINGS) }) {
                            Text("الأذونات")
                        }
                    }
                }
            }
        }

        Text("إجراءات سريعة", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(HermesSpacing.md)) {
            QuickAction(
                "▶", if (state.gatewayState == RunState.RUNNING) "إيقاف Gateway" else "تشغيل Gateway",
                "مراسلة + Cron + API", Modifier.weight(1f)
            ) { state.toggleGateway() }
            QuickAction("N", "مشروع Next.js جديد", "إنشاء وتشغيل على :3000", Modifier.weight(1f)) {
                state.startNextJs()
                go(Destination.PREVIEW)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(HermesSpacing.md)) {
            QuickAction("⧉", "نسخ احتياطي", "تصدير ~/.hermes", Modifier.weight(1f)) {
                state.backup()
            }
            QuickAction("✓", "فحص صحي", "hermes doctor", Modifier.weight(1f)) {
                state.healthCheck()
            }
        }

        ChatCard(state)
        ModelAndToolsCard(state)
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun StatusLine(name: String, runState: RunState) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        StatusDot(runState)
        Spacer(Modifier.width(10.dp))
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        StatusChip(runState)
    }
}

@Composable
private fun ChatCard(state: HermesUiState) {
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) listState.animateScrollToItem(state.messages.size - 1)
    }
    SectionCard("المحادثة", "متصلة بـHermes API على 127.0.0.1:8642 مع بث الردود.") {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("شغّل مشروع Next.js", "لخّص ملفاتي", "جدول موجزاً صباحياً", "ابحث في الويب")) { s ->
                FilterChip(
                    selected = false,
                    onClick = { input = s },
                    label = { Text(s) }
                )
            }
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 320.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(state.messages) { msg -> MessageBubble(msg) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("اكتب لـ Hermes…") },
                shape = RoundedCornerShape(16.dp),
                maxLines = 4
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    val text = input.trim()
                    if (text.isNotEmpty()) {
                        state.sendChat(text)
                        input = ""
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.height(56.dp)
            ) { Text("إرسال") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { state.banner = "الصوت يحتاج جسر ميكروفون أندرويد — مرحلة لاحقة." }) {
                Text("🎙 صوت")
            }
            OutlinedButton(onClick = { state.banner = "إرفاق ملفات/صور يُربط بمجلد مشاريع Ubuntu." }) {
                Text("إرفاق")
            }
            TextButton(onClick = { state.messages.clear() }) { Text("جلسة جديدة") }
        }
    }
}

@Composable
private fun MessageBubble(msg: ChatMessage) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (msg.fromUser) Arrangement.End else Arrangement.Start
    ) {
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (msg.fromUser) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant
            ),
            modifier = Modifier.fillMaxWidth(0.88f)
        ) {
            Text(
                msg.text,
                Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodyLarge,
                color = if (msg.fromUser) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ModelAndToolsCard(state: HermesUiState) {
    SectionCard("النموذج والأدوات", "المزوّد والمفاتيح تُحفظ بأمان، والأدوات تُفعَّل لكل منصة.") {
        Text("المزوّد — 41 خياراً أصيلاً من Hermes + Custom", style = MaterialTheme.typography.labelLarge)
        ChipRow(
            listOf(
                "Nous Portal", "OpenAI Codex", "Anthropic", "OpenRouter", "Ramp Router",
                "Fireworks AI", "NovitaAI", "AI Gateway", "z.ai / GLM", "Kimi / Moonshot",
                "Kimi / Moonshot (China)", "Arcee AI", "GMI Cloud", "Nebius Token Factory",
                "Actual Computer", "MiniMax", "MiniMax China", "xAI (Grok)",
                "xAI Grok OAuth", "Qwen Cloud", "Alibaba Coding Plan", "Alibaba Token Plan",
                "Kilo Code", "Xiaomi MiMo", "Tencent TokenHub", "Tencent TokenPlan",
                "OpenCode Zen", "CommandCode", "OpenCode Go", "DeepSeek", "Hugging Face",
                "Google Gemini", "Google Vertex AI", "OpenAI API", "Azure AI Foundry",
                "AWS Bedrock", "NVIDIA Build", "Ollama Cloud", "MiniMax OAuth",
                "StepFun", "LM Studio", "Custom"
            ),
            state.provider
        ) { state.updateProvider(it) }
        OutlinedTextField(
            value = state.modelName,
            onValueChange = { state.updateModel(it) },
            label = { Text("النموذج") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(HermesRadius.md),
            singleLine = true
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                state.banner = "مفتاح API والنموذج من القائمة الجانبية ← إعدادات Hermes ← المزوّدون والنماذج."
            }) { Text("مفتاح API") }
            OutlinedButton(onClick = {
                state.banner = "النموذج الاحتياطي يُضبط في ~/.hermes/config.yaml (fallback)."
            }) { Text("نموذج احتياطي") }
        }
        Text("الأدوات المفعّلة", style = MaterialTheme.typography.labelLarge)
        state.toolToggles.forEachIndexed { index, (name, on) ->
            ToggleRow(name, null, on) { checked ->
                state.toolToggles[index] = name to checked
            }
        }
        Text(
            "Docker وcomputer-use غير متاحين محلياً بدون Root؛ SSH/Modal/Daytona خيارات بعيدة.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Terminal حقيقي: bash داخل Ubuntu عبر PRoot (PTY عبر script إن توفر). */
@Composable
fun TerminalScreen(state: HermesUiState) {
    var command by remember { mutableStateOf("") }
    LaunchedEffect(state.terminalSession) { state.terminalEnsure() }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(HermesSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenTitle("Terminal", "bash وhermes داخل Ubuntu. الجلسة تعيش خارج الواجهة.")
        ChipRow(
            listOf("جلسة 1", "جلسة 2", "Hermes TUI"),
            if (state.terminalSession == 3) "Hermes TUI" else "جلسة ${state.terminalSession}"
        ) { label ->
            state.terminalSession = when (label) {
                "Hermes TUI" -> 3
                else -> label.filter { it.isDigit() }.toIntOrNull() ?: 1
            }
        }
        val lines = state.terminalLines
        val scroll = rememberScrollState()
        LaunchedEffect(lines.size, lines.lastOrNull()) {
            scroll.animateScrollTo(scroll.maxValue)
        }
        Box(
            Modifier.fillMaxWidth().heightIn(min = 300.dp, max = 420.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0B0D14))
                .padding(14.dp)
        ) {
            Column(
                Modifier.verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (lines.isEmpty()) {
                    Text(
                        "جارٍ بدء bash داخل Ubuntu…",
                        color = Color(0xFFD6E4FF),
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                lines.forEach { line ->
                    Text(
                        line.ifEmpty { " " },
                        color = Color(0xFFD6E4FF),
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("Esc", "Tab", "Ctrl+C", "Ctrl+B", "↑", "↓", "|", "~", "/")) { key ->
                FilterChip(
                    selected = false,
                    onClick = { state.terminalKey(key) },
                    label = { Text(key, fontFamily = FontFamily.Monospace) }
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = command,
                onValueChange = { command = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("أمر bash… مثال: hermes --version") },
                shape = RoundedCornerShape(HermesRadius.md),
                singleLine = true
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    val cmd = command.trim()
                    if (cmd.isNotEmpty()) {
                        state.terminalSend(cmd)
                        command = ""
                    }
                },
                shape = RoundedCornerShape(HermesRadius.md),
                modifier = Modifier.height(56.dp)
            ) { Text("تنفيذ") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { state.terminalClear() }) { Text("مسح") }
            OutlinedButton(onClick = { state.terminalSend("hermes --tui") }) {
                Text("Hermes TUI")
            }
            OutlinedButton(onClick = { state.terminalEnsure() }) { Text("إعادة بدء الجلسة") }
        }
    }
}

/** معاينة localhost بمنافذ جاهزة ويدوية، WebView بلا جسر JS. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PreviewScreen(state: HermesUiState) {
    Column(
        Modifier.fillMaxSize().padding(HermesSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenTitle("معاينة localhost", "مشاريعك داخل Ubuntu — Next.js على 3000، Vite على 5173.")
        ChipRow(listOf("3000", "5173", "8080", "8000", "8642"), state.previewPort) {
            state.previewPort = it
            state.previewOpen = false
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = state.previewPort,
                onValueChange = { state.previewPort = it.filter { c -> c.isDigit() }.take(5) },
                label = { Text("المنفذ") },
                modifier = Modifier.width(130.dp),
                shape = RoundedCornerShape(HermesRadius.md),
                singleLine = true
            )
            Spacer(Modifier.width(8.dp))
            PrimaryAction(if (state.previewOpen) "إعادة تحميل" else "فتح المعاينة", Modifier.weight(1f)) {
                if (state.previewOpen) state.previewReloads++ else state.previewOpen = true
            }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = { state.previewOpen = false }) { Text("إغلاق") }
        }
        Text(
            "http://127.0.0.1:${state.previewPort}/",
            fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!state.previewOpen) {
            SectionCard("لا معاينة مفتوحة") {
                EmptyState(
                    "◎", "شغّل مشروعك ثم افتح المعاينة",
                    "زر «مشروع Next.js جديد» في حالة النظام، أو اطلب من Hermes في المحادثة تشغيل مشروعك.",
                    "فتح على ${state.previewPort}"
                ) { state.previewOpen = true }
            }
        } else {
            val url = "http://127.0.0.1:${state.previewPort}/"
            AndroidView(
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        webViewClient = WebViewClient()
                        loadUrl(url)
                    }
                },
                update = { webView ->
                    // إعادة التحميل عند تغيّر المنفذ أو ضغط زر إعادة التحميل.
                    val target = "$url#${state.previewReloads}"
                    if (webView.tag != target) {
                        webView.tag = target
                        webView.loadUrl(url)
                    }
                }
            )
        }
    }
}

package com.hermes.android.ui

import android.util.Log
import androidx.compose.ui.graphics.asImageBitmap

/**
 * مسار تحقق تجريبي بدون مفتاح API:
 * يزرع محادثة فيها تفكير داخل الدور (فوق الرد)، ورسالة لاحقة تثبت بقاء التفكير
 * قابلاً للطي. يُستدعى من شاشة التطوير/الاختبار فقط.
 */
object DebugVerification {
    fun seedThinkingInTurn(state: HermesUiState) {
        val now = System.currentTimeMillis()
        state.messages.clear()
        state.markDebugSeeded()

        state.messages.add(
            ChatMessage(
                id = now + 1,
                fromUser = true,
                text = "اشرح لي خطة الاختبار",
                done = true,
                at = now
            )
        )
        state.messages.add(
            ChatMessage(
                id = now + 2,
                fromUser = false,
                text = "هذه استجابة تجريبية مع تفكير محفوظ فوق الرد.",
                done = true,
                at = now + 1_000,
                thinkingMs = 2_400,
                steps = mutableListOf(
                    ChatActivityStep(
                        id = "seed-r1",
                        kind = ChatActivityStep.Kind.REASONING,
                        title = "التفكير",
                        detail = "أفحص الطلب ثم أقسم الخطة إلى خطوات قابلة للتحقق.",
                        running = false
                    ),
                    ChatActivityStep(
                        id = "seed-t1",
                        kind = ChatActivityStep.Kind.TOOL,
                        title = "read_file",
                        detail = "path=README.md",
                        result = "تمت القراءة",
                        running = false
                    ),
                    ChatActivityStep(
                        id = "seed-r2",
                        kind = ChatActivityStep.Kind.REASONING,
                        title = "التفكير",
                        detail = "النتيجة كافية لصياغة الرد النهائي.",
                        running = false
                    )
                )
            )
        )
        state.messages.add(
            ChatMessage(
                id = now + 3,
                fromUser = true,
                text = "تابع",
                done = true,
                at = now + 2_000
            )
        )
        state.messages.add(
            ChatMessage(
                id = now + 4,
                fromUser = false,
                text = "تفكير الرسالة السابقة بقي ظاهراً وقابلاً للطي بعد الرسالة اللاحقة.",
                done = true,
                at = now + 3_000,
                thinkingMs = 900,
                steps = mutableListOf(
                    ChatActivityStep(
                        id = "seed-r3",
                        kind = ChatActivityStep.Kind.REASONING,
                        title = "التفكير",
                        detail = "أتحقق من بقاء الخطوات بعد رسالة لاحقة.",
                        running = false
                    )
                )
            )
        )
        state.banner = "حالة تجريبية: تفكير داخل الدور + نموذج بلا مفتاح"
    }

    fun seedStreamingInTurn(state: HermesUiState) {
        val now = System.currentTimeMillis()
        state.messages.clear()
        state.markDebugSeeded()
        state.chatBusy = true

        state.messages.add(
            ChatMessage(
                id = now + 1,
                fromUser = true,
                text = "اشرح لي خطة الاختبار",
                done = true,
                at = now
            )
        )
        state.messages.add(
            ChatMessage(
                id = now + 2,
                fromUser = false,
                text = "هذه استجابة تجريبية قيد البث: الجزء الأول من الرد…",
                done = false,
                at = now + 1_000,
                thinkingMs = 1_200,
                steps = mutableListOf(
                    ChatActivityStep(
                        id = "seed-stream-r1",
                        kind = ChatActivityStep.Kind.REASONING,
                        title = "التفكير",
                        detail = "أفحص الطلب ثم أبدأ البث التدريجي.",
                        running = false
                    ),
                    ChatActivityStep(
                        id = "seed-stream-t1",
                        kind = ChatActivityStep.Kind.TOOL,
                        title = "read_file",
                        detail = "path=README.md",
                        result = "تمت القراءة",
                        running = false
                    ),
                    ChatActivityStep(
                        id = "seed-stream-r2",
                        kind = ChatActivityStep.Kind.REASONING,
                        title = "التفكير",
                        detail = "أجهز الرد النهائي وأبثه الآن…",
                        running = true
                    )
                )
            )
        )
        state.banner = "حالة تجريبية: رد قيد البث + تفكير داخل الدور (بدون مفتاح)"
    }

    /** يزرع دوراً واحداً فيه كل فئات الأدوات للتحقق البصري من الأيقونة + العنوان العربي. */
    fun seedToolsInTurn(state: HermesUiState) {
        val now = System.currentTimeMillis()
        state.messages.clear()
        state.markDebugSeeded()
        state.chatBusy = false
        fun tool(id: String, title: String, detail: String, result: String) = ChatActivityStep(
            id = id, kind = ChatActivityStep.Kind.TOOL, title = title,
            detail = detail, result = result, running = false
        )
        state.messages.add(
            ChatMessage(id = now + 1, fromUser = true, text = "نفّذ مهام المشروع", done = true, at = now)
        )
        state.messages.add(
            ChatMessage(
                id = now + 2, fromUser = false,
                text = "اكتملت كل الأدوات التجريبية.",
                done = true, at = now + 1_000, thinkingMs = 1_800,
                steps = mutableListOf(
                    ChatActivityStep(
                        id = "seed-tools-r1", kind = ChatActivityStep.Kind.REASONING,
                        title = "التفكير", detail = "أستخدم كل فئات الأدوات للتحقق البصري.", running = false
                    ),
                    tool("seed-tools-t1", "read_file", "path=README.md", "تمت القراءة"),
                    tool("seed-tools-t2", "write_file", "path=notes.md", "تمت الكتابة"),
                    tool("seed-tools-t3", "edit_file", "path=Main.kt", "تم التعديل"),
                    tool("seed-tools-t4", "terminal", "ls -la", "اكتمل الأمر"),
                    tool("seed-tools-t5", "web_search", "Hermes Agent", "وجدت نتائج"),
                    tool("seed-tools-t6", "git", "status", "لا تغييرات"),
                    tool("seed-tools-t7", "cron", "daily 09:00", "تمت الجدولة")
                )
            )
        )
        state.banner = "حالة تجريبية: أيقونات وعناوين كل الأدوات (بدون مفتاح)"
    }

    fun seedModelsForProvider(selectedModel: String): List<String> {
        val base = listOf(
            "thinkingmachines/inkling-2-mini",
            "meta/llama-3.1-405b-instruct",
            "nvidia/llama-3.1-nemotron-70b-instruct",
            "mistralai/mixtral-8x22b-instruct-v0.1",
            "google/gemma-2-27b-it"
        )
        return (listOf(selectedModel).filter { it.isNotBlank() } + base).distinct()
    }

    fun seedModelDiscoveryBanner(state: HermesUiState) {
        state.banner = "اكتشاف النماذج التجريبي: 41 مزوّداً + Custom (بدون مفتاح)"
    }

    fun verifySessionArchiveRestore(state: HermesUiState) {
        val ctx = state.debugAppContext()
        val now = System.currentTimeMillis()
        val seed = listOf(
            ChatMessage(id = now + 1, fromUser = true, text = "تحقق من استعادة الجلسة", done = true, at = now),
            ChatMessage(
                id = now + 2, fromUser = false,
                text = "رد مستعاد مع تفكير وخطوات محفوظة.",
                done = true, at = now + 1_000, thinkingMs = 1_234,
                steps = listOf(
                    ChatActivityStep("verify-r1", ChatActivityStep.Kind.REASONING, "التفكير",
                        detail = "أرشف الجلسة ثم أستعيدها للتحقق.", running = false),
                    ChatActivityStep("verify-t1", ChatActivityStep.Kind.TOOL, "read_file",
                        detail = "path=README.md", result = "تمت القراءة", running = false),
                    ChatActivityStep("verify-s1", ChatActivityStep.Kind.STATUS, "اكتمل التحقق",
                        detail = "", result = "", running = false)
                )
            )
        )
        state.messages.clear()
        state.markDebugSeeded()
        state.messages.addAll(seed)
        ChatSessions.archive(ctx, seed)
        Log.i("HermesSessionVerify", "SESSION_VERIFY_WRITE_OK")
        val id = ChatSessions.currentId(ctx)
        state.messages.clear()
        val restored = ChatSessions.restore(ctx, state, id)
        val a = state.messages.lastOrNull()
        val ok = restored && a != null && a.text == seed[1].text &&
            a.thinkingMs == 1_234L && a.steps == seed[1].steps
        if (ok) Log.i("HermesSessionVerify", "SESSION_VERIFY_READBACK_OK")
        else Log.e("HermesSessionVerify", "SESSION_VERIFY_READBACK_FAIL restored=$restored think=${a?.thinkingMs} steps=${a?.steps?.size}")
        state.banner = if (ok) "حالة تجريبية: استعادة الجلسة مع التفكير والخطوات"
            else "حالة تجريبية: فشل التحقق من استعادة الجلسة"
    }

    fun seedMemorySaved(state: HermesUiState) {
        state.verifyMemoryPersistence(
            mem = "ملاحظة تجريبية: الوكيل يتذكر سياق المشروع.",
            usr = "تفضيل تجريبي: العربية، إجابات مختصرة.")
    }

    /** روابط مزروعة: مربوط/غير مربوط/خطأ/غير متاح — للتحقق البصري فقط. */
    fun seedLinks(state: HermesUiState) {
        state.applySeededLinks(
            mapOf(
                "github" to LinkConnectionState(
                    LinkStatus.CONNECTED,
                    account = "demo-user",
                    mcpEnabled = true,
                    mcpInstallStatus = McpInstallStatus.READY,
                    mcpInstallDetail = "مثبّت وجاهز"
                ),
                "gitlab" to LinkConnectionState(LinkStatus.DISCONNECTED),
                "notion" to LinkConnectionState(
                    LinkStatus.ERROR,
                    detail = "رمز الوصول غير صالح أو منتهي الصلاحية",
                    mcpEnabled = true,
                    mcpInstallStatus = McpInstallStatus.READY
                ),
                "slack" to LinkConnectionState(LinkStatus.DISCONNECTED),
                "linear" to LinkConnectionState(
                    LinkStatus.CONNECTED, account = "demo-user"
                ),
                "gmail" to LinkConnectionState(LinkStatus.CONNECTED, account = "demo@gmail.com"),
                "calendar" to LinkConnectionState(LinkStatus.DISCONNECTED),
                "drive" to LinkConnectionState(LinkStatus.DISCONNECTED),
                "metaai" to LinkConnectionState(LinkStatus.UNAVAILABLE)
            )
        )
    }

    /**
     * محادثة طويلة مزروعة (20 دوراً + ذيل) لاختبار التمرير صعوداً ونزولاً:
     * الذيل فيه بحث ويب مكتمل (علامة خضراء)، أمر طرفية جارٍ، وتفكير مفتوح.
     */
    fun seedLongConversation(state: HermesUiState) {
        val now = System.currentTimeMillis()
        state.messages.clear()
        state.markDebugSeeded()
        state.chatBusy = true
        var seq = 0L
        fun nextId() = now + (++seq)
        for (turn in 1..20) {
            state.messages.add(
                ChatMessage(
                    id = nextId(), fromUser = true,
                    text = "سؤال الدور $turn: لخّص تقدم المشروع واذكر الخطوة التالية بالتفصيل.",
                    done = true, at = now + turn * 2_000L
                )
            )
            state.messages.add(
                ChatMessage(
                    id = nextId(), fromUser = false,
                    text = "رد الدور $turn: أنجزنا جزءاً من الخطة، وراجعنا الملفات، " +
                        "والخطوة التالية هي التحقق على المحاكي ثم توثيق النتيجة. " +
                        "هذا نص طويل نسبياً حتى تمتلئ الشاشة ويصبح التمرير حقيقياً " +
                        "في المحادثة الطويلة المزروعة للاختبار.",
                    done = true, at = now + turn * 2_000L + 1_000L,
                    thinkingMs = 1_500L,
                    steps = listOf(
                        ChatActivityStep(
                            id = "long-r$turn", kind = ChatActivityStep.Kind.REASONING,
                            title = "التفكير",
                            detail = "أراجع سياق الدور $turn ثم أصوغ الرد.",
                            running = false
                        ),
                        ChatActivityStep(
                            id = "long-t$turn", kind = ChatActivityStep.Kind.TOOL,
                            title = "read_file", detail = "path=PLAN.md",
                            result = "تمت القراءة", running = false
                        )
                    )
                )
            )
        }
        state.messages.add(
            ChatMessage(
                id = nextId(), fromUser = true,
                text = "ابحث في الويب ثم شغّل الاختبار واعرض النتيجة هنا في ذيل المحادثة الطويلة.",
                done = true, at = now + 100_000L
            )
        )
        state.messages.add(
            ChatMessage(
                id = nextId(), fromUser = false,
                text = "ذيل المحادثة الطويلة: اكتمل بحث الويب، وأمر الطرفية ما يزال يعمل، والتفكير مفتوح للتحقق من التمرير.",
                done = false, at = now + 101_000L, thinkingMs = 2_000L,
                steps = listOf(
                    ChatActivityStep(
                        id = "long-tail-r1", kind = ChatActivityStep.Kind.REASONING,
                        title = "التفكير",
                        detail = "تفكير مفتوح في ذيل المحادثة الطويلة: أتحقق أن الصعود ثم النزول لا يخفي الشات.",
                        running = false
                    ),
                    ChatActivityStep(
                        id = "long-tail-web", kind = ChatActivityStep.Kind.TOOL,
                        title = "web_search", detail = "Hermes Agent links MCP",
                        result = "وجدت نتائج موثقة", running = false
                    ),
                    ChatActivityStep(
                        id = "long-tail-r2", kind = ChatActivityStep.Kind.REASONING,
                        title = "التفكير",
                        detail = "اكتمل بحث الويب بعلامة خضراء؛ أشغّل الاختبار الآن وأنتظر نتيجته.",
                        running = false
                    ),
                    ChatActivityStep(
                        id = "long-tail-term", kind = ChatActivityStep.Kind.TOOL,
                        title = "terminal", detail = "./run-tests.sh",
                        result = "", running = true
                    )
                )
            )
        )
        state.banner = "حالة تجريبية: محادثة طويلة مزروعة (20 دوراً + ذيل)"
    }

    fun seedAttachments(state: HermesUiState) {
        state.markDebugSeeded()
        val bmp = android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888)
        val cv = android.graphics.Canvas(bmp)
        val grad = android.graphics.LinearGradient(0f, 0f, 96f, 96f,
            android.graphics.Color.rgb(124, 124, 240), android.graphics.Color.rgb(52, 211, 153),
            android.graphics.Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, 96f, 96f, android.graphics.Paint().apply { shader = grad })
        cv.drawCircle(68f, 30f, 14f, android.graphics.Paint().apply { color = android.graphics.Color.WHITE })
        state.pendingAttachments.clear()
        state.pendingAttachments.add(
            PendingAttachment("seed-img", android.net.Uri.EMPTY, "صورة-تجريبية.png", 48213, "image/png", true,
                bmp.asImageBitmap())
        )
        state.pendingAttachments.add(
            PendingAttachment("seed-file", android.net.Uri.EMPTY, "تقرير-المشروع.pdf", 153600, "application/pdf", false)
        )
        state.banner = "حالة تجريبية: معاينة مرفقات مزروعة للتحقق البصري"
    }
}

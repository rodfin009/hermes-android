package com.hermes.android.ui

import android.util.Log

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
}
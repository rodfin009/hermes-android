# سجل الميزات

## متطلب واجهة (طلب المستخدم 2026-12-25)
- واجهة سلسة وتفاعلية للغاية، مطابقة لميزات Hermes، مريحة بالاستخدام،
  مع خيارات وأزرار واضحة لكل ميزة بدل الاعتماد على أوامر نصية فقط.
- لغة البناء: Kotlin + Jetpack Compose (واجهة أندرويد أصلية)،
  Bash لسكربتات Ubuntu، Python هو Hermes نفسه داخل Ubuntu،
  وxterm.js لشاشة Terminal.

## الأساس (من الخطة — الحالة الفعلية)
- [ ] Ubuntu معزول عبر PRoot + apt كامل *(موصول بالكود عبر `RootfsInstaller`/`ProotRunner`؛ لم يُثبت حياً على REDMI Note 15 في هذه الحزمة)*
- [ ] Hermes Agent كامل كواجهة رئيسية *(الواجهة مربوطة بـ`HermesApiClient` و`ProotRunner`؛ يحتاج تحققاً حياً كاملاً)*
- [ ] Terminal حقيقي داخل Ubuntu *(شاشة `TerminalScreen` موصولة بـ`TerminalManager`؛ يحتاج تحققاً حياً)*
- [ ] تشغيل Next.js وعرض localhost داخل التطبيق *(أزرار `toggleProcess` و`PreviewScreen` موجودة؛ يحتاج اختبار ARM64/PRoot حي)*
- [ ] خدمة خلفية دائمة + إشعارات مهام + إعادة تشغيل عند الإقلاع *(مفاتيح الإعدادات موصولة بـ`HermesForegroundService` و`Prefs`؛ يحتاج اختبار قتل OEM وإعادة إقلاع حقيقية)*

## الواجهة والتكامل الفعلي بالكود (Kotlin + Jetpack Compose — 1.0.104 داخلي)
- [x] تنقّل عبر قائمة جانبية (`ModalNavigationDrawer` في `AppDrawer.kt`) يغطي 10 مسارات في `HermesRoute`: المحادثة، المعاينة، المهام، المهارات، حالة النظام، الإعدادات، المزوّدون والنماذج، البوابات، الروابط، الطرفية. *(أُلغي التنقّل السفلي والشريط الدائم أسفل الدرج؛ يظهر سطر الحالة الحي في `contentDescription` للهيدر)*
- [x] المحادثة (`ChatScreen.kt`): فقاعات، Markdown وكود ملون مع نسخ، إعادة محاولة، اقتراحات سريعة، زر إرسال/إيقاف، بطاقة معاينة مضمّنة، لوحة نشاط وتفكير (`ThinkingPanel` و`ToolStepRow`) بأحداث `ChatActivity`. *(الجولة 22: جُمع تناسق RTL وحراس اكتمال الأدوات — بانتظار صور المحاكي)*
- [x] ورقة خيارات المحادثة «+» (`ChatOptionsSheet` في `ModelPicker.kt`): تبديل النموذج، `ReasoningOptionsSection`، محادثة جديدة، معاينة، مهارات، حالة النظام. *(شريحة التفكير أُزيلت من المؤلِّف؛ الجولة 22: مفتاح تشغيل/إيقاف ظاهر دائماً + مستويات عند توفرها — بانتظار صور المحاكي)*
- [x] الجلسات الأخيرة (`ChatSessions` في `AppDrawer.kt`): أرشفة واستعادة محلية في `SharedPreferences` (`hermes_ui`) حتى 6 جلسات شاملة التفكير والخطوات. *(مسار الاستعادة مختبر بالـdebug فقط `seedDebugSessionArchiveRestore`)*
- [x] شاشة حالة النظام (`MoreScreen` ← `HermesScreen`): حالة Ubuntu/Hermes/Gateway/الخدمة، بطاقة تثبيت، إجراءات سريعة، مفاتيح تبديل الأدوات (مربوطة بـ`agent.disabled_toolsets`).
- [x] الطرفية (`TerminalScreen` ضمن «متقدم»): جلسات عبر `TerminalManager`، صندوق إخراج داكن، مفاتيح خاصة، أوامر، مسح/نسخ/Hermes TUI.
- [x] معاينة localhost (`PreviewScreen`): منافذ 3000/5173/8080/8000/8642 + منفذ يدوي، فتح/إعادة تحميل/إغلاق، WebView مع حصر localhost ومعالجة أخطاء عربية.
- [x] المهام (`TasksScreen`): Cron عبر `hermes cron` (تفعيل/تشغيل الآن/حذف/إضافة)، وحدّ subagents مربوط بـ`delegation.max_concurrent_children`.
- [x] المهارات والذاكرة (`SkillsScreen`): بحث وتصفية وتفعيل مهارات، Hub/جديد (عبر `onAskAgent`)، تحرير وحفظ حقيقي لـ`MEMORY.md`/`USER.md` *(مسار `seedDebugMemorySaved` يثبت الكتابة والقراءة محلياً)*. بحث الجلسات يوجّه عبر `onAskAgent` (لا فهرس محلي بعد).
- [x] المزوّدون والنماذج (`ProvidersScreen` + `ModelPickerSheet`): 41 مزوّداً + Custom، حفظ مفاتيح عبر `ProviderConfigStore`، واكتشاف نماذج تلقائي عبر `ModelDiscovery.fetchModels`. *(القائمة الممتلئة في لقطة 12 مزروعة بـ`seedDebugModels`)*
- [x] بوابات المراسلة وMCP (`GatewaysScreen` في `ScreensMore.kt`): نماذج إعداد فعلية مع حفظ في `~/.hermes/.env` (600) و`config.yaml` لكل من Telegram/Discord/Slack/WhatsApp/Email/Matrix/ntfy/Signal + API :8642، وCRUD + `hermes mcp test` لخوادم MCP. *(الجولة 22: أخطاء عربية قصيرة وأيقونات منصات أصلية/مميزة — بانتظار صور المحاكي)*
- [x] الروابط (`LinksScreen.kt`): GitHub وGitLab وNotion وSlack وLinear (ربط بالرمز، تحقق، إعادة تحقق، فصل بتأكيد) + Google Drive (ظاهر بوسم «غير متاح بعد» لأنه يتطلب OAuth متصفح). *(لقطة 19 مزروعة بـ`seedDebugLinks`؛ الجولة 22: أيقونات أصلية وتشديد fail-safe في MCP — الإثبات الحي على ARM64 ما يزال مطلوباً)*
- [x] الإعدادات (`Settings.kt`): 4 سمات (حبر الليل / ورق النهار / فوسفور / نظام) + لون تمييز، قلب RTL فوري، خلفية/WakeLock/إقلاع/إشعارات، أذونات بحالتها، تخزين ونسخ احتياطي، تحديثات عبر `UpdateManager`، إيقاف طارئ.
- [x] حالات تحميل وفارغة وخطأ/تنبيهات قابلة للإغلاق.

## ما هو مزروع/تجريبي (Debug) مقابل ما يحتاج تحققاً حياً
- **مزروع بالذاكرة (DebugVerification.kt):** `seedDebugThinking` (11/13)، `seedDebugModels` (12)، `seedDebugStreaming` (14)، `seedDebugTools` (17)، `seedDebugLinks` (19)، `seedDebugLongConversation` (20–22).
- **كتابة/قراءة محلية عبر مسار debug:** `seedDebugMemorySaved` (15)، `seedDebugSessionArchiveRestore` (16).
- **جُمع في الجولة 22 وبانتظار تحقق المحاكي:** تأكيدات `capture-screenshots.sh` ومنع الإيقاف المبكر؛ مفتاح تفكير في ورقة «+»؛ تناسق RTL وحراس اكتمال الأدوات/التمرير في `ChatScreen.kt`؛ تعريب أخطاء `proot` وأيقونات البوابات/الروابط الأصلية؛ تشديد فشل الروابط وMCP الآمن.
- **يحتاج تحققاً حياً على جهاز ARM64 حقيقي (REDMI Note 15):**
  - تثبيت `github-mcp-server` الرسمي وفحص checksum على ARM64
  - تشغيل `hermes mcp test github` فعلياً والتأكد من اكتشاف أدوات GitHub
  - استدعاء أداة GitHub حقيقية داخل المحادثة (مع إعادة تشغيل Gateway عند الحاجة)
  - استمرار Foreground Service بعد قتل OEM وإعادة الإقلاع، وبناء Next.js على localhost

## ميزاتنا الخاصة مستقبلاً
أضف هنا أي فكرة، وسننفذها فوق الأساس دون كسر تحديثات Hermes:

| الميزة | الهدف | الحالة |
|---|---|---|
| (مثال) قوالب مشاريع جاهزة | إنشاء Next.js وغيره بضغطة | مقترحة |
| (مثال) مدير منافذ | اكتشاف خدمات localhost وعرضها | مقترحة |
| OAuth لـ Google Drive | تفعيل رابط Google Drive داخل التطبيق | غير متاح بعد |
| بحث جلسات محلي مباشر | استعراض الجلسات المؤرشفة محلياً بالبحث بدل `onAskAgent` فقط | مقترحة |

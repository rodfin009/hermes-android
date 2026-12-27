# Hermes Android — خطة التنفيذ

## الهدف
تطبيق أندرويد واحد يشغّل بيئة Ubuntu كاملة (userland) معزولة داخل مساحة التطبيق،
يثبّت Hermes Agent كاملاً داخلها، ويقدّمه كواجهة التطبيق الأساسية، مع:
- Terminal حقيقي داخل Ubuntu
- تشغيل مشاريع مثل Next.js وعرض `localhost` داخل التطبيق
- خدمة خلفية دائمة (Foreground Service) + إشعارات مهام
- كل ميزات Hermes: TUI/CLI، Gateway للمراسلة، ذاكرة، Skills، Cron،
  Subagents، MCP، أدوات، مزوّدو نماذج، بحث جلسات، صوت، تحديثات

## حقيقة تقنية لا يمكن تجاوزها (يجب أن يعرفها المستخدم)
بدون Root وبدون محاكاة افتراضية (AVF/pKVM على أجهزة مدعومة):
- لا يوجد Linux Kernel منفصل ولا systemd كـ PID 1 ولا Docker حقيقي.
  النواة هي نواة أندرويد نفسها، وSELinux وseccomp يقيّدان التطبيق.
- الممكن فعلياً — وهو ما تفعله Termux/UserLAnd/Andronix — هو Ubuntu
  كامل من حيث الـ userland: glibc وapt وbash وPython وNode وكل الحزم
  ARM64، يعمل عبر PRoot (ptrace + إعادة كتابة مسارات) داخل sandbox التطبيق.
  هذا «لينكس خالص» من وجهة نظر البرامج والمطوّر، لا من وجهة نظر النواة.
- Next.js يعمل على localhost، لكن بعض الثنائيات الأصلية (SWC/Turbopack)
  قد تفشل تحت PRoot/ARM64؛ الحل: تثبيت نسخ ARM64، واستخدام Webpack
  كخيار احتياطي (`next dev --webpack` حسب الإصدار)، واختبار كل مشروع.
- الخلفية «الدائمة» في أندرويد الحديث ليست مضمونة 100%: Foreground
  Service + WakeLock + استثناء بطارية + إعادة تشغيل عند الإقلاع تقلّل
  القتل كثيراً، لكن OEM (مثل Xiaomi/Redmi) قد يقتل رغم ذلك. يجب اختبار
  ذلك على جهاز المستخدم نفسه (REDMI Note 15).
- Hermes نفسه يدعم Termux رسمياً في مثبّته، وهذا يثبت أن تشغيله على
  أندرويد بدون Root ممكن، لكن داخل Ubuntu/PRoot سنثبّته كتثبيت لينكس عادي.

## المعمارية الفعلية (كما هي في كود الواجهة الحالي)
```
Android App (Kotlin + Jetpack Compose, com.hermes.android)
├─ واجهة Compose (10 مسارات في HermesRoute عبر ModalNavigationDrawer — لا شريط تنقل سفلي)
│   ├─ المحادثة (CHAT) — ChatScreen + ThinkingPanel + ورقة خيارات «+» (ChatOptionsSheet)
│   ├─ المعاينة (PREVIEW) — PreviewScreen (منافذ 3000/5173/8080/8000/8642 + يدوي + WebView)
│   ├─ المهام (TASKS) — TasksScreen (Cron + حد الوكلاء الفرعيين delegation.max_concurrent_children)
│   ├─ المهارات والذاكرة (SKILLS) — SkillsScreen (بحث/تفعيل/MEMORY.md/USER.md/بحث جلسات)
│   ├─ المزوّدون والنماذج (PROVIDERS) — ProvidersScreen + ModelPickerSheet (41+1 + اكتشاف نماذج)
│   ├─ البوابات وMCP (GATEWAYS) — GatewaysScreen (8 منصات مراسلة + API :8642 + CRUD/Test لخوادم MCP)
│   ├─ الروابط (LINKS) — LinksScreen (GitHub/GitLab/Notion/Slack/Linear + Google Drive غير متاح بعد)
│   ├─ الطرفية (TERMINAL) — TerminalScreen (ضمن قسم «متقدم» داخل الإعدادات والدرج)
│   ├─ حالة النظام (MORE) — MoreScreen (يوجه إلى HermesScreen)
│   └─ الإعدادات (SETTINGS) — SettingsScreen (سمات، لون تمييز، خلفية، أذونات، تحديثات، إيقاف طارئ)
├─ طبقة الحالة والتكامل (UiState.kt — ليست stub)
│   ├─ تستدعي RootfsInstaller وProotRunner وHermesApiClient وProviderConfigStore
│   ├─ تستدعي TerminalManager وHermesForegroundService وUpdateManager وHermesData
│   ├─ تعدّل ~/.hermes/.env (صلاحية 600) و~/.hermes/config.yaml عبر سكربتات Python
│   └─ تحفظ الجلسات الأخيرة في SharedPreferences عبر ChatSessions (hermes_ui)
├─ طبقة التحقق التجريبي (DebugVerification.kt — مزروعة بالذاكرة فقط via Intent extras)
│   └─ seedDebugThinking / Streaming / Tools / Models / MemorySaved / SessionArchiveRestore / Links / LongConversation
└─ طبقة Linux/Hermes (خارج هذه الحزمة — يستهلكها UiState عبر الاستيرادات أعلاه)
    └─ PRoot + Ubuntu rootfs + Hermes Agent + ~/.hermes داخل rootfs
```

## مراحل التنفيذ وحالتها الفعلية (حتى الجولة 22 — 1.0.104 داخلي)
| المرحلة | الحالة الفعلية | التفاصيل / المتبقي |
|---|---|---|
| 1. بحث وتحقق | منجزة (موثقة) | جرد ميزات Hermes وواجهاته (CLI/TUI/Gateway/API) والتراخيص. |
| 2. إثبات مفهوم Linux | قيد التحقق الحي | طبقة `RootfsInstaller`/`ProotRunner`/`TerminalManager` مستوردة ومستدعاة من `UiState.kt`، لكن لا يوجد إثبات حي في هذه الحزمة لأداء Next.js/PRoot على REDMI Note 15. |
| 3. إثبات Hermes | جزئية — غير مختبرة حياً بالكامل | استدعاءات `hermes config` و`hermes cron` و`hermes mcp test` موجودة بالكود، لكن لم يُثبت حياً بعد أن `github-mcp-server` يعمل على ARM64 ويعيد أدوات فعلية. |
| 4. هيكل التطبيق | منجزة بالكود | 10 شاشات Compose + درج جانبي + ثيمات وألوان تمييز + ربط `HermesForegroundService` و`UpdateManager` و`Settings`. المتبقي: إصلاح عيوب الجولة 22 البصرية والوظيفية. |
| 5. مثبت أول تشغيل | موصول بالكود (غير مدقق في هذه الحزمة) | `RootfsInstaller` مستدعى من `UiState.kt`؛ في `capture-screenshots.sh` يُزرع `.hermes-installed` لتجاوز التنزيل. |
| 6. تكامل الميزات | متقدمة بالكود / تحتاج تحققاً حياً | المزوّدون (41+1)، البوابات (8 منصات + API :8642)، MCP CRUD/Test، الروابط (GitHub/GitLab/Notion/Slack/Linear)، المهام، المهارات والذاكرة مربوطة بـ`UiState.kt`. المتبقي: `Google Drive` OAuth غير متاح، البحث في الجلسات لا يزال عبر `onAskAgent`، وإصلاح حالات الفشل الآمن في `Links`/`MCP`. |
| 7. اختبارات | جزئية (محاكي + مزروع فقط) | `capture-screenshots.sh` يغطي 22 لقطة محاكي فقط وغالباً بحالات مزروعة (`DebugVerification`)؛ تأكيدان قديمان عطّلا الجولة 21 (`"متوسط"` و`"MCP مفعّل"`). ينقص: اختبار حي على REDMI Note 15، قتل الخلفية/إعادة إقلاع، Next.js dev/build، `hermes mcp test github` فعلي على ARM64، تحديث، ونسخ احتياطي فعلي. |
| 8. توقيع APK/AAB والتوزيع | لم يُنشر بعد | الإصدار الحالي `1.0.104` داخلي على المحاكي فقط. مراجعة التراخيص وسياسة Play ما زالت مطلوبة. |

## ما هو مزروع/تجريبي فقط (لا يُعدّ إثباتاً حياً)
- صور الجولة 11–14، 17، 19–22 تستخدم `DebugVerification` عبر `Intent` extras داخل المحاكي فقط.
- شارة «الأدوات جاهزة» في صورة 19 (GitHub) مزروعة عبر `DebugVerification.seedLinks()`.
- تحقق الذاكرة (15) واستعادة الجلسة (16) يسجلان كتابة/قراءة حقيقية محلياً عبر `Log.i` لكنهما مفعّلان بمسارات debug.
- لم تُوثَّق هذه الجولة لقطات 12–14 و20–22 بسبب توقف `capture-screenshots.sh` مبكراً عند تأكيدات قديمة.

## مخاطر رئيسية
- حجم التطبيق/rootfs (مئات MB إلى GBs) ووقت أول تثبيت.
- أداء PRoot في البناءات الكبيرة، وحدود ذاكرة الهاتف وحرارته.
- قتل OEM للخلفية، وقيود أندرويد 12+ على العمليات الفرعية (phantom).
- ثنائيات ARM64 مفقودة لبعض حزم npm/Python.
- مفاتيح API والبوابات والروابط: تخزين آمن في `~/.hermes/.env` (600) وعدم تسريبها لسجلات/إشعارات أو أخطاء proot خام.
- `hermes mcp test` قد يعيد `exitCode == 0` حتى عند فشل الاتصال أو HTTP 401؛ الاعتماد على رمز الخروج وحده يعطي جاهزية كاذبة.
- تراخيص: Hermes MIT، PRoot GPL، Ubuntu علامات/حزم — مراجعة قبل توزيع.

## الحالة الحالية والمتبقي قبل أي ادعاء جاهزية
- **موجود بالكود:** كل شاشات الواجهة الـ10 وتكاملات `UiState.kt` مع `~/.hermes/.env` و`config.yaml` وأدوات Hermes.
- **مطلوب إصلاحه الآن (الجولة 22):**
  1. تحديث تأكيدات `capture-screenshots.sh` ومنع التوقف الصامت الذي يُسقط صور 12–14 و20–22.
  2. إضافة مفتاح تشغيل/إيقاف ظاهر للتفكير في ورقة «+» مع جلب دقيق لكل نموذج.
  3. إصلاح تباعد صفوف الأدوات وسطر التفكير وخط الزمن العمودي في `ChatScreen.kt`.
  4. تعريب/تقليم أخطاء `proot` الخام واتجاهها في البوابات، وتخصيص أيقونة لكل منصة مراسلة.
  5. تمييز أيقونة «الروابط» في الإعدادات والدرج عن أيقونة المزوّدين، وتحديث أيقونات الخدمات في `LinksScreen.kt`.
  6. تشديد الفشل الآمن في الروابط وMCP (فحص checksum إجباري، عدم اعتبار stderr نجاحاً لـ`npx`، عدم ادعاء `READY` بدون `enabled: true` + نتيجة `hermes mcp test` إيجابية، انتظار حذف MCP عند الفصل).
- **ينتظر جهازاً حقيقياً (ARM64 — REDMI Note 15):** تثبيت `github-mcp-server` الحقيقي، فحص `hermes mcp test github` بعودة أدوات فعلية، استدعاء أداة GitHub حية من المحادثة، اختبار استمرار الخلفية بعد قتل OEM وإعادة الإقلاع، واختبار Next.js على localhost.

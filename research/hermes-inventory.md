# جرد ميزات Hermes Agent — من المصادر الرسمية

> تاريخ البحث: 2026-12-25. المصادر: مستودع `NousResearch/hermes-agent` على GitHub
> ووثائق Hermes الرسمية (`hermesagent.com/docs`، وتحوّل إليها روابط
> `hermes-agent.nousresearch.com/docs`). Hermes يتطور بسرعة كبيرة؛ يجب تثبيت
> إصدار محدد (pin) في التطبيق وإعادة هذا الجرد عند كل ترقية.
>
> وسوم التشغيل على هاتف بدون Root داخل Ubuntu/PRoot:
> **[محلي]** يعمل على الهاتف نفسه · **[بعيد]** يحتاج خدمة/حساباً خارجياً ·
> **[مشروط]** ممكن نظرياً لكنه يحتاج اختباراً على الجهاز أو جسر أندرويد أو موارد كبيرة.

## 0. تنبيهات تصحّح افتراضات الخطة

1. **حزمة Termux الرسمية «مكسورة حالياً»** بحسب وثائق Hermes نفسها: لا إصدار
   stable منشور بعد، والقناة المتاحة `canary` فقط، والخطوات «قد تفشل أو تثبّت
   حزمة لا تعمل». لذلك لا يصح الاعتماد عليها كأساس، وخيارنا (تثبيت لينكس عادي
   داخل Ubuntu/glibc) هو الطريق الأسلم.
   المصدر: https://hermesagent.com/docs/getting-started/termux
2. **`hermes dashboard` مهجور (deprecated) وقيد الإزالة**، و`hermes serve`
   مهجور أيضاً لاستضافة المحادثات. البديل الرسمي: **Webapp البوابة**
   (`hermes webapp`) أو Hermes Desktop. أي واجهة ويب داخل تطبيقنا يجب أن
   تستهدف Webapp/API البوابة لا الـ Dashboard القديم.
   المصدر: https://hermesagent.com/docs/user-guide/features/web-dashboard
3. **Python المدعوم فعلياً هو 3.14** في التثبيتات الرسمية الحالية؛ نطاق
   `>=3.11,<3.15` في `pyproject.toml` موجود فقط لتمكين التثبيتات القديمة من
   تشغيل المحدّث. المصدر: https://hermesagent.com/docs/getting-started/installation
4. يوجد تطبيق **Hermes Mobile** رسمي (iOS/Android) يتصل ببوابة مستضافة ذاتياً،
   و**Hermes Desktop** رسمي — لكنهما لا يوفران Ubuntu/Terminal/Next.js على
   الهاتف، فلا يلغيان هدف مشروعنا. المصادر:
   https://hermesagent.com/docs/user-guide/mobile ·
   https://hermesagent.com/docs/user-guide/desktop

## 1. ما هو Hermes

وكيل ذكاء اصطناعي ذاتي التحسين من Nous Research: ذاكرة منسّقة، إنشاء Skills
من الخبرة وتحسينها، بحث في الجلسات السابقة (FTS5 + تلخيص)، ونمذجة مستخدم
(Honcho). يعمل من CLI أو من منصات مراسلة عبر عملية Gateway واحدة، وبأي مزوّد
نماذج تقريباً. **[محلي للوكيل نفسه، بعيد للنموذج غالباً]**
المصادر: https://github.com/NousResearch/hermes-agent ·
https://hermesagent.com/docs/

## 2. التثبيت

### 2.1 Linux (طريقنا داخل Ubuntu/PRoot) — [محلي]
- الأمر الرسمي: `curl -fsSL https://hermesagent.com/install.sh | bash`
  (Linux/macOS/WSL2). يثبّت أحدث إصدار stable افتراضياً، و`--channel main`
  لآخر commit، و`--non-interactive` لتخطي الأسئلة، و`--skip-browser` /
  `--skip-computer-use` لاستبعاد أدوات المتصفح/التحكم بالحاسوب، وخيارات
  خدمة البوابة `--install-gateway-service` / `--no-gateway-service`.
- المثبّت يستنسخ المصدر إلى `~/.hermes/hermes-agent/`، وينشئ مشغّلاً في
  `~/.local/bin/hermes`، والبيانات في `~/.hermes/` (يغيّرها `HERMES_HOME`).
- مدير الحزم الداخلي **PM** يوفّر نسخاً مثبّتة (pinned) من: Python 3.14،
  Node.js، npm، pnpm، ripgrep، FFmpeg، واعتماديات Python (يختار extra
  اسمه `all` لا كل الإضافات الاختيارية). يثبّت أيضاً Chromium مثبّتاً
  (Chrome for Testing) و`cua-driver` للتحكم بالحاسوب افتراضياً.
- متطلبات POSIX script: Git وcurl وtar وأدوات SHA-256. على glibc يحتاج
  Node إلى `libatomic.so.1`؛ المثبّت يثبّت حزمة التوزيعة (`libatomic1` على
  apt) كـ root أو `sudo -n`، ويسأل كلمة مرور sudo تفاعلياً — **داخل PRoot
  نحن «root» وهمي، فيجب اختبار هذا المسار أو تثبيت libatomic1 مسبقاً في
  الـ rootfs**.
- على ARM64 glibc: حزمة Desktop AppImage تتطلب Ubuntu 24.04/Debian 13
  (glibc 2.39+)، لكن `install.sh` أوسع دعماً. **اختيار Ubuntu 24.04 ARM64
  للـ rootfs هو الخيار المتوافق مع كل المسارات.**
- تثبيتات PyPI (`pip install hermes-agent`) وHomebrew **غير مدعومة رسمياً**
  حالياً. Docker مدعوم لكنه لا يدعم `hermes update` (التحديث بصورة جديدة).
- Nix موجود لكنه «best-effort» لا مسار مدعوم صراحة.
المصادر: https://hermesagent.com/docs/getting-started/installation ·
https://hermesagent.com/docs/getting-started/platform-support

### 2.2 Android / Termux الرسمي — [مشروط/مكسور حالياً]
- حزمة APT موقّعة لأجهزة aarch64 فقط، تتطلب بادئة Termux القياسية
  `/data/data/com.termux/files/usr`، وتستهدف Android API 24.
- تشمل Python وNode وnpm وuv وripgrep وffmpeg، ونواتها `core + acp` فقط
  (ليست كل إضافات سطح المكتب). أول `hermes dashboard` ينزّل pnpm واعتماديات
  واجهة الويب.
- لا Electron ولا Chromium مدمج ولا أدوات computer-use؛ أداة المتصفح تستخدم
  `chromium` نظامياً إن وُجد. لا Docker محلي. لا محوّلات ميكروفون/حافظة
  Termux:API. `sys.platform == "android"` فالمهارات/الاعتماديات المقيّدة
  بـ `linux` لا تعمل تلقائياً.
- البوابة تُشغَّل يدوياً (`hermes gateway run` أو nohup)؛ أندرويد قد يقتلها،
  واستثناء البطارية وwake-lock يساعدان دون ضمان.
- التحديث عبر APT (`pkg upgrade hermes-agent`)، و`hermes update` يرفض
  تعديل تثبيت APT.
المصدر: https://hermesagent.com/docs/getting-started/termux

### 2.3 متطلبات Python / Node
- Python: **3.14** هو المدعوم في التثبيتات الرسمية (PM يوفّره). [محلي]
- Node.js: **≥ 20** للـ TUI (يعمل كعملية فرعية من Python CLI)، وPM يوفّر
  نسخة مثبّتة مع npm/pnpm. أول تشغيل TUI يثبّت اعتمادياته في
  `ui-tui/node_modules` إن لم تكن مبنية مسبقاً. [محلي]
المصادر: https://hermesagent.com/docs/getting-started/installation ·
https://hermesagent.com/docs/user-guide/tui

## 3. الواجهات: CLI / TUI / Webapp / Desktop / Mobile / ACP

- **Classic CLI** (`hermes` / `hermes chat`): تحرير متعدد الأسطر، إكمال
  أوامر slash، تاريخ، مقاطعة وإعادة توجيه، بث مخرجات الأدوات. أوضاع:
  تفاعلي، سؤال واحد `-q`/`--query-file`، اختيار نموذج/مزوّد/toolsets،
  تحميل Skills مسبقاً `-s`، استئناف جلسات `--resume/-c`، git worktree
  معزول `-w`. ملاحظة معمارية مهمة: CLI الحديث **عميل بوابة** — يكتشف أو
  يبدأ Gateway ويتصل عبر WebSocket محلي، وإغلاق الطرفية يفصل دون إلغاء
  الدور الجاري. **[محلي]**
  المصدر: https://hermesagent.com/docs/user-guide/cli
- **TUI الحديث** (`hermes --tui` أو `HERMES_TUI=1` أو
  `display.interface: tui`): نفس الوكيل والجلسات وأوامر slash، مع
  overlays (منتقي نموذج/جلسات/موافقات)، إدخال غير حاجب، تحديد بالفأرة،
  لوحة جلسات حية، مراقبة subagents (`/agents`، Ctrl+T)، لصق صور.
  **[محلي، يحتاج TTY حقيقياً — طرفية التطبيق يجب أن تكون PTY كاملة]**
  المصدر: https://hermesagent.com/docs/user-guide/tui
- **Webapp البوابة** (`hermes webapp`): واجهة ويب رسمية بديلة عن Dashboard،
  مع مصادقة بعيدة (Nous Portal OAuth، اسم/كلمة مرور، OIDC ذاتي).
  **[محلي على localhost داخل WebView؛ بعيد إن فُتحت للشبكة]**
  المصادر: https://hermesagent.com/docs/user-guide/features/web-dashboard ·
  https://hermesagent.com/docs/user-guide/features/webapp-auth
- **Dashboard القديم** (`hermes dashboard`، منفذ 9119): إدارة إعدادات
  ومفاتيح وMCP وجلسات وcron وskills وتبويب Chat يضمّن TUI عبر PTY/WebSocket
  وxterm.js — لكنه **مهجور**؛ لا نبني عليه، ونستفيد من فكرة PTY-over-WS فقط.
  المصدر: https://hermesagent.com/docs/user-guide/features/web-dashboard
- **Hermes Desktop**: تطبيق Electron (macOS/Windows/Linux) بمحادثة وملفات
  وصوت وcron وagents وskills؛ يتصل ببوابة محلية أو بعيدة. لا يعمل داخل
  هاتفنا كواجهة، لكن بروتوكوله هو نفسه بروتوكول البوابة. **[بعيد/مرجعي]**
  المصدر: https://hermesagent.com/docs/user-guide/desktop
- **Hermes Mobile** الرسمي: يتصل ببوابة مستضافة ذاتياً عبر Tailscale/
  Cloudflare Tunnel مع إشعارات push مشفرة، وplugin يضيف أدوات هاتف
  (تقويم/تذكيرات/صحة/جهات اتصال/موقع/منبهات) بأذونات لكل وكيل.
  **[بعيد؛ فكرته مفيدة لجسر أندرويد عندنا]**
  المصادر: https://hermesagent.com/docs/user-guide/mobile ·
  https://hermesagent.com/docs/user-guide/features/tools
- **ACP**: تشغيل Hermes داخل محررات متوافقة (VS Code/Zed/JetBrains).
  **[محلي داخل Ubuntu إن شغّل المستخدم محرراً يدعم ACP]**
  المصدر: https://hermesagent.com/docs/user-guide/features/acp
- **مكتبة Python**: تضمين `AIAgent` في سكربتات/تطبيقات. **[محلي]**
  المصدر: https://hermesagent.com/docs/guides/python-library

## 4. Gateway ومنصات المراسلة — [محلي للعملية، بعيد للمنصات]

عملية خلفية واحدة تربط كل المنصات المهيأة، تدير الجلسات لكل محادثة، تشغّل
مجدول Cron (نبضة كل 60 ثانية)، وتسلّم الرسائل الصوتية. الإعداد بـ
`hermes gateway setup`، والتشغيل `hermes gateway` / `gateway run`، وخدمة
systemd/launchd على الأنظمة العادية (`gateway install/start/stop/status`)
— **داخل PRoot لا systemd، فيتولى مشرف تطبيقنا (Foreground Service)
تشغيلها وإبقاءها**.

المنصات الموثقة (20+): Telegram، Discord، Slack، WhatsApp (Baileys مدمج)
وWhatsApp Cloud API، Signal (signal-cli)، SMS (Twilio)، Email (IMAP/SMTP)،
Matrix، Mattermost، Microsoft Teams، Google Chat، LINE، IRC، SimpleX،
ntfy، Home Assistant (plugin)، DingTalk وWeCom وYuanbao (Labs plugins)،
Feishu/Lark وWeixin وQQ (plugins رسمية)، BlueBubbles وPhoton (iMessage —
يحتاجان Mac/خدمة مدارة)، Buzz، Raft، A2A، Webhooks، وAPI Server
المتوافق مع OpenAI. القدرات تختلف: صوت/صور/ملفات/threads/reactions/
typing/streaming بحسب المنصة (Telegram/Discord/Slack/Matrix الأكمل).
بعض المنصات تحتاج ثنائيات/خدمات إضافية (signal-cli، خادم BlueBubbles على
Mac، حساب Twilio…) فهي **[مشروط/بعيد]** على الهاتف، بينما Telegram/Discord/
Slack/Email/Matrix/ntfy/Webhooks تعمل من الهاتف مباشرة مع حساباتها **[محلي+حساب بعيد]**.
المصدر: https://hermesagent.com/docs/user-guide/messaging

## 5. API — [محلي]

- **API Server** متوافق مع OpenAI داخل البوابة: تفعيل بـ
  `API_SERVER_ENABLED=true` و`API_SERVER_KEY` في `~/.hermes/.env`، يستمع
  على `http://127.0.0.1:8642`، والواجهات تتصل بـ `/v1`. يدعم
  `/v1/chat/completions` و`/v1/responses` (حالة محادثة خادمية) و`/v1/runs`
  وجلسات `/api/sessions`، بث SSE مع أحداث تقدم أدوات، صور inline،
  Idempotency-Key، وطابور قبول دائم. الوكيل يعمل بكامل أدواته خلف API.
  **هذا أنسب سطح لربط واجهة أندرويد أصلية إن لم نستخدم Webapp.**
  المصدر: https://hermesagent.com/docs/user-guide/features/api-server
- **Webhooks**: استقبال أحداث GitHub/GitLab وغيرها لتشغيل الوكيل أو إطلاق
  مهام Cron. **[محلي لكن يحتاج وصولاً وارداً: نفق/خدمة بعيدة عملياً]**
  المصدر: https://hermesagent.com/docs/user-guide/messaging/webhooks
- **Subscription Proxy**: عرض اشتراك Nous/OAuth كنقطة OpenAI-compatible
  لتطبيقات خارجية. **[بعيد]**
  المصدر: https://hermesagent.com/docs/user-guide/features/subscription-proxy

## 6. الذاكرة والجلسات والشخصية — [محلي]

- ذاكرة محدودة منسّقة: `MEMORY.md` (2200 حرف) و`USER.md` (1375 حرف) في
  `~/.hermes/memories/`، تُحقن كSnapshot مجمّد بداية الجلسة، ويديرها الوكيل
  بأداة `memory` (add/patch/remove)، مع موافقة كتابة اختيارية.
- بحث جلسات: SQLite (`~/.hermes/state.db`) + FTS5 + تلخيص LLM لاسترجاع
  عبر الجلسات؛ استئناف/بحث/إدارة جلسات لكل منصة.
- مزوّدو ذاكرة خارجيون (plugins): Honcho، Mem0، Hindsight، Supermemory،
  OpenViking، Holographic، ByteRover، RetainDB. **[بعيد غالباً/مشروط]**
- ملفات سياق مشروع: `.hermes.md`، `AGENTS.md`، `CLAUDE.md`، `SOUL.md`،
  `.cursorrules`؛ ومراجع `@` لملفات/مجلدات/git diffs/URLs.
- شخصية `SOUL.md` وpresets `/personality`، وskins/themes للـ CLI/TUI.
- ضغط سياق (context compression) وتخزين مؤقت للبرومبت.
المصادر: https://hermesagent.com/docs/user-guide/features/memory ·
https://hermesagent.com/docs/user-guide/sessions ·
https://hermesagent.com/docs/user-guide/features/memory-providers ·
https://hermesagent.com/docs/user-guide/features/context-files

## 7. Skills — [محلي، والـ Hub بعيد]

- وثائق معرفة عند الطلب (progressive disclosure) متوافقة مع معيار
  agentskills.io، تعيش في `~/.hermes/skills/`، ومجلدات خارجية إضافية ممكنة.
- كتالوج مدمج يُبذر عند التثبيت ويُحدَّث مع `hermes update`؛ Skills Hub
  للتثبيت من مصادر رسمية/GitHub مع فحص أمني؛ كل Skill تصبح أمر slash.
- الوكيل ينشئ Skills بعد مهام معقدة ويحسّنها أثناء الاستخدام
  (`skill_manage`)، وأمر `/learn` يحوّل مواد إلى Skill، و**Curator**
  يصون Skills الوكيل في الخلفية (تتبع استخدام/تقادم/أرشفة/مراجعة LLM).
- تقييد بحسب نظام التشغيل (`platforms: [linux]`) وتفعيل شرطي بحسب
  toolsets/أدوات متاحة — **داخل Ubuntu/PRoot يظهر النظام Linux فيعمل
  التقييد لصالحنا، بخلاف Termux حيث platform=android**.
- حزم Skills (bundles) وأوامر سريعة، واستيراد من وكلاء آخرين
  (OpenClaw/Claude Code/Codex/Cursor…).
المصادر: https://hermesagent.com/docs/user-guide/features/skills ·
https://hermesagent.com/docs/user-guide/features/curator ·
https://hermesagent.com/docs/user-guide/import-from-other-agents

## 8. Cron والأتمتة — [محلي بشرط بقاء البوابة حية]

- مجدول مدمج: مهام بلغة طبيعية أو تعبيرات cron، مرة واحدة أو متكررة،
  إيقاف/استئناف/تحرير/تشغيل/حذف/إيقاف تشغيل جارٍ، إرفاق Skills، تسليم
  للمحادثة الأصلية أو ملفات محلية أو منصات، جلسات وكيل جديدة، وضع
  **no-agent** (سكربت فقط، stdout كما هو، بلا LLM)، وإطلاق بأحداث webhook.
- إدارة بأداة `cronjob_manage` أو `/cron` أو `hermes cron …`؛ تثبيت نموذج
  لكل مهمة أو افتراضي للأسطول؛ تحقق إعداد قبل التشغيل (مفاتيح/Skills/
  أهداف/MCP) مع تنبيه واحد عند الحظر.
- ميزات قريبة: **Persistent Goals** (`/goal`)، **Loops** متكررة داخل
  الجلسة، **Kanban** متعدد الوكلاء (SQLite + dispatcher)، **Hooks**
  (gateway/plugin/shell)، **Batch Processing** لمسارات تدريب، واقتراحات
  أتمتة استباقية قابلة للإيقاف (`cron.proactive: false`).
- **على الهاتف: لا يعمل Cron إلا والبوابة تعمل؛ لذلك Foreground Service +
  إشعارات أندرويد عند التسليم المحلي جزء أساسي لا تجميلي.**
المصادر: https://hermesagent.com/docs/user-guide/features/cron ·
https://hermesagent.com/docs/user-guide/features/goals ·
https://hermesagent.com/docs/user-guide/features/kanban ·
https://hermesagent.com/docs/user-guide/features/hooks

## 9. Subagents والوكلاء المتعددون — [محلي، بحدود ذاكرة الهاتف]

- أداة `delegate_task`: أبناء معزولو السياق، أدوات موروثة، جلسات طرفية
  خاصة، حتى **10 متزامنين افتراضياً** (قابل للضبط بلا سقف صلب) — على هاتف
  يجب خفض الحد الافتراضي في إعداداتنا. تشغيل خلفي مع تسليم نتيجة لاحق،
  `output_schema` للتحقق من المخرجات، صور مرفقة، وموافقات أوامر تصل
  لمحادثة الأب.
- **Profiles/Agents**: وكلاء مستقلون لكل منهم إعداد ومفاتيح وذاكرة وجلسات
  وSkills وبوابة؛ وضع **Bot Mode** بفريق وكلاء مسمّين في محادثات جماعية
  و@mentions وroutines؛ توزيعات وكيل كاملة عبر git؛ بوابات متعددة معاً.
- **Mixture of Agents** كمزود نماذج افتراضي، وgit worktrees لعزل العمل
  المتوازي على مستودع واحد.
المصادر: https://hermesagent.com/docs/user-guide/features/delegation ·
https://hermesagent.com/docs/user-guide/profiles ·
https://hermesagent.com/docs/user-guide/bot-mode

## 10. MCP وPlugins — [محلي stdio، بعيد HTTP]

- عميل MCP كامل: خوادم stdio محلية (subprocess) وHTTP/SSE بعيدة في نفس
  `config.yaml` (`mcp_servers`)، اكتشاف أدوات تلقائي، ترشيح لكل خادم
  (include/exclude)، resources/prompts، OAuth 2.1 (PKCE، تسجيل ديناميكي،
  callback على loopback — **يحتاج جسر متصفح/رابط عميق في تطبيقنا**)،
  وإدارة من المحادثة بأداة `manage_connections` بموافقة المستخدم.
  `hermes mcp add/configure/test/login`.
- Hermes نفسه يعمل **خادم MCP** لعملاء مثل Claude Desktop/Cursor/VS Code.
- نظام **Plugins**: أدوات وhooks وتكاملات، مزوّدو ذاكرة، محركات سياق،
  مزوّدو نماذج/منصات/طرفيات/متصفحات، كتالوج plugins مراجَعة بتثبيت
  بنقرة، وplugins مدمجة (disk-cleanup وغيرها). `hermes plugins …`.
المصادر: https://hermesagent.com/docs/user-guide/features/mcp ·
https://hermesagent.com/docs/user-guide/features/plugins ·
https://hermesagent.com/docs/user-guide/features/plugin-catalog

## 11. الأدوات (Tools & Toolsets) — 60+ أداة

فئات موثقة: ويب (`web_search`/`web_extract`، و`x_search` بمفاتيح xAI)،
طرفية وملفات (`terminal`، `process_manage`، `read_file`، `write_file`،
`patch`، بحث ملفات)، متصفح (`browser_exec`/`browser_cdp`/`browser_dialog`/
`browser_vault`)، وسائط (`vision_analyze`، `image_generate`،
`text_to_speech`)، تنسيق وكيل (`todo_list`، `clarify`، `execute_code`
بـ RPC، `delegate_task`)، ذاكرة واسترجاع (`memory`، `session_search`)،
أتمتة (`cronjob_manage`)، اتصالات (`manage_connections`)، هاتف عبر
Hermes Mobile، وتكاملات MCP/plugins (مثل Home Assistant). Toolsets
تُفعَّل/تُعطَّل لكل منصة (`hermes tools`، `--toolsets`)، ومنها presets مثل
`hermes-cli` و`hermes-telegram` وديناميكية `mcp-<server>`.
نقاط عملية للهاتف:
- بحث/استخراج الويب وتوليد الصور وTTS والمتصفح السحابي عبر **Nous Tool
  Gateway** باشتراك واحد، أو بمفاتيح مستقلة (Firecrawl/Exa/FAL/…). **[بعيد]**
- أتمتة متصفح محلية: Chromium مثبّت من PM أو نظامي، headless، جلسة لكل
  محادثة، لقطات، CDP كامل؛ بدائل سحابية Browserbase/Browser Use/Firecrawl
  وLightpanda خفيف. **[مشروط محلياً: Chromium ARM64 داخل PRoot ثقيل ويحتاج
  مكتبات نظام واختبار sandbox؛ السحابي بعيد]**
- `computer_use` (نقر/كتابة على سطح مكتب) وAgent Screen (Xfce) —
  **[غير عملي على هاتف بدون Root؛ وسمه بعيد/غير مدعوم في تطبيقنا]**
- Checkpoints/`rollback` بلقطات git ظلية قبل تعديل الملفات. **[محلي]**
- استخراج مستندات PDF/Office في `read_file`، تشخيص LSP بعد الكتابة،
  حزمة Google Workspace كـ Skill بـ OAuth. **[محلي/بعيد بحسبها]**
المصادر: https://hermesagent.com/docs/user-guide/features/tools ·
https://hermesagent.com/docs/user-guide/features/browser ·
https://hermesagent.com/docs/user-guide/features/tool-gateway ·
https://hermesagent.com/docs/user-guide/features/overview

## 12. مزوّدو النماذج — [بعيد غالباً، محلي مشروط]

يلزم مزوّد واحد على الأقل (`hermes model` للإعداد، `/model` للتبديل).
الموثق رسمياً يشمل: **Nous Portal** (OAuth، 300+ نموذج + Tool Gateway،
الموصى به)، OpenRouter، OpenAI API وCodex/ChatGPT OAuth، Anthropic
(API/OAuth)، Google Gemini (مفتاح/AI Ultra) وVertex AI، Azure Foundry،
AWS Bedrock، xAI Grok (API/OAuth)، DeepSeek، z.ai/GLM، Kimi/Moonshot
(+الصين)، MiniMax (+الصين/OAuth)، Qwen/Alibaba (عدة خطط)، Xiaomi MiMo،
Hugging Face، NVIDIA NIM، NovitaAI، Fireworks، Kilo Code، OpenCode
Zen/Go، StepFun، Tencent، Nebius، GMI، Arcee، AI Gateway، Ramp Router،
Ollama Cloud، LM Studio، و**Custom Endpoint** أي OpenAI-compatible.
مزايا: توجيه مزوّدين (تكلفة/سرعة/جودة)، fallback تلقائي، credential pools
(تدوير مفاتيح)، نماذج مساعدة منفصلة (ضغط/عناوين/رؤية)، وتخزين مؤقت برومبت.
**نماذج محلية**: llama.cpp مُدار (GGUF من كتالوج/Hugging Face) أو Ollama/
MLX/أي خادم OpenAI-compatible محلي — على هاتف ARM64 ممكن لنماذج صغيرة
فقط وببطء وحرارة، فهو **[مشروط]** لا افتراضي. OAuth بالمتصفح (Portal/
Codex/غيرها) يحتاج فتح روابط وcallback loopback — **جسر أندرويد مطلوب**.
المصادر: https://hermesagent.com/docs/integrations/providers ·
https://hermesagent.com/docs/user-guide/local-models ·
https://hermesagent.com/docs/integrations/nous-portal

## 13. الصوت — [مشروط محلياً، بعيد للسحابي]

- وضع صوتي كامل: CLI/TUI بميكروفون (Ctrl+B، كشف صمت)، ردود صوتية في
  Telegram/Discord، ومحادثة قنوات صوتية Discord. كلمة تنبيه «Hey Hermes»
  على الجهاز. TTS بعشرة مزوّدين: Edge (مجاني)، ElevenLabs، OpenAI،
  MiniMax، Mistral Voxtral، Gemini، xAI، NeuTTS وKittenTTS وPiper
  (محلية)، وأوامر مخصصة. STT: Faster-Whisper محلي (نموذج base ~150MB)
  أو Groq/OpenAI سحابياً؛ نسخ رسائل صوتية عبر المنصات.
- اعتماديات: extra `voice` (sounddevice/numpy/Faster-Whisper حيث يدعم)،
  PortAudio وffmpeg وOpus على النظام. **داخل PRoot لا وصول مباشر لميكروفون/
  سماعة أندرويد عبر ALSA؛ يلزم جسر صوت أندرويد (تسجيل/تشغيل من التطبيق
  وتمرير ملفات/بث) أو الاعتماد على رسائل صوتية المنصات وTTS سحابي.
  Faster-Whisper على ARM64/glibc يحتاج اختبار wheels/أداء.**
المصادر: https://hermesagent.com/docs/user-guide/features/voice-mode ·
https://hermesagent.com/docs/user-guide/features/tts ·
https://hermesagent.com/docs/user-guide/features/wake-word

## 14. Terminal Backends — أين تُنفَّذ الأوامر

مدمجة: `local` (افتراضي)، `docker`، `ssh`، `modal`، `daytona`،
`vercel_sandbox`؛ وplugins: `singularity`/Apptainer، `sprites` (Fly.io).
- `local` داخل Ubuntu/PRoot هو أساسنا **[محلي]** — وهو ما يشغّل Next.js
  وlocalhost.
- `docker`/`singularity`: **[غير متاح محلياً بدون Root** — لا daemon ولا
  namespaces حقيقية داخل PRoot].
- `ssh`/`modal`/`daytona`/`vercel_sandbox`/`sprites`: **[بعيد]** — خيار
  هروب للمهام الثقيلة أو العزل الحقيقي، بحسابات ومفاتيح.
- إعداد في `config.yaml`: `terminal.backend/cwd/timeout` وغيرها؛ أوامر
  الوكيل غير تفاعلية (بلا TTY) فيجب أن تكون `.bashrc` خفيفة ومحروسة.
المصدر: https://hermesagent.com/docs/user-guide/features/tools

## 15. الإعداد والأمان والبيانات — [محلي]

- `~/.hermes/config.yaml` للإعداد، `~/.hermes/.env` للمفاتيح،
  `auth.json` لـ OAuth، و`HERMES_HOME` لعزل البيانات؛ أوامر
  `hermes setup/model/tools/gateway setup/config set|get/doctor`.
- أمان: موافقة أوامر خطرة، تفويض مستخدمي بوابة (pairing/allowlist)، عزل
  حاويات حيث يتوفر، أسرار من مديري أسرار خارجيين (Bitwarden/1Password/
  أمر مساعد) بدل `.env`، وmanaged scope للمشرفين.
- نسخ احتياطي/نقل كامل للوكيل، snapshots قبل التحديث، واستيراد من وكلاء
  آخرين. **تطبيقنا يجب أن يصدّر `~/.hermes` كاملاً ويحمي المفاتيح بـ
  Android Keystore أو تشفير ملفات، لا نصاً صريحاً في تخزين مشترك.**
المصادر: https://hermesagent.com/docs/user-guide/configuration ·
https://hermesagent.com/docs/user-guide/security ·
https://hermesagent.com/docs/user-guide/backup-and-transfer ·
https://hermesagent.com/docs/user-guide/secrets

## 16. التحديث وإلغاء التثبيت

- تثبيت مصدري مُدار: `hermes update` يتبع قناة stable (أحدث إصدار
  `vX.Y.Z` على GitHub) أو main، مع snapshot قبل التحديث، تحقق syntax
  وrollback تلقائي، تجهيز اعتماديات PM، إيقاف/إعادة بوابات، وكشف خيارات
  إعداد جديدة (`config check/migrate`). فحص تحديث سلبي قابل للإيقاف.
- حزم سطح مكتب/متجر/Docker/Nix/Termux APT لكل منها مسار تحديثها الخاص
  (Termux عبر APT فقط).
- **داخل تطبيقنا: التحديث يجب أن يكون اختيارياً ومثبّت الإصدار افتراضياً،
  مع snapshot لبيانات `~/.hermes` قبل أي تحديث، لأن إصداراً جديداً قد
  يغيّر مخططات البيانات.**
المصدر: https://hermesagent.com/docs/getting-started/updating

## 17. الترخيص

Hermes Agent برخصة **MIT** (شارة README وحقل `license = "MIT"` في
`pyproject.toml` مع `license-files = ["LICENSE"]`). ملاحظة: واجهة GitHub
تظهر License: Other (NOASSERTION) لعدم تعرّفها التلقائي على الملف، فيجب
قراءة ملف LICENSE نفسه وتضمينه وإشعار حقوق النشر عند إعادة التوزيع،
ومراجعة تراخيص الاعتماديات والـ Skills/plugins المدمجة كلٌّ على حدة.
المصادر: https://github.com/NousResearch/hermes-agent ·
https://hermesagent.com/docs/getting-started/installation

## 18. قائمة تحقق: ما يجب أن يدعمه التطبيق (لا ميزة منسية)

### التثبيت والبيئة
- [ ] Ubuntu 24.04 ARM64 rootfs + PRoot، تثبيت Hermes بـ `install.sh`
      غير تفاعلي داخلها، إصدار مثبّت + قناة تحديث اختيارية.
- [ ] PM يعمل: Python 3.14 وNode ≥20 وnpm/pnpm وripgrep وffmpeg؛
      `libatomic1` وGit وcurl وtar وSHA-256 موجودة مسبقاً في الـ rootfs.
- [ ] قرار واعٍ بشأن `--skip-browser`/`--skip-computer-use` (حجم/جدوى
      على الهاتف) مع إمكان تفعيل المتصفح لاحقاً (`hermes pm install chromium`).
- [ ] `hermes doctor` يمر، وبيانات `~/.hermes` قابلة للنسخ/التصدير/الاستيراد.

### الواجهة
- [ ] واجهة أساسية: Webapp البوابة في WebView **أو** واجهة أصلية فوق
      API Server (8642) — لا Dashboard المهجور.
- [ ] Terminal PTY حقيقي يشغّل `hermes --tui` والـ CLI الكلاسيكي وbash،
      مع مفاتيح خاصة (Ctrl+B/C/T/X، Esc) ولوحة مفاتيح مناسبة.
- [ ] معاينة localhost لمشاريع المستخدم (Next.js وغيرها) بمبدّل منافذ.
- [ ] إعداد أول تشغيل: `hermes setup` / `--portal`، اختيار نموذج ومفاتيح
      بأمان، فتح روابط OAuth وcallback loopback عبر جسر أندرويد.

### البوابة والخلفية والإشعارات
- [ ] Foreground Service يشغّل `hermes gateway run` (لا systemd) مع
      WakeLock واستثناء بطارية وBootReceiver وإعادة تشغيل عند القتل.
- [ ] منصات مراسلة قابلة للتهيئة من الواجهة (`gateway setup`)، بدءاً
      بـ Telegram/Discord/Slack/Email/Matrix/ntfy، ووسم ما يحتاج خدمات
      إضافية (Signal/iMessage/SMS…).
- [ ] إشعارات أندرويد لمهام Cron والتسليم المحلي واكتمال subagents
      وطلبات الموافقة، وفتح المحادثة المعنية عند النقر.

### قدرات الوكيل
- [ ] ذاكرة MEMORY/USER + بحث جلسات FTS5 + استئناف جلسات عبر الواجهات.
- [ ] Skills: كتالوج مدمج، Hub، إنشاء/تحسين ذاتي، Curator، أوامر slash.
- [ ] Cron كامل (لغة طبيعية، Skills مرفقة، no-agent، تسليم منصات/محلي)
      + Goals/Loops/Kanban/Hooks عند الإمكان.
- [ ] Subagents بحد متزامن مخفّض للهاتف + مراقبة/إيقاف من الواجهة؛
      Profiles متعددة إن سمحت الموارد.
- [ ] MCP: stdio محلي وHTTP/OAuth بعيد، ترشيح أدوات، إدارة بموافقة.
- [ ] أدوات: طرفية/ملفات/ويب/رؤية/صور/TTS/تنفيذ كود/checkpoints،
      وtoolsets لكل منصة؛ وسم computer-use وDocker كغير متاحين محلياً.
- [ ] مزوّدو نماذج: Portal/OpenRouter/OpenAI/Anthropic/Gemini/custom
      endpoint على الأقل، مع fallback وcredential pools؛ نماذج محلية
      صغيرة كخيار مشروط لا افتراضي.
- [ ] صوت: نسخ رسائل صوتية + TTS (سحابي/Edge) أولاً؛ ميكروفون مباشر
      وكلمة تنبيه عبر جسر أندرويد كمرحلة لاحقة مشروطة بالاختبار.
- [ ] Terminal backends: `local` أساسي، وSSH/Modal/Daytona/Vercel
      كخيارات بعيدة اختيارية بمفاتيح المستخدم.

### الأمان والتحديث
- [ ] مفاتيح API/OAuth محمية (Keystore/تشفير)، لا تسريب لسجلات/إشعارات،
      موافقات أوامر خطرة ظاهرة في الواجهة، وAPI/Webapp على loopback فقط
      افتراضياً مع مفتاح/مصادقة.
- [ ] تحديث Hermes اختياري مع snapshot وrollback، وتثبيت إصدار معروف
      متوافق مع التطبيق؛ تضمين LICENSE وإشعارات الاعتماديات.

## 19. خلاصة الوسم: محلي مقابل بعيد

| يعمل محلياً على الهاتف (بدون Root) | يحتاج خدمة بعيدة/حساباً | مشروط/غير عملي محلياً |
|---|---|---|
| CLI/TUI، Webapp/API على localhost، ذاكرة وجلسات، Skills، Cron (والبوابة حية)، subagents بحد مخفّض، MCP stdio، أدوات طرفية/ملفات، checkpoints، Next.js على localhost | نماذج LLM السحابية، منصات المراسلة، Tool Gateway (بحث/صور/TTS/متصفح سحابي)، MCP HTTP، مزوّدو ذاكرة خارجيون، webhooks واردة، terminal backends سحابية | متصفح Chromium محلي، Faster-Whisper/نماذج LLM محلية، ميكروفون/كلمة تنبيه (جسر أندرويد)، Signal/iMessage، Docker/Singularity، computer-use/Agent Screen، حزمة Termux الرسمية (مكسورة حالياً) |

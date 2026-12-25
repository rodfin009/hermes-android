# تقرير تدقيق الدمج — Hermes Android (integration audit)

> تاريخ المراجعة: 2026-12-26. النطاق: كل ملفات Kotlin تحت
> `app-scaffold/app/src/main/java/com/hermes/android/` (13 ملفاً، 1806 أسطر)
> + `AndroidManifest.xml` + `app/build.gradle.kts` + سكربتات `assets/scripts/`.
> لم يُعدَّل أي كود أثناء هذه المراجعة.

## الخلاصة التنفيذية

- **الواجهة كاملة الشكل لكنها stub بالكامل**: كل الشاشات والأزرار تعمل على
  حالة محلية في الذاكرة (`HermesUiState`)، ولا يوجد أي اتصال فعلي بـUbuntu
  أو Hermes أو الشبكة من طبقة UI.
- **طبقة Linux هيكل فقط**: `ProotRunner` يبني سطر أوامر PRoot صحيحاً شكلياً
  لكن لا يوجد ثنائي PRoot في المشروع أصلاً (لا مجلد `jniLibs`)، و
  `RootfsInstaller.install()` يعيد `Failed` فوراً.
- **الخدمة الخلفية حقيقية جزئياً**: Foreground Service + WakeLock +
  إشعارات + BootReceiver موجودة وتعمل، لكنها تشغّل `ProcessSupervisor`
  الذي يخرج فوراً لأن rootfs غير مثبّت.
- **WebView المعاينة حقيقي**: `PreviewScreen` يحمّل فعلياً
  `http://127.0.0.1:<port>/` — الجزء الوحيد المتصل بالعالم الخارجي.
- **لا يوجد HTTP client إطلاقاً** في المشروع (لا OkHttp ولا
  HttpURLConnection)، ولا مكتبة Terminal/PTY، ولا اعتماديات لهما في
  `build.gradle.kts`.

---

## 1. جرد الملفات والكلاسات

### 1.1 الجذر والخدمة والجسر

| الملف | الكلاس/الدوال | الحالة |
|---|---|---|
| `MainActivity.kt` (36) | `MainActivity : ComponentActivity` — `onCreate`، `requestNotificationPermissionIfNeeded()` | حقيقي: يطلب إذن الإشعارات (API 33+)، يبدأ `HermesForegroundService`، يعرض `HermesApp()` |
| `service/HermesForegroundService.kt` (113) | `HermesForegroundService : Service` — `onCreate`، `onStartCommand` (START_STICKY)، `onDestroy`، `startForegroundCompat()`، `acquireWakeLock()`، `createChannels()`، `buildNotification()`؛ ثوابت `CHANNEL_SERVICE`/`CHANNEL_TASKS` | حقيقي جزئياً (انظر §5.4 للعيوب) |
| `service/BootReceiver.kt` (21) | `BootReceiver : BroadcastReceiver` — `onReceive` لـBOOT_COMPLETED وMY_PACKAGE_REPLACED | حقيقي، بلا احترام لإعداد «بدء عند الإقلاع» (TODO في الكود) |
| `bridge/AndroidBridge.kt` (32) | `AndroidBridge(context)` — `notifyTask(title, body)` فقط | stub: الإشعار يعمل، لكن لا open-URL ولا clipboard ولا مشاركة ملفات ولا endpoint محلي كما يعد التعليق |

### 1.2 طبقة Linux

| الملف | الكلاس/الدوال | الحالة |
|---|---|---|
| `linux/ProotRunner.kt` (58) | `ProotRunner(context)` — `bindArgs()`، `command(argv)`، `exec(argv, env)`، `execShell(script)` | هيكل: يبني الأمر ويشغّل `ProcessBuilder`، لكن `libproot.so` غير موجود في المشروع |
| `linux/RootfsInstaller.kt` (56) | `RootfsInstaller(context)` — `rootfsDir`، `isInstalled` (وجود `.hermes-installed`)، `sealed interface Progress` (Downloading/Extracting/ConfiguringUbuntu/InstallingHermes/Done/Failed)، `install(onProgress)`، `sha256(file)` | stub صريح: `install()` يرسل `Progress.Failed("RootfsInstaller is a scaffold stub")` فوراً؛ `ROOTFS_URL`/`ROOTFS_SHA256` فارغان. `sha256()` حقيقية وجاهزة |
| `linux/ProcessSupervisor.kt` (54) | `ProcessSupervisor(context)` — `startAll()` (حلقة إعادة تشغيل بـbackoff أسي 1s→60s)، `stopAll()` | هيكل: إن لم يكن rootfs مثبّتاً يرسل إشعاراً ويخرج؛ وإلا يشغّل `exec /usr/local/bin/hermes-supervisor.sh` وينتظر `waitFor()` |

### 1.3 الواجهة (ui/)

| الملف | المحتوى | الحالة |
|---|---|---|
| `ui/HermesApp.kt` (148) | `HermesApp()` — تنقّل بين 5 وجهات سفلية + وجهات «المزيد»، شريط حالة Gateway، Banner | تنقّل حقيقي، الحالة stub |
| `ui/UiState.kt` (135) | `RunState` (enum)، `ChatMessage`، `CronTask`، `GuestProcess`، `SkillItem`، `GatewayPlatform`، `HermesUiState` (كل الحقول + `toggleGateway()` + `gatewayStarted()`) | stub بالكامل: بيانات ثابتة مكتوبة يدوياً |
| `ui/Screens.kt` (416) | `Destination` (enum)، `HermesScreen`، `StatusLine`، `ChatCard`، `MessageBubble`، `ModelAndToolsCard` (41 مزوّداً + Custom)، `TerminalScreen`، `PreviewScreen` | عرض فقط؛ `PreviewScreen` WebView حقيقي |
| `ui/ScreensMore.kt` (369) | `MoreScreen`، `TasksScreen`، `SkillsScreen`، `GatewaysScreen`، `SettingsScreen`، `PermissionRow` | عرض فقط، مفاتيح تبديل محلية |
| `ui/Components.kt` (274) | `StatusDot`، `StatusChip`، `SectionCard`، `QuickAction`، `ToggleRow`، `ChipRow` (FlowRow)، `EmptyState`، `LoadingRow`، `Banner`، `ScreenTitle`، `PrimaryAction` | مكوّنات عرض سليمة قابلة لإعادة الاستخدام كما هي |
| `ui/Theme.kt` (94) | `ThemeMode`، `HermesTheme(mode, content)` | حقيقي |

### 1.4 ما هو stub تحديداً (قائمة صريحة)

1. `RootfsInstaller.install()` — لا تنزيل ولا استخراج ولا إعداد.
2. `HermesUiState` كلها: `ubuntuState`/`hermesState`/`gatewayState`/
   `serviceState` قيم ابتدائية ثابتة، `installProgress` للعرض فقط،
   `messages`/`cronTasks`/`processes`/`skills`/`gateways`/`toolToggles`
   قوائم مكتوبة يدوياً، وإعدادات (`backgroundAlways`، `wakeLock`،
   `bootStart`، `batteryExempt`…) لا تقرأ ولا تكتب أي حالة نظام حقيقية.
3. `ChatCard` إرسال الرسالة: يضيف رسالة مستخدم ورداً ثابتاً
   («استلمتها في الواجهة…») — لا شبكة.
4. `TerminalScreen`: الأسطر في `terminalLines`، مفاتيح Esc/Tab/Ctrl تضيف
   نصاً مثل `[Esc]`، وزر «تنفيذ» يضيف سطرين ثابتين — لا عملية ولا PTY.
5. أزرار الإجراءات السريعة (بدء التثبيت، مشروع Next.js، نسخ احتياطي،
   فحص صحي، مفتاح API، صوت، إرفاق): كلها تضع `state.banner` فقط.
6. `toggleGateway()`/`gatewayStarted()`: تبديل حالة UI بتأخير عرضي،
   لا يمس الخدمة ولا العملية.
7. `AndroidBridge`: `notifyTask` فقط من السطح الموعود في التعليق.
8. سكربتات assets: `setup-ubuntu.sh` لا يثبّت Node (TODO صريح)،
   `hermes-supervisor.sh` فيه TODO لتأكيد أمر/منفذ Gateway،
   `install-hermes.sh` الأكمل (libatomic1 + تنزيل المثبّت الرسمي لملف
   ثم تشغيله + تحقق `hermes --version`) لكن بلا تثبيت إصدار/بصمة.

---

## 2. أين نربط PRoot process

**نقطة الربط الوحيدة المصممة**: `linux/ProotRunner.kt`.

- `command(argv)` (سطر 29): يبني
  `libproot.so -r <filesDir>/ubuntu-rootfs -0 -w /root` + binds
  (`/dev`، `/proc`، `/sys`، `filesDir/projects:/root/projects`،
  `cacheDir/tmp:/tmp`) + argv.
- `exec(argv, env)` (سطر 41): `ProcessBuilder` ببيئة
  `HOME=/root`، `TERM=xterm-256color`، `LANG=C.UTF-8`،
  `PROOT_TMP_DIR=cacheDir`، ودليل عمل `filesDir`.
- `execShell(script)` (سطر 56): `/bin/bash -lc <script>`.
- المستهلك الوحيد حالياً: `ProcessSupervisor.startAll()` سطر 34.

**ما ينقص قبل أن يعمل أي أمر فعلياً:**

1. **الثنائي غير موجود**: لا مجلد `app/src/main/jniLibs/` في المشروع.
   يلزم `jniLibs/arm64-v8a/libproot.so` + loader الخاص به
   (`libproot-loader.so` في فرع Termux) مع مراعاة GPL.
2. **استخراج المكتبات الأصلية**: مع `targetSdk 35` الافتراضي
   `extractNativeLibs=false`، أي أن `nativeLibraryDir` قد لا يحتوي
   ملفات حقيقية قابلة للتنفيذ (تُحمَّل من داخل APK). يلزم
   `packaging { jniLibs { useLegacyPackaging = true } }` في
   `build.gradle.kts` أو `android:extractNativeLibs="true"` في
   الـmanifest — وإلا فشل `ProcessBuilder.start()` بـENOENT/EACCES.
   (مع targetSdk 28 الافتراضي معكوس تاريخياً، لكن التصريح الصريح أسلم
   للنكهتين.)
3. **مجلدات الـbind غير منشأة**: لا أحد ينشئ `filesDir/projects` ولا
   `cacheDir/tmp` ولا `ubuntu-rootfs`؛ PRoot يفشل أو يتصرف بغرابة مع
   مصدر bind غير موجود. الإنشاء مسؤولية `RootfsInstaller`/بدء الخدمة.
4. **تصريف stdout/stderr**: `exec()` يترك الأنابيب بلا قارئ.
   `ProcessSupervisor` يستدعي `waitFor()` مباشرة — أي عملية تكتب أكثر
   من سعة الأنبوب (~64KB) تتجمد (pipe deadlock كلاسيكي). يلزم
   `redirectErrorStream(true)` + قارئ coroutine يكتب لملف log/حالة UI،
   أو `redirectOutput(File)` لملف داخل rootfs.
5. **PATH غير مضبوط**: البيئة لا تضبط `PATH`؛ داخل rootfs سيُورث PATH
   أندرويد المضيف غالباً، فلا يجد `hermes` في `~/.local/bin`. السكربتات
   تعوّض جزئياً (`install-hermes.sh` يصدّر PATH)، لكن
   `hermes-supervisor.sh` يستدعي `hermes` مباشرة — سيفشل.
   أضف `PATH=/root/.local/bin:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin`
   في `exec()`.
6. **DNS**: لا أحد يكتب `etc/resolv.conf` داخل rootfs (مذكور في TODO
   المثبّت فقط) — بدونه apt/curl/Hermes بلا شبكة أسماء.
7. **إيقاف العمليات الفرعية**: `ProcessSupervisor.stopAll()` يستدعي
   `gatewayProcess?.destroy()` على عملية PRoot فقط؛ أبناء Ubuntu
   (gateway، cron، dev servers) قد يبقون يتامى. يلزم تتبّع شجرة
   العمليات أو إشارة لمجموعة العمليات، ومهلة ثم `destroyForcibly()`
   (متاح من API 26 — متوافق مع minSdk 26).
8. **`/proc` و`/sys` binds**: على أندرويد حديث كثير من مداخل `/proc`
   مقيدة بـSELinux/hidepid؛ PRoot فرع Termux يعالج جزءاً منها
   بـ`--link2symlink` وخيارات إضافية غير موجودة في `command()`.
   توقّع أخطاء `ps`/`top`/قراءة `/proc/self` داخل Ubuntu حتى تُضاف
   خيارات فرع Termux المعتادة وتُختبر على الجهاز.

## 3. أين نربط PTY (Terminal)

**لا توجد أي بنية PTY حالياً.** `TerminalScreen` (Screens.kt:276)
عرض نصي بحت فوق `state.terminalLines`.

نقطة الربط المقترحة دون تغيير الشاشات جذرياً:

- كلاس جديد `linux/PtySession.kt` يفتح PTY حقيقياً (JNI
  `openpty`/`forkpty` عبر مكتبة مثل Termux terminal-emulator، أو
  `libutil` عبر JNI خاص) ويشغّل `ProotRunner.command(listOf("/bin/bash","-l"))`
  كعملية ابن للـPTY، مع `TERM=xterm-256color` وحجم نافذة
  (rows/cols) يُحدَّث عند تغيير حجم الشاشة (SIGWINCH/TIOCSWINSZ).
- مخرجات PTY تُبث إلى محاكي طرفية (xterm.js في WebView كما خُطط، أو
  Termux TerminalView)؛ الأسطر النصية الحالية لا تكفي لألوان/مؤشر/
  تطبيقات TUI مثل `hermes --tui`.
- أزرار المفاتيح الخاصة في `TerminalScreen` (Esc/Tab/Ctrl+C/Ctrl+B/
  الأسهم) تُربط بكتابة بايتات التحكم الفعلية (`0x1B`، `0x09`،
  `0x03`، `0x02`، `ESC [ A/B`) إلى مدخل PTY بدل إضافة نص.
- الجلسات الثلاث (جلسة 1/2/Hermes TUI) تحتاج خريطة جلسات تعيش في
  الخدمة لا في الـComposable، وإلا ماتت الجلسة بتدوير الشاشة/إغلاق UI.
  حالياً `terminalSession` مجرد رقم في `HermesUiState`.
- `ProotRunner.exec()` الحالي بأنابيب عادية لا يصلح بديلاً: بلا PTY
  لا توجد إشارات Ctrl+C حقيقية ولا كشف `isatty`، وكثير من الأدوات
  (bash تفاعلي، hermes TUI، npm) تغيّر سلوكها أو ترفض.

## 4. أين نربط HTTP client لـ127.0.0.1:8642

**لا يوجد HTTP client في المشروع**، ولا اعتماديات شبكة في
`build.gradle.kts` (الاعتماديات: Compose BOM، core-ktx،
activity-compose، lifecycle-runtime-ktx، coroutines فقط).

نقاط الربط في UI جاهزة الشكل:

- `ChatCard` (Screens.kt:140): زر الإرسال يضيف رداً ثابتاً — يُستبدل
  بطلب بث (SSE) إلى API Server على `http://127.0.0.1:8642`
  (OpenAI-compatible) وتحديث `state.messages` تدريجياً.
- `ModelAndToolsCard` (Screens.kt:226): اختيار المزوّد (41 + Custom)
  والنموذج ومفتاح API — يُربط بكتابة إعداد Hermes
  (`~/.hermes/config.yaml`/`.env` داخل rootfs أو عبر API) لا بحالة UI.
- `HermesScreen` حالة Gateway و`toggleGateway()`: تُربط بفحص صحة دوري
  (GET على 8642) وبأوامر بدء/إيقاف عبر `ProcessSupervisor`.
- `TasksScreen`/`SkillsScreen`/`GatewaysScreen` في ScreensMore.kt:
  تُربط بـAPI أو بقراءة/كتابة ملفات `~/.hermes` مباشرة من مجلد rootfs
  المشترك (أبسط للذاكرة والمهارات، API للمهام والبوابات).

توصية التنفيذ: كلاس جديد `net/HermesApiClient.kt` بـOkHttp (يدعم SSE
وWebSocket إن احتاج Gateway) أو `HttpURLConnection` إن أردنا صفر
اعتماديات — لكن البث والمهلات وإعادة المحاولة أسهل بكثير بـOkHttp.
ملاحظات:

- `network_security_config.xml` يسمح cleartext لـ`127.0.0.1` و
  `localhost` فقط — جاهز وصحيح لهذا الربط.
- يجب أن يبقى الاستماع داخل Ubuntu على `127.0.0.1` حصراً لا `0.0.0.0`
  حتى لا ينكشف API على شبكة Wi-Fi.
- مفاتيح API: لا تُحفظ في `HermesUiState` ولا في تفضيلات عادية؛
  Keystore من جهة أندرويد، وتُحقن في `~/.hermes/.env` بصلاحيات مقيدة.

## 5. WebView localhost والخدمة الخلفية

### 5.1 WebView (`PreviewScreen`، Screens.kt:353)

حقيقي ويعمل: `AndroidView` + `WebView` بـJavaScript وDOM storage
مفعّلين، بلا جسر JS (قرار أمني صحيح)، والرابط
`http://127.0.0.1:<previewPort>/` بمنافذ جاهزة 3000/5173/8080/8000/8642
+ منفذ يدوي. عيوب متوقعة:

- لا `WebViewClient.onReceivedError`: إن لم يكن الخادم يعمل ظهرت صفحة
  خطأ المتصفح الافتراضية بدل حالة عربية مفهومة مع زر إعادة محاولة.
- إعادة التحميل بحيلة `#<previewReloads>` في `tag` ثم `loadUrl(url)`
  — تعمل، لكن `webView.reload()` أنظف وتحافظ على المسار الحالي داخل
  التطبيق المعاين (حالياً أي إعادة تحميل تعود للجذر `/`).
- لا `onDestroy`/`destroy()` للـWebView عند مغادرة الشاشة — تسريب
  محتمل وعمليات renderer باقية.
- لا معالجة لروابط خارجية/تنزيلات/رفع ملفات؛ مقبول للمعاينة المحلية.
- Next.js dev على الهاتف: HMR عبر WebSocket إلى 127.0.0.1 يعمل عادة،
  لكن إن ربط الخادم على `localhost` (IPv6 ::1) فقط فشل الاتصال —
  السكربت يفرض `--hostname 127.0.0.1` وهذا صحيح.

### 5.2 الخدمة الخلفية (`HermesForegroundService`)

موجود: قناتا إشعارات، `startForeground` بنوع `specialUse` على API 34+،
WakeLock جزئي غير محدد المدة، `START_STICKY`، و`BootReceiver`.
عيوب ومخاطر:

1. `onDestroy()` يطلق `scope.launch { supervisor.stopAll() }` ثم
   `scope.cancel()` فوراً — سباق: الإلغاء قد يقتل الإطلاق قبل تنفيذه،
   فلا تُوقف العملية. `stopAll()` ليست suspend أصلاً؛ استدعها مباشرة.
2. WakeLock يُقتنى دائماً وبلا مهلة من أول إقلاع حتى لو لم يُثبّت
   شيء — استنزاف بطارية وشكاوى. الأصح: اقتناء مشروط بوجود عمل فعلي
   (gateway يعمل/مهمة مجدولة قريبة) كما في DECISIONS.md.
3. لا تحديث لإشعار الخدمة بحالة حقيقية (يبقى «Starting Ubuntu +
   Hermes…» للأبد)، ولا أزرار إيقاف/فتح Terminal في الإشعار.
4. `MainActivity.onCreate` يبدأ الخدمة دائماً حتى قبل التثبيت الأول
   وحتى لو أوقفها المستخدم يدوياً من الإعدادات — لا علم تفضيلات يحكم
   البدء، وإعدادات UI (`backgroundAlways`/`bootStart`) غير مربوطة بها.
5. بدء FGS من `BootReceiver`: مسموح لاستثناء BOOT_COMPLETED على
   أندرويد 12+، لكن بعض OEM (Xiaomi/HyperOS) تؤخر/تمنع؛ يلزم اختبار
   على REDMI Note 15 وإرشاد بطارية/بدء تلقائي في الواجهة.
6. لا طلب فعلي لاستثناء البطارية رغم إذن
   `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` في الـmanifest وإعداد
   `batteryExempt` في UI — الربط مفقود بينهما.

## 6. أخطاء متوقعة مع targetSdk 28 (نكهة direct)

الحالي في `build.gradle.kts`: `compileSdk 35`، `minSdk 26`،
`targetSdk 35`، ولا نكهات (flavors) بعد. عند خفض targetSdk إلى 28
للنكهة الأساسية كما في DECISIONS.md، توقّع:

1. **W^X**: هذا هو سبب الخفض أصلاً — targetSdk 28 يسمح بتنفيذ ملفات
   من `filesDir` (قيود تنفيذ الملفات المكتوبة بدأت targetSdk 29)،
   فيعمل rootfs المنزّل بثنائياته. على أندرويد حديث يبقى SELinux
   مطبقاً؛ اختبر على الجهاز الفعلي لا المحاكي فقط.
2. **نوع FGS**: `foregroundServiceType="specialUse"` وخاصية
   `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` وإذن
   `FOREGROUND_SERVICE_SPECIAL_USE` مفاهيم API 34+. مع targetSdk 28
   على جهاز أندرويد 14+ قد يتجاهل النظام النوع أو يرفض البدء بلا نوع
   صالح حسب إصدار النظام — `startForegroundCompat()` يمرر النوع على
   API 34+ بغض النظر عن targetSdk، وهذا الاتجاه الصحيح، لكنه يحتاج
   تحققاً على جهاز أندرويد 14/15 فعلياً (استثناءات targetSdk القديم
   من متطلبات FGS تتقلص كل إصدار).
3. **إذن الإشعارات**: `POST_NOTIFICATIONS` runtime من API 33، لكن
   سلوكه مرتبط بـtargetSdk: تطبيق targetSdk 28 على أندرويد 13+ قد
   يحصل على الإشعارات مفعّلة افتراضياً أو يُطلب عند أول إشعار.
   `requestNotificationPermissionIfNeeded()` يطلبها صراحة على API 33+
   — آمن في الحالتين، لكن اختبر أن إشعار FGS يظهر فعلاً.
4. **Cleartext**: افتراضياً مسموح عند targetSdk 28، لكن
   `network_security_config.xml` الحالي يقيّده بالـloopback صراحة —
   يبقى سارياً ومطلوباً، لا تحذفه عند الخفض.
5. **التخزين**: targetSdk 28 يعني نموذج تخزين قديم؛ إذن
   `READ_EXTERNAL_STORAGE` (maxSdk 32) قد يمنح وصولاً أوسع مما
   تتوقع واجهة «مشاركة التخزين». bind لـ`/sdcard` يجب أن يبقى
   اختيارياً وبموافقة صريحة كما في تعليق `ProotRunner`.
6. **مكتبات Compose/AndroidX حديثة**: core-ktx 1.15 وCompose BOM
   2024.12 قد يفترضان سلوكيات targetSdk حديثة (edge-to-edge،
   predictive back، إذن الإشعارات) — غالباً تعمل مع 28 لكن تحقق من
   تحذيرات lint `ExpiredTargetSdkVersion` ومن سلوك شريط الحالة مع
   `enableEdgeToEdge()` في `MainActivity`.
7. **التوزيع**: targetSdk 28 يمنع النشر على Google Play عملياً
   (متطلبات target API سنوية) — متسق مع قرار APK مباشر/F-Droid،
   وسيظهر تحذير تثبيت «تطبيق لإصدار أقدم» على بعض الأجهزة.
8. **Phantom process killer** (أندرويد 12+): حد ~32 عملية فرعية
   ينطبق بغض النظر عن targetSdk؛ PRoot + Ubuntu + Hermes + subagents
   قد يتجاوزه فيقتل النظام الشجرة. خفض حد subagents الافتراضي
   ومراقبة عدد العمليات في `ProcessSupervisor` ضروريان.
9. **قيود بدء FGS من الخلفية** (أندرويد 12+): تنطبق على التطبيق
   بغض النظر عن targetSdk في أغلب الحالات؛ مسارات البدء الحالية
   (Activity وBOOT_COMPLETED) ضمن الاستثناءات، لكن أي بدء لاحق من
   Cron/منبه يحتاج مساراً مسموحاً (exact alarm/إشعار ملء شاشة/إلخ).

## 7. ترتيب الدمج المقترح (حسب الاعتماد)

1. ثنائي PRoot في `jniLibs` + `useLegacyPackaging` + إنشاء مجلدات
   bind + `PATH`/`resolv.conf` + تصريف مخرجات العمليات.
2. `RootfsInstaller.install()` الحقيقي: تنزيل Ubuntu Base 24.04 ARM64
   مع استئناف، تحقق SHA-256 بـ`sha256()` الموجودة، استخراج يحفظ
   الروابط الرمزية والصلاحيات، تشغيل `setup-ubuntu.sh` ثم
   `install-hermes.sh` عبر `ProotRunner`، وكتابة `.hermes-installed`
   أخيراً فقط. ربط `Progress` بشريط تقدم `HermesScreen`.
3. تثبيت سكربتات assets داخل rootfs (`hermes-supervisor.sh` إلى
   `/usr/local/bin/`) — لا أحد ينسخها حالياً، و`ProcessSupervisor`
   يفترض وجودها هناك.
4. إصلاح عيوب الخدمة (§5.2) وربط إعدادات UI بها وباستثناء البطارية.
5. `HermesApiClient` لـ8642 + ربط المحادثة والحالة والمزوّد/النموذج.
6. PTY + محاكي طرفية + جلسات تعيش في الخدمة.
7. ربط المهام/المهارات/الذاكرة/البوابات، ثم نكهتا direct/modern.

## 8. ملاحظات صغيرة

- `versionName = "0.1.0-scaffold"` و`abiFilters = arm64-v8a` فقط —
  مناسب للمرحلة، لكن حدّث الاسم عند أول إصدار كامل.
- لا اختبارات وحدة/واجهة في المشروع (`src/test` غير موجود).
- `allowBackup="false"` قرار سليم لحماية مفاتيح `~/.hermes`.
- أيقونة الإشعارات تستخدم موارد نظام (`stat_notify_chat`/
  `stat_sys_download_done`) — استبدلها بأيقونة التطبيق قبل الإصدار.

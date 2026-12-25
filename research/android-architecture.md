# Hermes Android — معمارية تطبيق الأندرويد

> النطاق: هيكل التطبيق الأصلي (Kotlin/Compose) الذي يستضيف Ubuntu/PRoot وHermes.
> لا يغطي هذا الملف جرد ميزات Hermes ولا بناء الـrootfs؛ يفترضهما من تقارير أخرى.
> التاريخ: 2026-12-25. المصادر الرسمية في نهاية الملف.

## 0. القرار الحاكم: نكهتان (flavors) لا نكهة واحدة

القيد الذي يفرض كل شيء آخر هو **W^X**: التطبيقات التي تستهدف Android 10
(API 29) فأعلى لا تستطيع تنفيذ `exec()` على ملفات داخل مجلدها القابل
للكتابة (`filesDir`)، بل فقط الكود الثنائي المضمّن في الـAPK [1].
كل ثنائيات Ubuntu (bash, python, node, apt) تعيش في `filesDir`، لذا:

| النكهة | targetSdk | آلية التنفيذ | التوزيع | المخاطرة |
|---|---|---|---|---|
| `direct` (الأساسية) | **28** | `execve` مباشر من `filesDir` كما تفعل Termux | APK مباشر / F-Droid | لا تصلح لـGoogle Play (يشترط API 36 منذ 31 آب 2026 [2]) |
| `modern` (تجريبية) | **36** | PRoot + مُحمِّل خارجي `libproot-loader.so` في `nativeLibraryDir` عبر `PROOT_LOADER`، فيعترض PRoot كل `execve` للضيف ويحوّله للمُحمِّل الذي يرسم ELF في الذاكرة | Play نظرياً | غير مثبتة على جهاز المستخدم؛ تقارير مجتمعية حديثة تدّعي عملها عند target 35، لكنها ليست ضماناً ولا موافقة سياسة. **شرط قبولها: PoC ناجح على REDMI Note 15** (bash + apt + node + Next.js) قبل أي اعتماد |

ملاحظات:

- `compileSdk = 36` في النكهتين؛ الفرق في `targetSdk` فقط، وكل سلوك
  مشروط بـtarget يُحسم وقت التشغيل بـ`Build.VERSION.SDK_INT` + ثابت
  `BuildConfig.TARGET_SDK`، لا بفروع كود منفصلة.
- `minSdk = 26` (Android 8): قنوات الإشعارات و`startForegroundService`
  متاحة، وCompose مدعوم. أجهزة أقدم لا تستحق كلفة الاختبار لبيئة Ubuntu.
- ABI: `arm64-v8a` فقط في الإصدار الأول. `x86_64` للمحاكي كنكهة تطوير
  اختيارية إن توفر rootfs له. لا `armeabi-v7a` (Ubuntu armhf عبء إضافي).
- المكتبات الأصلية (`libproot.so`, `libproot-loader.so`, `libpty.so`)
  تُحزم في `jniLibs` مع `useLegacyPackaging = true` / `extractNativeLibs`
  حتى تُستخرج إلى `nativeLibraryDir` القابل للتنفيذ، وتُبنى بمحاذاة
  صفحات 16KB (شرط Play للتطبيقات المستهدفة API 35+ [3]).
- بديل مرفوض: حزم كل حزمة Ubuntu كـ`.so` داخل APK (حل Termux المقترح
  لـPlay) — يقتل `apt` والتحديثات، وهو جوهر المنتج.

## 1. هيكل الوحدات

```
:app                Compose UI + Navigation + DI (Hilt أو يدوي خفيف)
:core-model         حالات: InstallState, ServiceState, Task, Session, Port
:core-linux         LinuxEngine: إقلاع PRoot، مشرف عمليات، PTY، جسر Unix socket
:core-service       HermesService (FGS)، BootReceiver، الإشعارات، WakeLock
:core-installer     تنزيل/تحقق/فك/إعداد قابل للاستئناف
:core-secrets       Keystore + DataStore مشفّر
:feature-hermes     شاشة المحادثة/اللوحة
:feature-terminal   xterm.js + جلسات PTY
:feature-preview    معاينة localhost
:feature-tasks      عمليات/مهام Cron/سجلات
:feature-settings   نموذج، مفاتيح، أذونات، بطارية، نسخ احتياطي
```

قاعدة صارمة: **الخدمة تملك العمليات، لا الواجهة.** إغلاق Activity أو
تدوير الشاشة أو قتل عملية الواجهة لا يمسّ جلسات Terminal ولا Gateway.
الواجهة عميل يرتبط (bind) بالخدمة ويشترك في `StateFlow`.

## 2. الشاشات

تنقّل سفلي (BottomBar) بخمس وجهات + معالج أول تشغيل يسبقها:

### 2.1 معالج أول تشغيل (Installer Wizard)
خطوات: ترحيب وشرح الحجم → أذونات (إشعارات، بطارية) → تنزيل rootfs →
فك وإعداد Ubuntu → تثبيت Hermes → إدخال مفتاح API/اختيار نموذج →
فحص صحي (health check) → دخول. كل خطوة تعرض تقدماً حقيقياً (بايتات،
مرحلة، سجل قابل للطي) وزر إيقاف/استئناف. التفاصيل في §7.

### 2.2 Hermes (الوجهة الافتراضية)
- الأفضلية: **واجهة Compose أصلية** تتكلم مع Hermes Gateway/API محلياً
  (`127.0.0.1:<port>` + رمز جلسة) عبر HTTP/WebSocket: محادثة، بث
  ردود، أدوات، جلسات سابقة، حالة Gateway.
- إن لم يكفِ الـAPI لميزة ما (لوحة تحكم ويب مثلاً)، تُفتح صفحة Hermes
  المحلية في WebView **منفصل بلا جسر JS** (انظر §5).
- شريط حالة دائم أعلى الشاشة: حالة الخدمة (يعمل/متوقف/يقلع)، النموذج،
  زر إيقاف طارئ.

### 2.3 Terminal
- جلسات متعددة بتبويبات، كل جلسة PTY حقيقي داخل Ubuntu (bash login).
- xterm.js داخل WebView بأصول مضمّنة محلياً (لا CDN) + صف مفاتيح
  إضافية Compose (Esc, Tab, Ctrl, Alt, أسهم، `|`, `~`...) فوق لوحة
  المفاتيح، لأن IME الأندرويد لا يرسل مفاتيح تحكم.
- الجلسة تعيش في الخدمة: مغادرة الشاشة والعودة تعيد الاتصال بنفس
  الـPTY مع إعادة تشغيل مخزن الإخراج الدائري (ring buffer ~1MB/جلسة).
- إجراءات: جلسة جديدة، لصق، نسخ تحديد، تغيير حجم خط، قتل جلسة.

### 2.4 معاينة localhost
- WebView منفصل تماماً (بلا جسر، بلا أصول التطبيق) يعرض
  `http://127.0.0.1:<port>`.
- مبدّل منافذ: اكتشاف تلقائي للمنافذ المستمعة (قراءة `/proc/net/tcp`
  داخل الضيف عبر الجسر، أو قائمة معروفة 3000/5173/8080/8000 مع فحص
  اتصال) + إدخال يدوي.
- شريط عنوان قابل للتحرير، إعادة تحميل، فتح في المتصفح الخارجي،
  مسح كاش. الروابط الخارجية (`https://…`) تخرج بـIntent للمتصفح
  الافتراضي بدل أن تبقى داخل المعاينة.

### 2.5 المهام والعمليات
- قائمة عمليات الضيف (من المشرف): الاسم، PID الضيف، CPU/ذاكرة تقريبية،
  منذ متى، إيقاف/إعادة تشغيل.
- مهام Hermes Cron: القادمة، آخر تشغيل، نتيجته، تشغيل الآن، تفعيل/تعطيل
  (عبر API Hermes لا بتحليل ملفاته).
- سجلات: Gateway، التثبيت، الخدمة — مع بحث ومشاركة ملف.

### 2.6 الإعدادات
- النموذج والمزوّد ومفاتيح API (§6)، Gateway (قنوات المراسلة)،
  الخلفية (تشغيل دائم/عند الطلب، WakeLock، إقلاع تلقائي)، الأذونات
  وحالتها، التخزين (حجم rootfs، مشاركة `/sdcard`، نسخ احتياطي/تصدير
  `~/.hermes`)، التحديثات (Hermes/rootfs)، حول/تراخيص.

## 3. Foreground Service

### 3.1 النوع: `specialUse` لا `dataSync`
منذ Android 14 (API 34) يجب إعلان نوع لكل FGS وطلب إذنه الخاص إضافة
إلى `FOREGROUND_SERVICE` [4]. الخيارات الواقعية:

- `dataSync`: **مرفوض للخدمة الدائمة** لسببين قاتلين عند target 35+:
  حد 6 ساعات في 24 ساعة ثم `onTimeout()` ويجب الإيقاف [5]، وحظر
  الإطلاق من `BOOT_COMPLETED` [6].
- `remoteMessaging`: يصف Gateway المراسلة جزئياً لكنه لا يصف Terminal
  وخوادم تطوير؛ استعماله لغير غرضه مخاطرة مراجعة.
- `specialUse`: النوع المخصص لما لا تغطيه الأنواع الأخرى، بلا شروط
  تشغيل إضافية، ويتطلب خاصية `<property>` تصف حالة الاستعمال وتُراجع
  في Play Console [4][7]. وهو أيضاً ضمن الأنواع المسموح إطلاقها من
  `BOOT_COMPLETED` عند target 35+ [6]. **هذا هو الاختيار** لخدمة
  `HermesService` الواحدة الدائمة.

```xml
<uses-permission android:name="android.permission.FOREGROUND_SERVICE"/>
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_SPECIAL_USE"/>
<service android:name=".core.service.HermesService"
    android:exported="false"
    android:foregroundServiceType="specialUse">
    <property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE"
        android:value="User-started local Linux environment and AI agent gateway that must keep terminal sessions and local dev servers running while the user is away from the app"/>
</service>
```

- في نكهة `direct` (target 28) تُتجاهل الأنواع عملياً، لكن الإعلان
  نفسه يبقى صالحاً وموحّداً بين النكهتين.
- التنزيلات الطويلة (rootfs/تحديث) تعمل **داخل** نفس الخدمة لا في
  WorkManager FGS من نوع `dataSync`، تجنباً لحد الست ساعات. WorkManager
  يُستخدم فقط لمهام مؤجلة قابلة للانقطاع (فحص تحديث دوري، نسخ
  احتياطي مجدول) [8].
- الإطلاق: من الواجهة دائماً بفعل مستخدم صريح (زر تشغيل/فتح التطبيق
  مع خيار «تشغيل تلقائي»)، لأن target 31+ يحظر بدء FGS من الخلفية إلا
  باستثناءات محددة [9]. الاستثناءات التي نعتمدها: `BOOT_COMPLETED`،
  وإيقاف تحسين البطارية من المستخدم [9].
- `startForeground()` يُستدعى فوراً في `onCreate` قبل أي عمل ثقيل
  (مهلة ثوانٍ وإلا `ForegroundServiceDidNotStartInTimeException` [10])،
  و`START_STICKY` مع إعادة بناء الحالة من القرص عند إعادة الإنشاء.
- إشعار الخدمة الدائم: حالة مختصرة + إجراءات (فتح، Terminal، إيقاف).
  منذ Android 13 يستطيع المستخدم إخفاء إشعار FGS، لكنه يبقى ظاهراً في
  مدير مهام النظام [11] — لا نحاول التحايل على ذلك.

### 3.2 WakeLock
- FGS وحده لا يمنع نوم المعالج عند إطفاء الشاشة؛ `PARTIAL_WAKE_LOCK`
  هو ما يُبقي CPU يعمل [12].
- السياسة: قفل واحد باسم واضح، `setReferenceCounted(false)`، يُقتنى
  فقط عندما توجد عملية ضيف نشطة أو Gateway مفعّل، ويُحرَّر عند الخمول
  الكامل. وضعان في الإعدادات: «ذكي» (افتراضي، كما سبق) و«دائم» (طلب
  صريح من المستخدم مع تحذير بطارية).
- اقتناء بمهلة قصوى متجددة (مثلاً `acquire(30min)` وتجديد مشروط)
  بدل اقتناء مفتوح، حتى لا يعلّق القفل عند خطأ برمجي. تنبيه: Play
  يقيس WakeLock المفرط (ساعتان+ والشاشة مطفأة) كمؤشر جودة من آذار
  2026 [12] — سبب آخر لجعل «الدائم» اختياراً واعياً لا افتراضياً.

### 3.3 استثناء البطارية
- فحص `PowerManager.isIgnoringBatteryOptimizations()`، وطلب الاستثناء
  عبر `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` (يتطلب إذن
  `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`) من شاشة إعدادات مفسِّرة، لا
  عند أول فتح [13].
- الاستثناء يمنح أيضاً إعفاءات مفيدة: بدء FGS من الخلفية [9] وتنبيهات
  دقيقة [14].
- على Xiaomi/Redmi توجد طبقة إضافية (Autostart + Battery saver
  «No restrictions» لكل تطبيق) لا يغطيها الاستثناء القياسي؛ شاشة
  «إعدادات الجهاز» ترشد المستخدم خطوة بخطوة وتتحقق مما يمكن التحقق
  منه برمجياً، مع إقرار صريح أن القتل من OEM لا يمكن منعه برمجياً 100%.

### 3.4 BootReceiver
```xml
<uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED"/>
<receiver android:name=".core.service.BootReceiver" android:exported="true">
    <intent-filter>
        <action android:name="android.intent.action.BOOT_COMPLETED"/>
        <action android:name="android.intent.action.MY_PACKAGE_REPLACED"/>
    </intent-filter>
</receiver>
```
- يبدأ الخدمة فقط إن فعّل المستخدم «التشغيل عند الإقلاع» واكتمل
  التثبيت. نوع `specialUse` مسموح من الإقلاع عند target 35+ بينما
  `dataSync` وغيره محظور [6].
- لا `LOCKED_BOOT_COMPLETED`: الـrootfs في تخزين مشفّر باعتماد
  المستخدم (credential-encrypted) غير متاح قبل أول فتح قفل، فلا معنى
  للبدء قبله.
- أي استثناء عند البدء (قيود OEM/خلفية) يُلتقط ويتحول إلى إشعار
  «اضغط لتشغيل Hermes» بدل انهيار صامت.

### 3.5 إشعارات المهام
- إذن `POST_NOTIFICATIONS` وقت التشغيل منذ Android 13 (API 33)،
  يُطلب عند أول حاجة حقيقية مع شرح [15]. رفضه لا يكسر الخدمة؛ تفقد
  الإشعارات فقط.
- قنوات منفصلة: `service` (منخفضة، دائمة)، `tasks` (اكتمال/فشل مهمة
  Cron أو أمر طويل)، `gateway` (رسائل واردة إن فعّلها المستخدم)،
  `install` (تقدم التثبيت/التحديث).
- مصدر أحداث المهام: جسر الضيف (§4.3) يرسل `notify` إلى الخدمة؛
  لا يملك الضيف وصولاً مباشراً لـNotificationManager. كل إشعار يحمل
  `PendingIntent` يفتح الشاشة ذات الصلة، ولا يحمل أسراراً أو نصوص
  محادثة كاملة افتراضياً.

## 4. طبقة Linux من منظور الأندرويد

### 4.1 الإقلاع والمشرف
- الخدمة تشغّل عملية PRoot واحدة لكل «جلسة نظام» عبر
  `ProcessBuilder` على `nativeLibraryDir/libproot.so` مع
  `PROOT_LOADER` مضبوطاً في نكهة `modern`.
- داخل الضيف مشرف خفيف (سكربت + ملفات حالة، أو supervisord إن ثبت
  خفته) يدير: Gateway، خوادم المشاريع، مهام Cron الخاصة بـHermes.
  لا systemd (لا PID 1 حقيقي).
- حدود واقعية تُعرض للمستخدم بصدق: عمليات فرعية كثيرة قد تصطدم بقيود
  phantom processes منذ Android 12، والذاكرة والحرارة سقف فعلي.

### 4.2 PTY
- JNI صغير (`libpty.so`): `openpty` + `fork` + `exec` لـPRoot، مع
  `TIOCSWINSZ` عند تغيير الحجم وإشارات (`SIGINT` من Ctrl-C في
  xterm.js يمر كبايتات عبر PTY طبيعياً).
- خيوط قراءة لكل جلسة في الخدمة تغذّي ring buffer و`SharedFlow`
  للمشتركين؛ الكتابة من الواجهة عبر واجهة الخدمة المحلية.

### 4.3 جسر Android ↔ Linux
- Unix socket داخل مجلد خاص بالتطبيق يُربط (bind) داخل الضيف في
  `/run/hermes-bridge.sock`، بروتوكول JSON-lines برمز مصادقة لكل جلسة
  نظام، وأوامر قائمة بيضاء فقط: `notify`, `open_url`, `clipboard_set/get`
  (بموافقة إعداد)، `share_file`, `ports_list`, `task_event`.
- كل مدخل من الضيف يُعامل كغير موثوق: تحقق نوع/طول، لا تنفيذ أوامر
  أندرويد عامة، لا Intent حر.

## 5. WebView وxterm.js والجسر الآمن

ثلاثة WebView بثلاثة مستويات ثقة، لا تُخلط أبداً:

| WebView | المحتوى | JS | جسر |
|---|---|---|---|
| Terminal | أصول مضمّنة (xterm.js) عبر `WebViewAssetLoader` على `https://appassets.androidplatform.net` | مفعّل | نعم، مقيد بالأصل |
| Hermes (إن لزم) | `http://127.0.0.1:<port>` لوحة Hermes | مفعّل | **لا** |
| Preview | أي `http://127.0.0.1:<port>` مشروع مستخدم | مفعّل | **لا إطلاقاً** |

- الجسر الموصى به رسمياً هو `WebViewCompat.addWebMessageListener`
  بقواعد أصول مسموحة صريحة؛ `addJavascriptInterface` القديم مكشوف
  لكل إطار بلا تحقق من الأصل [16][17]. نستخدم الأول مع
  `allowedOriginRules = {"https://appassets.androidplatform.net"}`
  ونتحقق من `sourceOrigin` في كل رسالة.
- رسائل Terminal ثنائية الاتجاه لكن ضيقة: `input(bytes)`,
  `resize(cols,rows)`, `output(bytes)` (Base64 أو ArrayBuffer عبر
  قناة رسائل)، `title`, `bell`. لا دوال عامة.
- Cleartext: ممنوع افتراضياً عند target 28+؛ نسمحه فقط لـ`localhost`
  و`127.0.0.1` عبر `network_security_config.xml` بـ`domain-config`
  ضيقة، لا `usesCleartextTraffic=true` عاماً [18].
- إعدادات صارمة: `allowFileAccess=false`،
  `allowUniversalAccessFromFileURLs=false`،
  `javaScriptCanOpenWindowsAutomatically=false`، تنقّل
  `shouldOverrideUrlLoading` بقائمة بيضاء لكل WebView، وروابط خارجية
  إلى المتصفح. محتوى المشروع في Preview غير موثوق بطبيعته (كود
  المستخدم أو تبعياته) — لهذا لا جسر له أبداً [17].

## 6. مفاتيح API والأسرار

- **لا** `EncryptedSharedPreferences`: مكتبة `security-crypto` كلها
  مهملة رسمياً بلا إصدارات لاحقة [19].
- التصميم: مفتاح AES-256-GCM مولّد داخل **Android Keystore**
  (`KeyGenerator` مع مزوّد `AndroidKeyStore`، محاولة StrongBox مع
  تراجع صامت) يشفّر كل سر؛ النص المشفّر + IV في DataStore خاص [20].
  المفتاح نفسه لا يغادر Keystore ولا يُصدَّر.
- التسليم إلى Hermes: عند بدء الخدمة تُكتب الأسرار اللازمة إلى
  `~/.hermes/.env` داخل rootfs بصلاحيات `0600` (أو تُمرَّر بيئياً
  لعملية Gateway)، وتُمحى/تُدوَّر عند تغييرها. إقرار صادق في
  الواجهة: أي عملية داخل الضيف تعمل بنفس UID التطبيق وتستطيع نظرياً
  قراءة الملف؛ Keystore يحمي السر عند السكون وخارج الضيف، لا من
  كود يشغّله المستخدم بنفسه داخل بيئته.
- البصمة/قفل الشاشة: اختياري لحماية **عرض/تصدير** المفاتيح من
  الإعدادات، لا لبدء الخدمة (وإلا انكسر الإقلاع التلقائي وCron).
- لا أسرار في: السجلات، الإشعارات، عناوين URL، أو نسخ احتياطي
  تلقائي (`android:allowBackup=false` أو قواعد استبعاد صريحة
  للـrootfs والأسرار).

## 7. مثبّت أول تشغيل قابل للاستئناف

آلة حالات محفوظة على القرص (JSON + fsync بعد كل انتقال)، تعمل داخل
`HermesService` حتى تنجو من إغلاق الواجهة:

```
NOT_STARTED → DOWNLOADING → VERIFYING → EXTRACTING → CONFIGURING_UBUNTU
→ INSTALLING_HERMES → HEALTH_CHECK → READY        (وأي مرحلة → FAILED(stage,error))
```

- **تنزيل**: HTTP Range واستئناف من آخر بايت مؤكد، إظهار الحجم قبل
  البدء وموافقة صريحة على الشبكة المقيدة (metered)، فحص مساحة حرة
  (الحاجة × 1.5 على الأقل للفك المؤقت).
- **تحقق**: SHA-256 مقابل بيان (manifest) موقّع/مثبّت في التطبيق
  لإصدار rootfs محدد؛ لا «أحدث إصدار» عائماً. فشل التحقق = إعادة
  تنزيل الجزء الفاسد لا قبول صامت.
- **فك**: إلى مجلد مؤقت `rootfs.tmp.<id>` مع حماية من path traversal
  والروابط المطلقة خارج الجذر، الحفاظ على الروابط الرمزية والصلاحيات
  التنفيذية، ثم إعادة تسمية ذرّية إلى `rootfs` عند الاكتمال فقط.
  انقطاع أثناء الفك = حذف المؤقت وإعادة الفك، لا rootfs نصف مكسور.
- **إعداد**: سكربتات idempotent بعلامات إتمام لكل خطوة
  (`~/.hermes-android/stage-<name>.done`) حتى يستأنف الفشل من حيث
  وقف: مستخدم، DNS (`/etc/resolv.conf`)، حزم أساسية، Hermes بإصدار
  مثبّت، فحص صحي (`hermes --version` + طلب نموذج تجريبي اختياري).
- **تحديث/تراجع**: تثبيت الجديد بجانب القديم وتبديل ذرّي، مع إبقاء
  `~/.hermes` وبيانات المستخدم خارج مجلد النظام القابل للاستبدال.
- كل مرحلة قابلة للإيقاف من المستخدم ومن إشعار الخدمة، وتُستأنف
  تلقائياً بعد قتل العملية أو إعادة الإقلاع إن كان التثبيت جارياً.

## 8. الأذونات (الحد الأدنى)

| الإذن | لماذا | متى يُطلب |
|---|---|---|
| `INTERNET`, `ACCESS_NETWORK_STATE` | تنزيل، Gateway، نماذج | Manifest |
| `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_SPECIAL_USE` | الخدمة الدائمة | Manifest |
| `POST_NOTIFICATIONS` | إشعارات مهام/خدمة | أول حاجة، بشرح |
| `WAKE_LOCK` | إبقاء CPU أثناء العمل | Manifest |
| `RECEIVE_BOOT_COMPLETED` | إقلاع تلقائي اختياري | Manifest |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | استثناء بطارية | من الإعدادات فقط |
| تخزين مشترك (`/sdcard`) | مشاركة ملفات اختيارية | SAF (`OpenDocumentTree`) بدل أذونات واسعة؛ لا `MANAGE_EXTERNAL_STORAGE` |
| `RECORD_AUDIO` / كاميرا | صوت/رؤية Hermes إن فُعّلت | عند تفعيل الميزة فقط، وFGS بنوع `microphone`/`camera` منفصل عند الحاجة لا دائماً |

## 9. Google Play وقيود الكود المنزّل وخيارات التوزيع

- سياسة Play: التطبيق الموزّع عبر Play لا يجوز أن ينزّل كوداً تنفيذياً
  (dex/JAR/.so) من مصدر غير Play، والاستثناء للكود داخل VM/مفسّر
  بوصول غير مباشر لـAndroid APIs [21]. تنزيل rootfs فيه ثنائيات ELF
  أصلية + `apt install` + تحديث Hermes الذاتي يقع في قلب المحظور،
  لا في الاستثناء، مهما كان التنفيذ عبر PRoot.
- طبقات إضافية على Play: target 36 إلزامي [2]، إعلان أنواع FGS
  ومراجعة `specialUse` في Play Console [4]، قيود طلب استثناء
  البطارية، ومؤشر WakeLock [12].
- **الخلاصة الصريحة: النسخة الكاملة لا تُبنى على Play.** خيارات
  التوزيع مرتبة بالأفضلية:
  1. **APK مباشر** (GitHub Releases) بتوقيع ثابت وبصمة منشورة
     وتحديث داخل التطبيق بموافقة مستخدم — النكهة `direct` target 28.
  2. **F-Droid**: مناسب لفلسفة target 28 (كما Termux)، مع مراجعة
     anti-features محتملة (تنزيل ثنائيات، خدمات غير حرة للمزوّدين).
  3. **Play بنسخة مخففة** (إن لزم حضور): واجهة + Terminal بحزم
     مضمّنة في APK فقط، بلا apt/rootfs منزّل — منتج مختلف أضعف،
     قرار تسويقي لا تقني، ولا يُبنى إلا بطلب صريح.
- نكهة `modern` target 36 تبقى رهاناً تقنياً (PROOT_LOADER) حتى لو
  نجح PoC؛ نجاح التنفيذ لا يعني قبول السياسة.

## 10. اختبارات قبول معمارية (على جهاز حقيقي)

1. تثبيت نظيف → جاهز دون تدخل، مع قتل التطبيق في كل مرحلة واستئناف.
2. Next.js dev على 3000 يظهر في Preview ويبقى بعد إطفاء الشاشة ساعة.
3. Terminal: جلسة تبقى بعد إغلاق الواجهة وإعادة فتحها؛ Ctrl-C يعمل.
4. إعادة إقلاع الجهاز → الخدمة تعود (إن فُعّلت) وGateway يستأنف.
5. قتل OEM: 24 ساعة خلفية على REDMI Note 15 مع/بدون استثناء بطارية
   وAutostart، وتوثيق النتيجة كما هي.
6. رفض كل إذن على حدة → تدهور رشيق لا انهيار.
7. نكهة `modern`: نفس 1–4 أو تُحذف النكهة.

## المصادر الرسمية

1. W^X / تنفيذ من مجلد التطبيق — https://developer.android.com/privacy-and-security/security-best-practices
2. متطلبات target API في Play — https://support.google.com/googleplay/android-developer/answer/11926878?hl=en-GB
3. صفحات ذاكرة 16KB — https://developer.android.com/guide/practices/page-sizes
4. أنواع Foreground Service — https://developer.android.com/develop/background-work/services/fgs/service-types
5. مهلات FGS (dataSync ‏6 ساعات) — https://developer.android.com/develop/background-work/services/fgs/timeout
6. قيود BOOT_COMPLETED عند Android 15 — https://developer.android.com/about/versions/15/changes/foreground-service-types
7. إعلان FGS وخاصية specialUse — https://developer.android.com/develop/background-work/services/fgs/declare
8. عمال WorkManager طويلو التشغيل — https://developer.android.com/develop/background-work/background-tasks/persistent/how-to/long-running
9. قيود بدء FGS من الخلفية واستثناءاتها — https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start
10. إطلاق FGS ومهلة startForeground — https://developer.android.com/develop/background-work/services/fgs/launch
11. إشعارات FGS القابلة للإخفاء ومدير المهام — https://developer.android.com/about/versions/13/behavior-changes-all#prefetch-job-handling
12. WakeLock مقابل FGS ومؤشر الإفراط — https://developer.android.com/blog/posts/battery-technical-quality-enforcement-is-here-how-to-optimize-common-wake-lock-use-cases
13. PowerManager واستثناء البطارية — https://developer.android.com/reference/android/os/PowerManager.html#PARTIAL_WAKE_LOCK
14. التنبيهات الدقيقة واستثناءاتها — https://developer.android.com/about/versions/14/changes/schedule-exact-alarms
15. إذن إشعارات Android 13 — https://developer.android.com/develop/ui/compose/notifications/notification-permission
16. جسور JS الحديثة addWebMessageListener — https://developer.android.com/develop/ui/views/layout/webapps/native-api-access-jsbridge
17. مخاطر جسور WebView — https://developer.android.com/privacy-and-security/risks/insecure-webview-native-bridges
18. إعداد أمان الشبكة وcleartext — https://developer.android.com/privacy-and-security/security-config
19. إهمال security-crypto — https://developer.android.com/privacy-and-security/cryptography
20. نظام Android Keystore — https://developer.android.com/privacy-and-security/keystore?ref=docs.idemeum.com
21. سياسة Play: الكود التنفيذي المنزّل — https://support.google.com/googleplay/android-developer/answer/16559646?hl=en-GB

مرجع مجتمعي واحد (لا رسمي): Termux وAndroid 10 وسبب بقائه على
target 28 — https://github.com/termux/termux-packages/wiki/Termux-and-Android-10/3e8102ecd05c4954d67971ff2b508f32900265f7

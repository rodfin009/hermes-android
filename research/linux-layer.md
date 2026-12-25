# طبقة Linux بدون Root — تحقق تقني وقرارات موصى بها

تاريخ البحث: 2026-12-25. النطاق: تنفيذ خطة `PLAN.md` على أندرويد عادي غير مروّت،
مع تركيز على جهاز ARM64 مثل REDMI Note 15، وUbuntu userland، وNode/Next.js.

## الخلاصة التنفيذية

1. **القرار الأساسي: PRoot + Ubuntu Base ARM64** هو الطريق الوحيد العملي والقابل
   للتوزيع كتطبيق عادي بدون Root على عموم الأجهزة. يعطي Ubuntu حقيقياً من جهة
   الـuserland: `glibc` و`apt/dpkg` وbash وPython وNode وحزم ARM64، لكنه لا يعطي
   نواة Linux منفصلة ولا عزلاً أمنياً حقيقياً؛ كل العمليات تعمل بـUID التطبيق
   نفسه وتحت نواة أندرويد وSELinux وseccomp.
2. **chroot الحقيقي وmount namespaces غير متاحين** لتطبيق `untrusted_app` عادي:
   يحتاجان صلاحيات مثل `CAP_SYS_CHROOT`/`CAP_SYS_ADMIN` أو user namespace، وهي
   غير ممنوحة عادة في أندرويد الاستهلاكي. لا تبنِ المعمارية عليها.
3. **AVF/pKVM هو الحل «الحقيقي» الوحيد** (VM بنواة ضيف)، لكنه مقيد بأجهزة
   مختارة وبمكوّنات نظام/صلاحيات مميزة، وليس API عاماً مضموناً لتطبيق طرف ثالث
   لتشغيل Ubuntu خاص به. يصلح كمسار مستقبلي اختياري عند توفره، لا كأساس.
4. **W^X لا يمنع المشروع إذا صُمم صح**: عند `targetSdk >= 29` لا يمكن
   `execve()` لملفات داخل `filesDir`، لكن PRoot وloader الخاص به يمكن تضمينهما
   في APK كـ`libproot.so` و`libproot-loader.so` داخل `jniLibs/arm64-v8a` ليُستخرجا
   إلى `nativeLibraryDir` القابل للتنفيذ، ويقوم loader بتحميل ELF الضيف في
   الذاكرة بدل `execve()` مباشر لملف rootfs. هذا يحتاج بناء PRoot مهيأ لأندرويد
   (يفضل فرع Termux) واختباراً على الجهاز، لا نسخ ثنائي Linux عام.
5. **Next.js على localhost ممكن تقنياً** لأن شبكة الضيف هي شبكة التطبيق نفسها:
   خادم يستمع على `127.0.0.1:3000` داخل PRoot يراه WebView/المتصفح على الهاتف.
   Linux glibc ARM64 منصة مدعومة رسمياً لـTurbopack/SWC في Next.js الحديث، بشرط
   تثبيت `node_modules` داخل Ubuntu نفسه حتى تأتي الثنائيات
   `@next/swc-linux-arm64-gnu` وغيرها صحيحة. الخطر ليس ARM64 بحد ذاته، بل
   ptrace/مراقبة الملفات/عدد العمليات/الذاكرة وحزم native بلا بناء ARM64.
6. **لا systemd كـPID 1 ولا Docker حقيقي** داخل PRoot. البديل: مشرف عمليات
   خفيف خاص بالتطبيق (Kotlin Foreground Service + مشرف داخل Ubuntu مثل
   supervisord أو سكربتات مدروسة)، وHermes Cron/Gateway بدل cron/systemd timers،
   وOCI rootfs بدون daemon أو Docker بعيد عند الحاجة الحقيقية للحاويات.
7. **التوزيع**: تنزيل rootfs وحزم `apt/npm` تنفيذية بعد التثبيت يتعارض على
   الأرجح مع سياسة Google Play الخاصة بتنزيل executable code، حتى لو كان
   targetSdk حديثاً وW^X محلولاً. خطط من البداية لتوزيع APK مباشر/F-Droid،
   واعتبر Play احتمالاً يحتاج مراجعة سياسة وربما رفضاً.

---

## 1. مقارنة البدائل بدون Root

| البديل | ما يعطيه | لماذا ينجح/يفشل هنا | الحكم |
|---|---|---|---|
| **PRoot** | chroot وbind mounts وbinfmt بصورة user-space عبر `ptrace` وإعادة كتابة المسارات، بدون صلاحيات | يعمل كعملية عادية بـUID التطبيق؛ الأداء أقل في الأعمال كثيفة syscalls، وبعض syscalls/المزايا تفشل أو تُحاكى | **الأساس الموصى به** |
| **chroot/mount حقيقي** | جذر وmounts نووية حقيقية | يحتاج قدرات نووية غير متاحة لتطبيق عادي؛ SELinux/seccomp يمنعان | مرفوض |
| **user+mount namespaces** | عزل أقرب للحاويات وroot ظاهري داخل namespace | أندرويد الاستهلاكي لا يتيحها عموماً لـ`untrusted_app`؛ تختلف حسب OEM/النواة | لا تعتمد عليها؛ اختبر كتحسين اختياري فقط |
| **AVF/pKVM** | VM حقيقية بنواة ضيف، إمكان systemd/Docker داخل الضيف نظرياً | أجهزة مختارة، Terminal رسمي Debian على أجهزة مدعومة، وصلاحيات/تكامل نظام للـVM المخصصة | مسار مستقبلي/كشف قدرة فقط |
| **Termux userland فقط** | حزم Bionic مهيأة لأندرويد، أداء جيد | ليس Ubuntu/glibc؛ مشاكل توافق حزم Linux وNext native أكبر | لا يحقق مطلب Ubuntu |
| **محاكاة QEMU كاملة** | نظام كامل بنواة ضيف | بطء شديد واستهلاك بطارية/ذاكرة، وتعقيد شبكة وتخزين | مرفوض للاستخدام اليومي |
| **خادم بعيد** | Linux كامل حقيقي | يحتاج شبكة وحساباً وكلفة، وليس «داخل التطبيق» | بديل لمهام Docker/البناء الثقيل فقط |

PRoot يعرّف نفسه رسمياً بأنه تنفيذ user-space لـ`chroot` و`mount --bind` و
`binfmt_misc` دون صلاحيات، ويعتمد على `ptrace`. هذا بالضبط سبب ملاءمته وحدوده:
لا توجد namespaces نووية جديدة، ولا فصل UID، ولا حماية من كود ضيف خبيث يصل إلى
ما يستطيع التطبيق نفسه الوصول إليه.

### ملاحظة أمنية مهمة

PRoot **ليس sandbox أمنياً**. خيار `-0` يجعل العملية ترى نفسها root داخل
الضيف، لكنه لا يمنح root حقيقياً على أندرويد. بالمقابل، أي سكربت داخل Ubuntu
يعمل بصلاحيات تطبيقنا: يستطيع قراءة ما نربطه له، واستخدام الشبكة، واستهلاك
الموارد. لذلك:

- اربط أقل ما يمكن: rootfs، مجلد مشاريع مخصص، وربما مجلد مشاركة اختياري.
- لا تربط `/data/data/<package>` كاملاً ولا مجلد مفاتيح Android Keystore.
- مفاتيح API لا توضع في rootfs إلا عند الضرورة وبأذونات ضيقة؛ الأفضل جسر من
  التطبيق يمررها لعملية Hermes فقط وقت التشغيل، مع إدراك أن عملية بنفس UID قد
  تقرأ ذاكرة/بيئة عمليات شقيقة في ظروف معينة، فهذا تقليل خطر لا عزل مطلق.
- حذّر المستخدم أن تثبيت حزم/سكربتات غير موثوقة داخل Ubuntu يعادل تشغيلها
  بصلاحيات التطبيق.

## 2. مصدر Ubuntu rootfs الرسمي والبصمات

### المصدر الموصى به

استخدم **Ubuntu Base** الرسمي من Canonical على `cdimage.ubuntu.com`، لا صور
Andronix/UserLAnd/proot-distro المعدلة، حتى تكون سلسلة الثقة واضحة:

- فهرس الإصدارات: <https://cdimage.ubuntu.com/ubuntu-base/releases/>
- Ubuntu Base 24.04.5:
  <https://cdimage.ubuntu.com/ubuntu-base/releases/24.04.5/release/>
- بصماته:
  <https://cdimage.ubuntu.com/ubuntu-base/releases/24.04.5/release/SHA256SUMS>
- Ubuntu Base 26.04.1 LTS:
  <https://cdimage.ubuntu.com/ubuntu-base/releases/26.04.1/release/>
- بصماته:
  <https://cdimage.ubuntu.com/ubuntu-base/releases/26.04.1/release/SHA256SUMS>

تم التحقق من الصفحات والبصمات بتاريخ 2026-12-25:

| الإصدار | الملف ARM64 | الحجم التقريبي في الفهرس | SHA-256 |
|---|---|---:|---|
| 24.04.5 | `ubuntu-base-24.04.5-base-arm64.tar.gz` | 29 MB | `a91d5a93010193712d346d761372b7c9db6dfcf093893161c64ca107f05914f2` |
| 26.04.1 | `ubuntu-base-26.04.1-base-arm64.tar.gz` | 33 MB | `5a1906794ced63a71a8119c3f211ef5f0bbe0a243001b4bbd41fdf80c5b219fd` |

كل مجلد إصدار يحتوي أيضاً `SHA256SUMS.gpg`. التطبيق يجب أن يثبّت في كوده:
رابط إصدار محدد لا `current`، واسم الملف، وبصمة SHA-256 المتوقعة. لا يثق
ببصمة ينزّلها من نفس الخادم وقت التثبيت وحده؛ البصمة المثبتة في APK هي مرجع
الثقة، وتوقيع GPG تحقق إضافي عند بناء الإصدار.

### أي إصدار نبدأ به؟

**ابدأ بـ24.04.5 LTS لإثبات المفهوم والإصدار الأول**، واختبر 26.04.1 بالتوازي:

- 24.04 أنضج من جهة توافق Hermes وPython وNode وحزم native، ووثائق/حلول
  PRoot حوله أكثر.
- 26.04.1 أحدث LTS ويعطي عمر دعم أطول وحزماً أحدث، لكنه قد يجلب تغييرات
  glibc/Python/apt تكسر مثبّت Hermes أو إضافات native.
- لا تجعل الترقية داخل rootfs من 24.04 إلى 26.04 مساراً افتراضياً؛ الأفضل
  rootfs جديد وترحيل `~/.hermes` والمشاريع، مع إبقاء القديم للرجوع.

Ubuntu Base صورة دنيا، لا نظاماً جاهزاً للاستخدام: بعد الفك ستحتاج على الأقل
إعداد `resolv.conf` و`hosts` ومصادر apt لمعمارية arm64 (`ports.ubuntu.com`)
ومستخدم/منزل و`ca-certificates` و`curl` و`git` وPython وNode وأدوات بناء
حسب الحاجة. حجم 29 MB مضغوطاً سيتضخم كثيراً بعد apt وHermes وNode؛ خطط
لمساحة أولية بعدة GB وفحص مساحة قبل البدء.

### فك الأرشيف بأمان

- تحقق SHA-256 قبل الفك، وارفض أي اختلاف.
- فك في مجلد مؤقت داخل `filesDir` ثم انقل ذرياً إلى `rootfs/` بعد نجاح
  الإعداد، حتى لا يترك فشل الشبكة نظاماً نصف مثبت يبدو صالحاً.
- عالج الروابط الصلبة: أنظمة ملفات أندرويد/SELinux قد تمنع hard links داخل
  بيانات التطبيق؛ PRoot يوفر `--link2symlink` لهذا الغرض، ويجب اختباره مع
  dpkg/apt لأن كسر الروابط الصلبة يظهر متأخراً.
- امنع path traversal في أي أرشيف إضافي (rootfs أو نسخ احتياطية): لا مسارات
  مطلقة ولا `../` خارج مجلد الهدف، ولا اتباع symlinks عند الفك.
- لا تفك rootfs على `/sdcard`: بطء، قيود أذونات/تنفيذ، ومشاكل case وsymlinks.
  التخزين الداخلي الخاص هو المكان الصحيح؛ شارك مجلد مشاريع منفصلاً عند الحاجة.

## 3. تضمين PRoot في APK: البناء وW^X وtargetSdk

### قاعدة W^X

وثائق أندرويد الرسمية: التطبيقات غير الموثوقة التي تستهدف Android 10
(API 29) أو أعلى لا تستطيع `exec()` لملفات داخل مجلدها المنزلي القابل
للكتابة؛ يجب أن يكون الكود الثنائي مضمّناً في APK. عملياً:

- `filesDir/rootfs/usr/bin/bash` لا يمكن تنفيذه مباشرة عند targetSdk حديث،
  و`chmod +x` لا يحل المشكلة.
- الملفات المضمّنة في APK والمستخرجة إلى `nativeLibraryDir` يمكن تنفيذها.
- `dlopen()`/`mmap(PROT_EXEC)` ليستا نفس `execve()`؛ لهذا يستطيع loader
  مضمّن تحميل ELF الضيف ومكتباته في الذاكرة.

### التصميم الموصى به

```text
app/src/main/jniLibs/arm64-v8a/
  libproot.so          # PRoot نفسه كملف تنفيذي ELF، رغم امتداد .so
  libproot-loader.so   # loader الضيف، ملف تنفيذي ELF صغير
```

- فعّل استخراج المكتبات الأصلية إلى ملفات حقيقية:
  `android:extractNativeLibs="true"` و/أو
  `packaging { jniLibs { useLegacyPackaging = true } }` حسب AGP، وتحقق في
  APK النهائي أن الملفين موجودان فعلاً في `nativeLibraryDir` على الجهاز.
- شغّل من Kotlin عبر `ProcessBuilder` لمسار
  `${applicationInfo.nativeLibraryDir}/libproot.so`.
- مرّر `PROOT_LOADER=${nativeLibraryDir}/libproot-loader.so` حتى لا يحاول
  PRoot استخراج loader مضمّن إلى مجلد مؤقت قابل للكتابة ثم يصطدم بـW^X.
- عيّن `PROOT_TMP_DIR` داخل `filesDir`، و`HOME` و`TMPDIR` داخل الضيف، وبيئة
  نظيفة لا ترث متغيرات أندرويد عشوائياً.
- ادعم `arm64-v8a` فقط في البداية. دعم x86_64 للمحاكي اختياري ويضاعف
  الاختبار؛ دعم armhf/loader32 لا حاجة له إذا كان rootfs ARM64 فقط.
- انتبه لمحاذاة صفحات 16 KB في أجهزة أندرويد الحديثة: ابنِ بـNDK حديث وتحقق
  من `PT_LOAD` alignment للثنائيات المضمّنة، واختبر على جهاز 16 KB إن أمكن.

### أي PRoot نبني؟

لا تستخدم ثنائي PRoot عاماً من توزيعة Linux؛ غالباً سيفشل بسبب Bionic/glibc
وseccomp وSELinux. الخيارات مرتبة:

1. **فرع Termux من PRoot** (`termux/proot`) مع رقعه لأندرويد: link2symlink،
   sysvipc، معالجة syscalls محجوبة، وloader. راجع كل رقعة ووثّق commit.
2. PRoot upstream (`proot-me/proot`) مع رقعنا الخاصة لأندرويد، إن أردنا تقليل
   الاعتماد على فرع Termux؛ كلفة صيانة أعلى.
3. ثنائي جاهز من مشروع آخر: مرفوض للإصدار ما لم تكن مصادره وبناؤه قابلين
   للتدقيق وإعادة الإنتاج؛ خطر أمني وترخيصي.

ابنِ PRoot و`talloc` بـAndroid NDK لـ`aarch64-linux-android`، ويفضل ربط
`talloc` ساكناً حتى لا نضطر لتضمين مكتبات إضافية بأسماء soname معقدة. سجّل:
commit المصدر، إصدار NDK، أوامر البناء، وبصمات الناتج. اختبر من عملية
التطبيق نفسها لا من `adb shell`/`run-as`، لأن سياق SELinux مختلف وقد يعطي
نجاحاً كاذباً.

### targetSdk: حديث أم 28؟

| الخيار | المزايا | العيوب |
|---|---|---|
| **targetSdk حديث (35/36) + loader** | متوافق مع متطلبات المنصات الحديثة وscoped storage وأذونات الإشعارات/FGS الحديثة؛ عمر أطول | تعقيد loader/seccomp، وPlay policy ما تزال مشكلة بسبب تنزيل rootfs/apt |
| targetSdk 28 | `execve()` من بيانات التطبيق يعمل على أجهزة كثيرة؛ أبسط، وهو طريق Termux F-Droid | غير مؤهل لPlay، سلوك تخزين/أذونات قديم، خطر حظر تثبيت مستقبلي وبعض OEM تمنع رغم ذلك |

**التوصية:** targetSdk حديث من البداية مع loader، لأن إعادة البناء لاحقاً من
28 إلى حديث أصعب من حل W^X الآن. لكن لا تدّعِ أن هذا يجعل التطبيق مقبولاً في
Google Play: سياسة Play تمنع تنزيل executable code من خارج Play، واستثناء
المفسرات/VM لا يغطي بوضوح تنزيل Ubuntu و`apt install` لثنائيات native.
التوزيع المباشر/F-Droid هو الافتراض الواقعي، وأي محاولة Play تحتاج مراجعة
منفصلة وربما نسخة مخففة بلا تنزيل كود.

## 4. تراخيص PRoot وUbuntu وما يترتب عليها

هذه ليست استشارة قانونية؛ مراجعة محامٍ/مسؤول تراخيص مطلوبة قبل توزيع عام.

### PRoot: GPL-2.0-or-later

- مشروع PRoot يعلن `SPDX-License-Identifier: GPL-2.0-or-later`.
- عند توزيع APK يحتوي ثنائي PRoot، يجب الامتثال لـGPLv2: إشعارات حقوق
  النشر والترخيص، و**المصدر المقابل الكامل** للثنائي الموزع بما فيه رقعنا
  وسكربتات البناء، أو عرض مكتوب صالح وفق شروط الترخيص. عملياً: انشر مستودع
  مصدر PRoot المعدل وخطوات بنائه، وضع داخل التطبيق صفحة «تراخيص ومصادر»
  تربط به وتصف commit المستخدم.
- إبقاء PRoot عملية منفصلة تُستدعى كبرنامج مستقل، لا مكتبة مرتبطة داخل كود
  التطبيق المغلق، يقلل خطر امتداد copyleft إلى بقية التطبيق، لكنه لا يلغي
  التزامات توزيع PRoot نفسه. لا تربطه JNI داخل عملية التطبيق دون مراجعة.
- `talloc` عادة LGPL؛ إذا رُبط ساكناً، راجع متطلبات إعادة الربط/المصدر
  والإشعارات الخاصة به.
- رقع Termux ومكوناتها قد تحمل GPL أيضاً؛ جرد كل مكوّن منسوخ، لا تفترض أن
  «مفتوح المصدر» يعني بلا شروط.

### Ubuntu وCanonical

سياسة الملكية الفكرية لCanonical تسمح بإعادة توزيع Ubuntu غير المعدل، وتقيّد
إعادة توزيع النسخ المعدلة المرتبطة بعلامات Ubuntu؛ التعديل للاستخدام الشخصي/
الداخلي مسموح، والعلامات التجارية تحتاج إذناً. التصميم الأسلم:

- نزّل Ubuntu Base **غير المعدل** من Canonical عند أول تشغيل وتحقق ببصمته؛
  التعديلات تحدث محلياً على جهاز المستخدم بعد التنزيل.
- لا تبع/توزع rootfs معدلاً جاهزاً باسم Ubuntu أو بشعاراتها دون إذن/مراجعة.
- استخدم اسم Ubuntu وصفياً بصدق («يشغّل Ubuntu Base الرسمي») دون إيحاء
  باعتماد Canonical، وتجنب شعار Ubuntu في أيقونة/تسويق التطبيق.
- حزم Ubuntu الفردية لها تراخيصها؛ التنزيل من مستودعات Ubuntu يبقي سلسلة
  التوزيع عند Canonical/المرايا. إذا استضفنا مرآة أو حزماً مجمعة بأنفسنا،
  تظهر التزامات مصدر GPL وغيرها لكل حزمة.

## 5. Phantom process killer والخلفية الدائمة

منذ Android 12، يراقب النظام العمليات الفرعية «الشبحية» التي يطلقها التطبيق
خارج مكونات Android المعروفة، وقد يقتلها عند تجاوز حد افتراضي قدره **32 عملية**
أو عند استهلاك CPU مفرط في الخلفية، وغالباً يظهر ذلك كـSIGKILL/signal 9.
هذا خطر مباشر على Hermes Gateway وNext dev و`npm install`، لأن كلاً منها
يفرّع عمالاً كثيرين، وPRoot نفسه يضيف عملية تتبع لكل عملية ضيف تقريباً.

### التخفيف داخل التطبيق

- Foreground Service بنوع `specialUse` مع تبرير واضح في manifest، لا
  `dataSync` لعمل دائم: أندرويد 15 يحد `dataSync` بست ساعات في 24 ساعة عند
  استهدافه. إشعار دائم يبين حالة Linux/Hermes والمهام.
- WakeLock جزئي عند وجود عمل فعلي فقط، وطلب استثناء تحسين البطارية بإرشاد
  المستخدم، وBootReceiver لإعادة التشغيل بعد الإقلاع/فتح القفل.
- قلّل عدد العمليات: مشرف واحد، حدود عمال Node/Next، إيقاف telemetry، تجنب
  تشغيل Hermes وNext وbuilds ثقيلة معاً افتراضياً، وإعادة تدوير العمال.
- اجعل كل خدمة قابلة للاستئناف بعد SIGKILL: حالة على القرص، منافذ يعاد
  اكتشافها، سجلات، وعدم افتراض أن عملية فرعية ستبقى حية.
- راقب موت العمليات من Kotlin وأعد تشغيل الخدمات الأساسية بتراجع زمني، مع
  إشعار عند تكرار القتل بدل حلقة إعادة تشغيل تستنزف البطارية.

### ما لا يستطيع التطبيق فعله وحده

لا توجد API عامة لتعطيل phantom killer من داخل التطبيق. على Android 14+
يوجد خيار مطور «Disable child process restrictions»، وعلى Android 12/13
توجد أوامر ADB موثقة من مجتمع Termux، لكنها خطوات مستخدم/مطور ولا يجوز
افتراضها. وفّر داخل التطبيق شاشة تشخيص تشرح الخيار حسب إصدار أندرويد، دون
إجبار المستخدم أو ادعاء أن الخلفية مضمونة. اختبر خصوصاً على Xiaomi/Redmi:
إدارة بطارية OEM قد تقتل رغم FGS واستثناء البطارية.

## 6. Node وNext.js على localhost

### لماذا يعمل localhost؟

PRoot لا ينشئ network namespace؛ عمليات الضيف تشارك شبكة التطبيق. خادم Node
يستمع على `127.0.0.1:3000` داخل Ubuntu هو نفسه منفذ الهاتف، فيفتحه WebView
أو متصفح الجهاز. لا حاجة لport forwarding. بالمقابل:

- أي تطبيق آخر على الهاتف قد يصل إلى المنفذ المحلي؛ لا تربط خدمات حساسة
  (Hermes API) على `0.0.0.0`، واستخدم `127.0.0.1` ورمز مصادقة محلياً.
- تعارض المنافذ حقيقي؛ مدير المنافذ في التطبيق يجب أن يفحص ويقترح بديلاً.
- WebView يحتاج سماح cleartext لـ`localhost`/`127.0.0.1` فقط عبر
  network security config ضيق، لا `usesCleartextTraffic=true` عاماً.
- HMR يحتاج WebSocket إلى نفس المنفذ؛ اختبره داخل WebView لا المتصفح فقط.

### تثبيت Node

خياران، اختر واحداً وثبّت إصداره:

1. **ثنائي Node الرسمي `linux-arm64`** من nodejs.org مع التحقق من
   `SHASUMS256.txt` وتوقيعه. تحكم كامل بالإصدار، وتحديث مستقل عن Ubuntu.
   انتبه لمتطلبات glibc/libatomic في الإصدارات الحديثة.
2. حزمة Ubuntu/NodeSource عبر apt. أبسط تكاملاً، لكن إصدار Ubuntu قد يتأخر
   أو يتغير مع ترقية rootfs.

التوصية: Node LTS رسمي مثبت الإصدار داخل `/usr/local` أو `/opt/node`، مع
`corepack` عند الحاجة. لا تستخدم Node الخاص بـTermux/Bionic داخل Ubuntu.

### SWC وTurbopack وARM64

- وثائق Next.js الحديثة تدرج **Linux glibc ARM64** و**Linux musl ARM64**
  ضمن منصات Turbopack ذات native bindings؛ Ubuntu glibc إذن على المسار
  المدعوم، وحزمة SWC المتوقعة هي `@next/swc-linux-arm64-gnu`.
- إذا غابت native bindings، يرجع Next إلى WASM bindings لميزات SWC الأساسية،
  لكن Turbopack لا يعمل عليها؛ الحل الرسمي حينها `next dev --webpack` و
  `next build --webpack` في الإصدارات التي تدعم العلم. في Next 16 أصبح
  Turbopack افتراضياً، وWebpack خيار احتياطي صريح، مع تحذير أن دعم Webpack
  قد يزول في إصدارات مستقبلية، فلا تجعله الحل الوحيد الدائم.
- **لا تنسخ `node_modules` من كمبيوتر x64** إلى الهاتف. ثبّت داخل Ubuntu
  حتى يختار npm/pnpm/yarn optional dependencies الصحيحة. إذا جاء مشروع
  بـlockfile من منصة أخرى، أعد التثبيت النظيف داخل الضيف.
- حزم native أخرى قد تكون نقطة الفشل الحقيقية: `esbuild` و`rollup` و
  `lightningcss` و`sharp` وPrisma engines و`better-sqlite3` وPlaywright
  browsers. لكل منها تحقق من بناء `linux-arm64-gnu`؛ غيابه يعني بناءً من
  المصدر (بطيء/أدوات) أو بديلاً أو تشغيلاً بعيداً.
- مراقبة الملفات: inotify داخل PRoot/على تخزين أندرويد قد لا يصل بموثوقية،
  فيفشل HMR رغم عمل الخادم. وفّر وضع polling اختيارياً
  (`WATCHPACK_POLLING=true` لـWebpack، ومتغيرات Chokidar حسب الأداة) واختبر
  Turbopack وWebpack منفصلين. المشاريع على التخزين الداخلي أسرع وأوثق من
  `/sdcard`.
- الذاكرة والحرارة: حدّد `NODE_OPTIONS=--max-old-space-size=...` حسب RAM
  الجهاز، وقلّل عمال البناء، واعرض تحذيراً قبل `next build` الثقيل. PRoot
  يضيف كلفة ptrace خصوصاً في `npm install` ومسح ملفات كثيرة.

### معيار قبول Next.js

لا يكفي أن يبدأ الخادم. اختبر مشروعاً حقيقياً صغيراً وآخر متوسطاً:
`npm ci` داخل الضيف، `next dev`، فتح `127.0.0.1:3000` في WebView، تعديل ملف
وHMR، `next build`، `next start`، وإعادة تشغيل بعد قتل التطبيق. كرر
Turbopack وWebpack، وسجّل زمن التثبيت/البناء وذروة الذاكرة وعدد العمليات.

## 7. غياب systemd وDocker والبدائل

### systemd

systemd كـPID 1 يحتاج بيئة إقلاع حقيقية وكتابة إلى شجرة cgroup مفوضة وmounts
وخدمات نظام؛ داخل PRoot لا يوجد PID namespace ولا cgroup delegation ولا
صلاحيات mount. حتى لو وُجدت حزمة systemd في rootfs، `systemctl` لن يدير
نظاماً حقيقياً. لا تضع shim يوحي بعكس ذلك إلا لتوافق سكربتات محدود وموثق.

البديل المعماري:

- **Kotlin Foreground Service** هو المشرف الأعلى: يبدأ/يوقف PRoot، يراقب
  العمليات، يعرض الإشعارات، ويعيد التشغيل.
- داخل Ubuntu: supervisord أو runit أو مشرف بسيط خاص بنا لخدمات مثل Hermes
  Gateway وخادم معاينة، مع سجلات وrestart policy وملفات PID.
- جدولة Hermes Cron داخل Hermes نفسه، وWorkManager/AlarmManager من أندرويد
  للمهام التي يجب أن توقظ التطبيق، بدل cron daemon وsystemd timers.
- `dbus` جلسة مستخدم قد يعمل لبعض الأدوات، لكن لا تعتمد على system bus.

### Docker

Docker rootless الحقيقي يحتاج user namespace و`newuidmap/newgidmap` بصلاحيات
setuid/file capabilities ونطاقات subuid/subgid وشبكة user-mode وoverlay أو
fuse-overlayfs وcgroups. هذه الشروط غير متوفرة لتطبيق أندرويد عادي داخل
PRoot؛ تثبيت حزمة docker.io لن يجعل daemon يعمل بموثوقية، ولا ينبغي وعد
المستخدم بذلك.

بدائل عملية:

- **OCI بدون daemon**: سحب طبقات صورة Ubuntu/أي صورة وفكها كrootfs لـPRoot،
  كما يفعل proot-distro الحديث؛ يعطي بيئات جاهزة لا حاويات معزولة.
- **Docker/Podman بعيد** عبر SSH أو API لمهام تحتاج حاويات حقيقية، مع وسم
  واضح في واجهة Hermes أنها بعيدة.
- **AVF VM** على أجهزة مدعومة مستقبلاً إذا أتيح تكامل مشروع، داخلها يمكن
  systemd وربما Docker.
- أدوات بلا daemon مثل `nix` أو بيئات Python/Node معزولة بالمجلدات لاحتياجات
  كثيرة يظنها المستخدم Docker.

## 8. قرارات موصى بها للتنفيذ

1. **المنصة**: `minSdk 26` كحد أدنى مبدئي، `targetSdk` حديث، ABI واحد
   `arm64-v8a`، وتوزيع APK مباشر/F-Droid افتراضياً.
2. **PRoot**: بناء من فرع Termux بcommit مثبت، `libproot.so` +
   `libproot-loader.so` في jniLibs، `PROOT_LOADER`، واستخراج native libs.
3. **Rootfs**: Ubuntu Base 24.04.5 ARM64 الرسمي ببصمة مثبتة في APK، تنزيل
   عند أول تشغيل، فك ذري، `--link2symlink`، binds دنيا، واختبار 26.04.1
   كمسار ترقية لاحق.
4. **الخدمات**: FGS نوع `specialUse` + مشرف Kotlin + مشرف خفيف داخل Ubuntu؛
   لا systemd ولا Docker محلي في الوعود أو الواجهة.
5. **Node/Next**: Node LTS رسمي linux-arm64 مثبت الإصدار، تثبيت تبعيات داخل
   الضيف، Turbopack أولاً وWebpack احتياطياً، polling اختياري لـHMR، وحدود
   ذاكرة/عمال.
6. **العمليات**: صمم على أساس أن SIGKILL سيحدث؛ استئناف تلقائي، حالة دائمة،
   وعدد عمليات منخفض، وشاشة إرشاد phantom killer وبطارية OEM.
7. **التراخيص**: مصدر PRoot المقابل وسكربتات بنائه منشورة، إشعارات داخل
   التطبيق، rootfs غير معدل من Canonical، ولا علامات Ubuntu تسويقية.
8. **الأمن**: PRoot ليس عزلاً؛ binds دنيا، localhost فقط للخدمات الحساسة،
   مصادقة محلية، وتحذير صريح قبل تشغيل سكربتات غير موثوقة.

## 9. مخاطر واختبارات إثبات مفهوم إلزامية

| الخطر | اختبار القبول |
|---|---|
| loader/W^X يفشل على OEM معين | من عملية التطبيق: تشغيل `/bin/bash` و`apt-get update` وبرنامج مترجم داخل الضيف على REDMI Note 15 وأجهزة Samsung/Pixel إن أمكن |
| seccomp يحجب syscalls تحتاجها أدوات | Python وNode وgit وssh وffmpeg وأدوات بناء صغيرة؛ جمع `SIGSYS`/أخطاء PRoot |
| hard links وdpkg | تثبيت/إزالة حزم، `dpkg --audit`، ترقية حزمة، إعادة تشغيل |
| phantom killer | تشغيل Hermes Gateway + Next dev ساعة في الخلفية، عدّ العمليات، ملاحظة signal 9، مع/دون خيار المطور |
| قتل OEM للخلفية | إطفاء الشاشة، إزالة من recents، إعادة إقلاع، استثناء بطارية، اختبار Xiaomi تحديداً |
| Next native/HMR | كما في معيار القبول أعلاه، Turbopack وWebpack |
| الذاكرة والحرارة | `npm ci` و`next build` لمشروع متوسط، قياس RAM وزمن وحرارة وبطارية |
| الشبكة/DNS | apt وnpm وgit clone وHermes API، تبديل Wi-Fi/بيانات، VPN إن وجد |
| التخزين | امتلاء القرص أثناء الفك/apt، انقطاع شبكة، استئناف، نسخ احتياطي واستعادة rootfs |
| التحديثات | تحديث APK مع بقاء rootfs، تحديث PRoot loader، ترقية rootfs وترحيل Hermes |

## 10. مصادر

### رسمية/أولية

- Android Developers، ممارسات الأمان وW^X:
  <https://developer.android.com/privacy-and-security/security-best-practices>
- Android Developers، أنواع Foreground Service:
  <https://developer.android.com/develop/background-work/services/fgs/service-types>
- Android Developers، مهلات Foreground Service:
  <https://developer.android.com/develop/background-work/services/fgs/timeout>
- AOSP، معمارية AVF/pKVM:
  <https://source.android.com/docs/core/virtualization/architecture>
- AOSP، حالات استخدام AVF وبيئة Linux:
  <https://source.android.com/docs/core/virtualization/usecases>
- PRoot upstream:
  <https://github.com/proot-me/proot>
- دليل PRoot في Ubuntu manpages:
  <https://manpages.ubuntu.com/manpages/resolute/man1/proot.1.html>
- Ubuntu Base 24.04.5 وبصماته:
  <https://cdimage.ubuntu.com/ubuntu-base/releases/24.04.5/release/> و
  <https://cdimage.ubuntu.com/ubuntu-base/releases/24.04.5/release/SHA256SUMS>
- Ubuntu Base 26.04.1 وبصماته:
  <https://cdimage.ubuntu.com/ubuntu-base/releases/26.04.1/release/> و
  <https://cdimage.ubuntu.com/ubuntu-base/releases/26.04.1/release/SHA256SUMS>
- سياسة Canonical للملكية الفكرية:
  <https://www.ubuntu.com/about/about-ubuntu/licensing>
- systemd، تفويض cgroup وتشغيله كـPID 1 في حاوية:
  <https://Systemd.io/CGROUP_DELEGATION/>
- Docker، متطلبات rootless mode:
  <https://docs.docker.com/engine/security/rootless>
- Node.js، إصدار LTS وثنائي linux-arm64:
  <https://nodejs.org/en/blog/release/v26.13.0>
- Next.js، ملاحظات Turbopack:
  <https://preview.nextjs.org/blog/next-16-2-turbopack>

### مشاريع ذات صلة/خبرة تنفيذية

- Termux، شرح قيد Android 10 وtargetSdk:
  <https://github.com/termux/termux-packages/wiki/Termux-and-Android-10/a14cf88dd5bb297c6a28ee0182a2381ea27ab56d>
- PRoot-Distro، rootfs/OCI بدون root أو Docker daemon:
  <https://github.com/termux/proot-distro>
- توثيق Andronix لقتل العمليات الشبحية وsignal 9:
  <https://docs.andronix.app/troubleshooting/signal-9>
- دراسات تنفيذية حديثة عن `PROOT_LOADER` وW^X عند targetSdk حديث، تُستخدم
  كدليل عملي يحتاج تحققاً على جهازنا لا كضمان:
  <https://github.com/oonid/pr/blob/HEAD/docs/targetsdk35-compatibility.md> و
  <https://raw.githubusercontent.com/nano-muse/nanoMuse/main/android/deps/build_proot.sh>

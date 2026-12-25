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

## المعمارية المقترحة
```
Android App (Kotlin, minSdk 26+, targetSdk حديث)
├─ UI: Jetpack Compose + WebView داخلي
│   ├─ شاشة Hermes (واجهة ويب محلية تتصل بـ Hermes Gateway/API)
│   ├─ Terminal (xterm.js في WebView أو مكوّن Terminal أصلي)
│   ├─ معاينة localhost (WebView + مبدّل منافذ 3000/5173/8080...)
│   ├─ مدير عمليات/مهام/إشعارات/سجلات
│   └─ إعدادات: نموذج، مفاتيح API (Keystore)، أذونات، بطارية
├─ Foreground Service (نوع خاص/مزامنة بيانات) + WakeLock + BootReceiver
├─ طبقة Linux:
│   ├─ PRoot binary (ARM64) + Ubuntu rootfs (تنزيل أول تشغيل، تحقق SHA256)
│   ├─ bind mounts: /sdcard اختياري، مجلد مشاريع، /tmp مشترك
│   ├─ مشرف عمليات خفيف بدل systemd (supervisord أو سكربت + restart)
│   └─ داخل Ubuntu: apt, git, python, node LTS, ripgrep, ffmpeg
├─ Hermes Agent (تثبيت رسمي داخل Ubuntu، تثبيت إصدار محدد + تحديث اختياري)
│   ├─ hermes gateway (مراسلة + Cron + API محلي)
│   ├─ hermes TUI داخل Terminal
│   └─ بيانات في ~/.hermes داخل rootfs (نسخ احتياطي/تصدير)
└─ جسر أندرويد ↔ Linux: إشعارات، فتح روابط، مشاركة ملفات، حافظة
```

## مراحل التنفيذ
1. بحث وتحقق: جرد ميزات Hermes من مصدره الرسمي، طريقة التثبيت، واجهاته
   (CLI/TUI/Gateway/API/Dashboard)، وتراخيص PRoot/Ubuntu/Termux components.
2. إثبات مفهوم Linux: Ubuntu/PRoot + Node + Next.js hello على localhost
   + Python + apt install، قياس أداء وذاكرة.
3. إثبات Hermes: تثبيت كامل، إعداد نموذج، محادثة، أداة Terminal،
   Cron، Skill، ذاكرة، Gateway واحد على الأقل.
4. هيكل التطبيق: Compose UI، WebView، Terminal، Foreground Service،
   أذونات (إشعارات، بطارية، تخزين اختياري)، BootReceiver.
5. مثبت أول تشغيل: تنزيل rootfs، فك، إعداد Ubuntu، تثبيت Hermes،
   مع شريط تقدم واستئناف عند الفشل وتحقق بصمات.
6. تكامل الميزات واحدة واحدة مقابل قائمة جرد Hermes (لا ميزة منسية)،
   مع وسم ما يعمل محلياً وما يحتاج خدمة بعيدة (Docker/Modal/Daytona).
7. اختبارات: وحدة، تكامل، على جهاز حقيقي، قتل الخلفية، إعادة إقلاع،
   Next.js dev/build، Hermes cron/notification، تحديث، نسخ احتياطي.
8. توقيع APK/AAB، سياسة خصوصية، ملاحظات Play (قيود تنفيذ كود منزّل
   قد تمنع النشر على Play؛ التوزيع المباشر APK/F-Droid أرجح).

## مخاطر رئيسية
- حجم التطبيق/rootfs (مئات MB إلى GBs) ووقت أول تثبيت.
- أداء PRoot في البناءات الكبيرة، وحدود ذاكرة الهاتف وحرارته.
- قتل OEM للخلفية، وقيود أندرويد 12+ على العمليات الفرعية (phantom).
- ثنائيات ARM64 مفقودة لبعض حزم npm/Python.
- مفاتيح API والبوابات: تخزين آمن وعدم تسريبها لسجلات/إشعارات.
- تراخيص: Hermes MIT، PRoot GPL، Ubuntu علامات/حزم — مراجعة قبل توزيع.

## ما يُسلَّم في هذه الجولة
خطة + تقارير وكلاء متوازين + هيكل مشروع واختبارات تحقق، مع تحديد
صريح لما تم اختباره فعلاً وما ينتظر جهازاً حقيقياً. لا ادعاء APK جاهز
قبل بنائه وتجربته على هاتف.

# قرارات نهائية بعد بحث الوكلاء الأربعة (2026-12-25)

1. **Linux**: PRoot (فرع Termux) + Ubuntu Base 24.04 ARM64 الرسمي
   ببصمة SHA-256 مثبّتة. لا Kernel منفصل ولا systemd ولا Docker
   بدون Root؛ Ubuntu كامل كـ userland (glibc/apt/bash/Node/Python).
2. **نكهتان** بسبب W^X: `direct` targetSdk 28 (توزيع APK مباشر/F-Droid،
   الأساسية) و`modern` targetSdk حديث عبر `PROOT_LOADER` تجريبية،
   لا تُعتمد إلا بعد PoC ناجح على REDMI Note 15.
3. **Hermes**: تثبيت لينكس عادي داخل Ubuntu بالمثبّت الرسمي
   `curl -fsSL https://hermesagent.com/install.sh | bash`
   (حزمة Termux الرسمية مكسورة حالياً). تجهيز `libatomic1` مسبقاً.
   تثبيت إصدار محدد، والتحديث اختياري مع snapshot.
4. **الواجهة**: لا تعتمد `hermes dashboard`/`hermes serve` (مهجوران).
   واجهة أندرويد أصلية تتصل بـ Gateway Webapp أو API Server المتوافق
   مع OpenAI على `127.0.0.1:8642`، وTerminal حقيقي لـ TUI/CLI.
5. **الخلفية**: Foreground Service واحدة `specialUse` هي المشرف على
   Gateway وكل العمليات، مع WakeLock مشروط واستثناء بطارية وإرشاد
   Xiaomi/Redmi وBootReceiver. لا ضمان مطلق ضد قتل OEM.
6. **العمليات**: إبقاء العمليات الفرعية تحت حد phantom killer
   (~32)، وخفض subagents الافتراضية للهاتف.
7. **Next.js**: تبعيات تُثبَّت داخل Ubuntu (glibc ARM64)، معاينة
   localhost داخل التطبيق، Webpack وpolling بديلين عند فشل
   Turbopack/HMR.
8. **ما لا يعمل محلياً**: Docker وcomputer-use بدون Root؛
   SSH/Modal/Daytona/Vercel بدائل بعيدة. الصوت/الميكروفون عبر
   جسر أندرويد. Chromium/Whisper/نماذج محلية مشروطة باختبار الجهاز.
9. **التوزيع والتراخيص**: APK مباشر ثم F-Droid أرجح من Play.
   Hermes MIT (يُضمَّن LICENSE)، والتزامات GPL لمصدر PRoot المقابل.
10. **نسخة التطوير**: هذا المستودع عند Muse، وميزاتنا طبقة فوق
    Hermes (انظر DEVELOPMENT.md وFEATURES.md).

التفاصيل والمصادر: `research/hermes-inventory.md`،
`research/linux-layer.md`، `research/android-architecture.md`،
وخطة الاختبار: `tests/TEST-PLAN.md`.

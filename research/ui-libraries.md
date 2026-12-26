# حزم UI/UX شهيرة — Hermes Android (Kotlin + Compose Material3 + RTL عربي)

تاريخ البحث: 2026-12-26. النجوم تقريبية وقت البحث.

## الأيقونات

| الحزمة | الشهرة | الترخيص | الحجم | الدمج Compose | RTL |
|---|---|---|---|---|---|
| **Material Symbols** (Google) | رسمية، آلاف الأيقونات، أنماط Outlined/Rounded/Sharp/Filled + وزن متغير | Apache-2.0 | خط متغير واحد أو Vector لكل أيقونة؛ عبر `com.composables:icons-material-symbols-*-android` | ممتاز، ImageVector/R.drawable | أيقونات اتجاهية تُعكس بـ autoMirrored |
| **Material Icons Extended** | رسمية لكن **مهجورة deprecated** من Google لصالح Symbols | Apache-2.0 | ضخمة (~2000 أيقونة، تضخّم APK وتبطئ البناء) | ممتاز | autoMirrored لبعضها |
| **Lucide** | ~26.7k نجمة، 2000+ أيقونة، معيار shadcn/ui، خطوط نظيفة 24px/2px | ISC | خفيفة، tree-shakable | لا حزمة Android رسمية؛ مجتمع: `io.github.thelacspace:lucide-compose` أو composables icons-lucide | تُعكس يدوياً عند الحاجة |
| **Phosphor** | شهيرة، 6 أوزان لكل أيقونة، لكن لا أيقونات جديدة منذ 2024 | MIT | متوسطة | مجتمع Compose فقط | يدوي |
| **Tabler** | أكبر مجموعة MIT (~5200 outline + 1050 filled) | MIT | كبيرة إن أُخذت كلها؛ R8 يقلّص | `com.composables:icons-tabler-outline-android` أو `io.kontour:tabler-icons-outline` | يدوي |
| **Feather** | أصل Lucide، 287 أيقونة فقط | MIT | خفيفة جداً | compose-icons | يدوي |

الخلاصة: Material Symbols هي الخيار الآمن احترافياً على أندرويد (رسمية، واضحة، متسقة مع Material3)، وLucide أنظف بصرياً بأسلوب عصري (مثل تطبيقات AI الحديثة) لكن حزم Compose مجتمعية. Tabler ضخمة أكثر من الحاجة.

## مكتبات الواجهة والحركات والمحادثة

| المكتبة | الغرض | الشهرة/الترخيص | ملاحظات |
|---|---|---|---|
| **Compose Material3** (رسمية) | الأساس: مكونات، حركات، NavigationBar/Drawer | Apache-2.0 | موجودة أصلاً؛ استغلال كامل لها أولاً |
| **Accompanist** | إضافات Compose | Apache-2.0 | أغلبها صار رسمياً داخل Compose؛ لا حاجة غالباً |
| **Lottie** (Airbnb) | أنيميشن JSON احترافي | ~34k نجمة، Apache-2.0 | `com.airbnb.android:lottie-compose`؛ ممتاز لمؤشرات تفكير/تحميل حية |
| **Coil 3** | صور | ~11k نجمة، Apache-2.0 | `io.coil-kt.coil3:coil-compose`؛ لصور المحادثة/الأفاتار |
| **mikepenz multiplatform-markdown-renderer** | Markdown كامل GFM: جداول، كود، روابط قابلة للضغط، تظليل | ~1.15k نجمة، Apache-2.0، نشطة | `com.mikepenz:multiplatform-markdown-renderer-m3` + `-android`؛ يحل روابط Markdown والكود |
| **Stream Chat / Sendbird UI kits** | مكونات محادثة جاهزة | تجارية/مقيدة | ثقيلة ومربوطة بخدماتهم؛ لا تناسب وكيل محلي |
| **compose-rich-editor** | محرر نص غني | MIT | للإدخال الغني إن احتجنا |

## التوصية النهائية القابلة للتثبيت فوراً

```kotlin
dependencies {
    // أيقونات احترافية واضحة — Material Symbols Rounded (ودودة وعصرية)
    implementation("com.composables:icons-material-symbols-rounded-android:2.2.1")
    implementation("com.composables:icons-material-symbols-outlined-android:2.2.1")
    // Markdown احترافي للمحادثة
    implementation("com.mikepenz:multiplatform-markdown-renderer-android:0.43.0")
    implementation("com.mikepenz:multiplatform-markdown-renderer-m3:0.43.0")
    // أنيميشن حي لمؤشرات التفكير
    implementation("com.airbnb.android:lottie-compose:6.6.0")
    // صور
    implementation("io.coil-kt.coil3:coil-compose:3.1.0")
}
```

- حذف أيقونات مرسومة يدوياً/إيموجي كأيقونات واستبدالها كلها بـ Material Symbols بحجم موحد 24dp ووزن موحد.
- إن أراد رياض أسلوب Lucide الأنظف: `com.composables:icons-lucide-android` بديل مباشر بنفس طريقة الاستخدام.
- تفعيل R8/تقليص الموارد حتى لا تضخّم حزم الأيقونات الـAPK.
- RTL: استخدام autoMirrored للأيقونات الاتجاهية (رجوع/إرسال/أسهم).

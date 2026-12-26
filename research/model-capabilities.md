# قدرات النماذج وتقسيم مهام واجهة Hermes Android

تاريخ المراجعة: 2026-12-26. ملاحظة: حدود الخطط المجانية تتغير وغير منشورة غالباً؛ نعتمد تجربة رياض المعلنة أولاً (DeepSeek سريع/مجاني، Qwen أقوى/أبطأ، Kimi متقلب، Gemini Plus، Claude مجاني محدود) ونصحح بها أي ادعاء تسويقي.

## المقارنة العملية

| النموذج | كود Kotlin/Compose | UI/UX | ملفات كبيرة/ZIP | سرعة/حدود | مهام/بحث عميق | أفضل دور هنا |
|---|---|---|---|---|---|---|
| DeepSeek | قوي جداً بالاستدلال والكود، سياق حتى 1M بحسب مراجعات حديثة | جيد بنظام/جداول/قواعد، أضعف ذوقاً بصرياً من Claude/Gemini | رفع ملفات/كود، لكن ZIP غير مضمون كمشروع كامل؛ الأفضل ملفات مفردة/مقتطفات | الأسرع عند رياض؛ مجاني لكن تقارير حديثة عن حصة يومية غير منشورة | DeepThink + بحث، لا وكيل مهام متكامل | مهندس تنفيذ سريع: تحويل الخطة المعتمدة إلى كود ملف-ملف وإصلاح أخطاء البناء |
| Qwen أحدث (Qwen4-Max إن ظهر) | قوي، Web Dev/artifacts، سياق 1M | قوي خصوصاً توليد واجهات/معاينات ويب ونقل أنماطها | رفع حتى 5 ملفات/20MB بحسب مراجعة حديثة؛ ZIP غير مؤكد | مجاني واسع لكن أبطأ عند رياض، حدود غير منشورة | Deep Research + Web Dev | مصمم/مولّد بدائل بصرية: 2-3 اتجاهات واجهة ومعاينة HTML/Compose مفاهيمية قبل التنفيذ |
| Kimi | قوي بالسياق الطويل والوكيل، Kimi Code مدفوع غالباً | جيد بتحليل لقطات/ملفات وإخراج ملفات | ممتاز ملفات كبيرة ومتعددة، Agent يخرج ZIP، سياق كبير لكن الكامل قد يكون مدفوعاً | مجاني لكن رد متقلب/بطيء عند رياض، اعتمادات | Agent/Deep Research، مهمة واحدة مجاناً غالباً | مدقق سياق كامل احتياطي: مراجعة المشروع كله واكتشاف تعارضات/نواقص، لا مسار حرج زمنياً |
| Gemini Plus | قوي، خصوصاً Android/Google/Material وفهم منظومة Google | قوي بصرياً ومتعدد الوسائط، Canvas | الأفضل رسمياً: ZIP حتى 10 ملفات/100MB، مجلد كود/GitHub حتى 5000 ملف/100MB؛ سياق Plus ‏128K | Plus حدود جيدة وأداء عالٍ عند رياض؛ ليست بلا حدود | Deep Research + مهام/Canvas | قائد بحث وتصميم أولي من الملفات الفعلية: تدقيق ZIP الحالي وخطة نظام تصميم/أيقونات Material |
| Claude مجاني | الأقوى ذوقاً ومراجعة كود/تصميم غالباً، Sonnet/Haiku لا Opus | الأفضل نقداً بصرياً واتساقاً وتفاصيل UX | رفع ملفات/مشاريع، لكن الملفات الكبيرة تستهلك الحد بسرعة | الأضيق: حد 5 ساعات + أسبوعي بلا عدد منشور، لا Claude Code/Research مجاناً | لا بحث عميق/مهام مجدولة مجاناً | معقّب نهائي فقط: حزمة مضغوطة صغيرة (خطة + لقطات + diffs) ورسالة واحدة شاملة للحكم والإصلاحات الحاسمة |

## التقسيم الدقيق بلا تكرار (خط إنتاج متسلسل)

1. **Gemini Plus — التشخيص وخطة النظام (أولاً):** يستلم ZIP الواجهة الحالي من واجهة المهام/Deep Research. مهمته فقط: تدقيق الكود واللقطات، نظام ألوان/خطوط/مسافات، خريطة أيقونات Material Symbols/Lucide، وترتيب الشاشات بمنطق Muse. لا يكتب كوداً كاملاً.
2. **Qwen — البدائل البصرية (بعد خطة Gemini):** يستلم خطة Gemini + لقطات/وصف، لا نفس السؤال. مهمته فقط: توليد اتجاهين/ثلاثة بصريين مختلفين (معاينة ويب/HTML أو وصف Compose دقيق) للمحادثة والقائمة والإعدادات، لاختيار ذوق قبل التنفيذ.
3. **DeepSeek — التنفيذ السريع (بعد اختيار الاتجاه):** يستلم الخطة المعتمدة وملفات Kotlin المفردة واحداً واحداً. مهمته فقط: كتابة/تعديل Compose والأيقونات والحركات وإصلاح أخطاء compile. لا يعيد تصميم الخطة.
4. **Kimi — تدقيق السياق الكامل (بالتوازي غير الحرج):** يستلم نسخة المشروع/الملفات الكبيرة بعد أول تنفيذ. مهمته فقط: فحص التعارضات، ميزات مفقودة، RTL، حالات فارغة/خطأ، واتساق كل الشاشات. لا يولد بدائل ولا يكتب الكود الأساسي.
5. **Claude — التعقيب النهائي الأكبر (أخيراً، رسالة واحدة):** يستلم حزمة صغيرة: الخطة النهائية، لقطات قبل/بعد، ملخص تغييرات Kimi/DeepSeek، وأسئلة حاسمة. مهمته فقط: حكم ذوق/UX شامل وقائمة إصلاحات مرتبة بالأولوية. لا نستهلكه بالتكرارات اليومية.
6. **Muse وفريقه — الدمج والتحقق:** تطبيق التعديلات محلياً، بناء، فحص عدم حذف ميزات، ثم تحديث لرياض. لا مستشار يقرر وحده ولا يعدل مباشرة.

## قواعد منع التكرار

- لا نفس prompt للكل؛ كل مرحلة تستلم مخرجات السابقة وسؤالاً مختلفاً.
- Gemini للبحث/الملفات، Qwen للبدائل، DeepSeek للكود، Kimi للسياق، Claude للحكم النهائي.
- إن تعطل Kimi لا يتوقف الخط؛ إن نفد Claude نؤجل التعقيب ولا نبدله بسؤال عام.
- ZIP الكبير لـGemini/Kimi، ملفات مفردة لـDeepSeek، حزمة صغيرة جداً لـClaude.

## مصادر

- DeepSeek: https://www.reviewramble.com/tools/deepseek ؛ https://digitaltatva.com/deepseek-review/
- Qwen: https://aitoolradar.org/tools/qwen/ ؛ https://aiskillsup-site.pages.dev/ai-tools/qwen/
- Kimi: https://www.kimi.com/en/help/agent/agent-features-and-limits ؛ https://claudegpt.si/news/is-kimi-free-plans-limits
- Gemini: https://support.google.com/gemini/answer/14903178?hl=en-GA&p=code_folder&rd=1&visit_id=639015978797917941-1473231069
- Claude: https://libard.com/blog/claude-free ؛ https://www.datastudios.org/post/claude-free-limits-updated-usage-restrictions-message-caps-and-file-upload-rules

## أرقام البنشمارك (مع تحذير المقارنة)

الأرقام ليست كلها بنفس harness/الجهد؛ أذكر المصدر ونوعه. لا بنشمارك موثوق خاص بـKotlin Compose أو ذوق Android UI؛ أقرب مؤشر تصميم/واجهات هو LMArena WebDev Elo (تفضيل بشر لبناء تطبيقات ويب)، وهو ليس مقياس Compose مباشراً.

| النموذج | برمجة | تصميم/واجهات WebDev Elo | استدلال | سياق طويل |
|---|---|---|---|---|
| DeepSeek V4-Pro | SWE-bench Verified 80.6% وLiveCodeBench 93.5 (بطاقة النموذج/Max)؛ مستقل Epoch SWE 77.6% | 1449 | GPQA Diamond 90.1 بطاقة، 90.9 Epoch؛ AIME mock 96.7 Epoch | سياق 1M؛ MRCR 83.5 بحسب تجميع بطاقة النموذج |
| Qwen4-Max | DeepSWE 1.1 ‏75.7%؛ لا SWE/LiveCode منشور بالمصادر المجمعة | 1736 (xHigh، 2026-12-25)؛ HTML 1741، React 1764، من صورة 1681 | HLE 51.7%؛ AIME mock 100% بحسب تجميع Epoch/LMArena | سياق 1M |
| Kimi K3 | DeepSWE 67.5/68.5 وTerminal-Bench 2.1 ‏88.3 (بطاقة)؛ Vals SWE 93.4/LiveCode 87.2 (harness مختلف، لا يقارن مباشرة) | 1659 | GPQA Diamond 93.5 بطاقة؛ HLE مع أدوات 56.0 | سياق 1M؛ AA-LCR 74.7 بطاقة (وتجميع آخر 88.7، اختلاف إصدار/إعداد) |
| Gemini Plus (Hydrogen بحسب خطط حديثة) | SWE-bench Pro Public 63.5% بتجميع CompareLLM؛ أرقام Pro/Neon الأعلى ليست بالضرورة نموذج Plus | 1605 بتجميع CompareLLM، وتقارير إطلاق 1704؛ اختلاف لقطة/إعداد | GPQA Diamond 85% بتجميع CompareLLM؛ AIME 2025 ‏100% منسوب لعائلة Gemini 4 | سياق Plus الفعلي 128K رغم قدرة عائلة أكبر |
| Claude Sonnet 5.5 مجاني | SWE-Bench Pro V2 ‏95.8% Scale (نسخة/مجموعة مختلفة)، Terminal-Bench 83.15؛ لا SWE Verified منشور بالمصادر | 1771-1773 (xHigh) | GPQA Diamond 95.6 Epoch؛ AIME mock 100% Epoch | سياق حتى 1M لكن حد الاستخدام هو القيد |

### ما تغيره الأرقام في التقسيم

- **التصميم البصري الأولي: Qwen** لا Gemini؛ WebDev ‏1736 أعلى بوضوح من DeepSeek 1449 وKimi 1659 وGemini Plus ~1605-1704، وClaude 1771 محفوظ للنهاية لندرته.
- **تنفيذ الكود المتكرر: DeepSeek**؛ LiveCodeBench 93.5 وSWE قوي وسرعة/مجانية رياض، رغم WebDev المنخفض نسبياً—لذلك لا يقود الذوق.
- **مراجعة المشروع الطويل/الوكيل: Kimi**؛ سياق 1M وTerminal/DeepSWE قويان، لكن بطؤه/تقلبه يجعلانه تدقيقاً غير حرج.
- **Gemini Plus: بحث/ملفات/Material وAndroid** لا قائد تصميم بالأرقام؛ ميزته ZIP/GitHub وDeep Research و128K Plus، فيدقق الملفات والمراجع الرسمية.
- **Claude: الحكم النهائي**؛ أعلى WebDev بين المتاحين 1771 وGPQA 95.6، لكن حد مجاني ضيق.

مصادر أرقام: DeepSeek https://aimap.page/en/benchmarks/model/deepseek-v4-pro/ وhttps://inferencex.semianalysis.com/model/deepseek-v4 ؛ Qwen https://llmbenchmark.ai/models/qwen4-max وhttps://anotherwrapper.com/tools/llm-pricing/kimi-k3/qwen4-max ؛ Kimi https://inferencex.semianalysis.com/model/kimi-k3 وhttps://llmbenchmark.ai/compare/glm-5-1-vs-kimi-k3 ؛ Gemini http://comparellm.ai/compare/gemini-3-8-pro-vs-gemini-4-hydrogen وhttps://anotherwrapper.com/tools/llm-pricing/gemini-3-pro-preview/gemini-4-hydrogen ؛ Claude https://aimap.page/en/benchmarks/model/claude-sonnet-5-5/ وhttps://modelpricewatch.com/models/anthropic-claude-sonnet-5-5/

# 03 — نظام التصميم (`ZOETX Monochrome Obsidian`)

## 1. لوحة الألوان المعتمدة (حرفياً — صفر ألوان زرقاء أو قوس قزح)

تُنقل القيم من `android/app/src/main/java/com/argon/mobile/ui/theme/Theme.kt` و`src/styles/tokens.css` مباشرة إلى `shared-ui/commonMain/.../theme/ArgonTokens.kt` باستخدام `CompositionLocalProvider(LocalArgonColors provides colors)`:

| التوكن | الوضع الداكن (Dark) | الوضع الفاتح (Light) | الاستخدام |
|---|---|---|---|
| `background` | `#050505` | `#FAFAFB` | خلفية التطبيق الأساسية |
| `sidebar` / `input` | `#0B0B0B` | `#F4F4F5` | الشريط الجانبي وحقول الإدخال |
| `panel` | `#131313` | `#FFFFFF` | البطاقات والنوافذ المنبثقة |
| `surface` | `#1B1B1B` | `#EFEFF1` | العناصر الثانوية، الأزرار الهادئة، `kbd` |
| `surfaceHover` | `#222222` | `#E6E6E9` | حالة التحويم والتحديد |
| `border` | `#242424` | `#E2E2E6` | الحدود الدقيقة الافتراضية (`1dp`) |
| `borderStrong` | `#333333` | `#CCCCD2` | حدود التركيز والنوافذ المفتوحة |
| `primary` | `#F2F2F0` | `#141414` | زر الإجراء الرئيسي الوحيد في كل منطقة |
| `onPrimary` | `#050505` | `#FFFFFF` | النص فوق `primary` |
| `text` | `#E8E8E6` | `#18181B` | النص الأساسي |
| `muted` | `#A8A8A4` | `#52525B` | الأوصاف والعناوين الثانوية |
| `subtle` | `#8A8A86` | `#71717A` | التلميحات والاختصارات |
| `danger` | `#F05B52` | `#DC2626` | الأخطاء والتحذيرات الحرجة فقط |

## 2. الخطوط والطباعة (`Typography`)
- **العربي الأساسي:** `IBM Plex Sans Arabic` (`400`, `500`, `600`, `700`) — ننسخ الملفات الموجودة بالفعل في `android/app/src/main/res/font/ibm_plex_sans_arabic_*.ttf` إلى `shared-ui/src/commonMain/composeResources/font/`.
- **اللاتيني والأرقام:** `Plus Jakarta Sans` + تفعيل `fontFeatureSettings = "tnum"` (`tabular-nums`) على كل السرعات والأحجام والمؤقتات والنسب المئوية لمنع اهتزاز الأرقام أثناء التحميل.
- **مقياس Desktop مقابل Android:**
  - `WindowWidthSizeClass.Compact` (هاتف): نفس مقياس Material 3 المريح للمس (`44–48dp` ارتفاع الأهداف).
  - `WindowWidthSizeClass.Expanded` (حاسب): كثافة أدق ومساحات أوسع متزنة (`36–40dp` للأزرار، `13–14sp` للنص، `24sp` للأرقام البارزة).

## 3. قواعد RTL / BiDi الصارمة (مبنية في المكونات لا بالصدفة)
- استخدام `LocalLayoutDirection` (`Rtl` للعربية، `Ltr` للإنجليزية) على جذر التطبيق.
- أي قيمة تقنية (سرعة `2 MB/s`، حجم `1.4 GB`، `IP:Port`، `Ctrl+K`، اسم ملف، `Flow LAN`) تمر إجبارياً عبر المكوّن المشترك `ArgonLtrText(...)` / `ArgonBidi` (بديل `<bdi dir="ltr">` في الويب).
- الشعار النصي فقط: **`ARGON`** (لاتيني، `letterSpacing = 1.6.sp`، `FontWeight.Bold`) بدون أي صندوق شعار وبدون كلمة `آرغون`.

## 4. الحركة والتفاعل (`Motion`)
- انتقال فوري (`0ms`) عند تبديل التبويبات الرئيسية (لا مؤشر تحميل بين الشاشات).
- حركات دقيقة قصيرة (`140–180ms`, `FastOutSlowInEasing`) للنوافذ المنبثقة وتبديل `SlidingCapsuleTabs` و`animateFloatAsState` لأشرطة التقدم (خصوصاً شريط تحديث التطبيق).
- احترام إعداد تقليل الحركة في النظام عند توفره.

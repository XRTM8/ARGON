# 04 — مكتبة المكونات المشتركة التكيفية (`shared-ui`)

كل مكون في هذه الخطة يُبنى مرة واحدة داخل `shared-ui/commonMain` ويستقبل `uiDensity` / `isCompact` ليعطي تجربة أصلية مثالية على الحاسب والهاتف بدون CSS أو تكرار.

## 1. الهيكل الرئيسي للتنقل (`ArgonAppShell`)
- **على الحاسب (`width >= 900.dp`):**
  - `SidebarRail` ثابت بعرض `232.dp` (`#0B0B0B`) مع خط فاصل `1.dp` (`#242424`):
    - أعلى: كلمة **`ARGON`** النصية.
    - الوسط: التنزيلات، المشاركة، السجل، المتصفح (مؤشر جانبي `2.5.dp` أبيض للعنصر النشط).
    - أسفل: الإعدادات + شارة حالة المحرك.
  - `Topbar` بارتفاع `58.dp`:
    - عنوان الشاشة الحالية + عدد المهام.
    - كبسولة السرعة المباشرة (مع `ThroughputSparkline` حي عندما تكون السرعة `> 0`).
    - زر سقف السرعة (يفتح `SpeedLimitPopover`).
    - زر الأوامر `Ctrl+K` (يفتح `CommandPalette`).
- **على الهاتف (`width < 900.dp`):**
  - الاحتفاظ بـ **`FloatingNavBar`** الحالي من `android/` مع دعم كامل لـ `navigationBarsPadding()` وإزالة أي فراغ زائد أو قص في الأسفل.

## 2. المكونات المشتركة الأساسية

| المكون | المصدر الحالي | التحسين عند نقله إلى KMP |
|---|---|---|
| `ArgonBidi` / `ArgonLtrText` | `android/.../ArgonBidi.kt` | إلزامي لكل الأرقام والسرعات والاختصارات والروابط |
| `SlidingCapsuleTabs` | `android/.../SlidingCapsuleTabs.kt` | يعمل بـ `width = wrapContent` (لا يتمدد بفراغ ميت 100%) |
| `StatusBanner` | `android/.../StatusBanner.kt` | حارس ضد الرسائل الفارغة (`"✓"`) + إخفاء تلقائي للمعلومات بعد `3s` |
| `ArgonShimmer` | `android/.../ArgonShimmer.kt` | أحادي اللون مطابق لـ ZOETX |
| `ErrorDiagnostics` | `android/.../ErrorDiagnostics.kt` + `src/core/errorDiagnostics.ts` | دمج القاموسين في `shared-core` (شاملاً أخطاء `Flow` الخام) |
| `SpeedLimitPopover` | `src/components/Topbar.tsx` | نافذة منبثقة أنيقة بـ `KB/s | MB/s` مدمج + حقل رقمي نظيف + شبكة `2×4` |
| `CommandPalette` | `src/components/CommandPalette.tsx` | نافذة `Ctrl+K` للحاسب مع تنقل كامل بلوحة المفاتيح (`↑↓`, `Enter`, `Esc`) وتلميحات سفلية |
| `ArgonKeycap` | جديدة | رسم موحّد لـ `<kbd>` (`Ctrl+V`, `Ctrl+N`, `Ctrl+K`) |
| `QuickActionSheet` | `android/.../QuickActionSheet.kt` | قائمة إجراءات سريعة على الهاتف تتحول إلى `ContextMenu` / `DropdownMenu` على الحاسب |
| `ThroughputSparkline` | `src/components/ThroughputSparkline.tsx` | رسم `Canvas` خفيف بخط أساس متصل هادئ عند الخمول وتدرج أحادي ناعم أثناء النشاط |

## 3. قواعد الجودة لكل مكون
- دعم كامل لـ **Hover / Focus / Press** على الحاسب (مؤشر `PointerIcon.Hand`, إطار تركيز واضح بـ `borderStrong`).
- اختصار ذكي من المنتصف لأسماء الملفات الطويلة (`middleEllipsizeFilename`) في دالة واحدة داخل `shared-core`.
- صفر نصوص hardcoded — كل نص يقرأ من `ArgonStrings` (`ar`/`en`).

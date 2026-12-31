# 05 — مساحة التنزيلات (Downloads Workspace)

أهم شاشة في التطبيق — نجمع فيها أفضل ما في تصميم الحاسب (`DownloadsSummaryRail` + `TaskInspector` + `QuickAddBar`) وأفضل ما في Android (`DownloadsScreen` + `QuickActionSheet` + `MediaPickerSheet`).

## 1. التخطيط التكيفي
- **الحاسب (`width >= 1120.dp`):**
  - عمودان متوازنان (`IntrinsicSize`/ارتفاع متطابق في الحالة الفارغة):
    - **العمود الرئيسي:** `QuickAddBar` في الأعلى + شريط فلاتر `SlidingCapsuleTabs` (`width = wrapContent`) + قائمة المهام (`LazyColumn`) أو حالة الفراغ مع زر `لصق من الحافظة` واختصارات `ArgonKeycap`.
    - **العمود الجانبي (`290.dp`):**
      - عند **عدم تحديد مهمة:** `DownloadsSummaryRail` (السرعة الحية + `ThroughputSparkline` بخط أساس متصل + شبكة `2×2` لـ نشط/بالانتظار/مكتمل/Flow + قسم `Flow LAN` مثبت في الأسفل، **بدون** تكرار زر `الإعدادات` أو `إضافة رابط`).
      - عند **تحديد مهمة:** `TaskInspector` (تفاصيل المسارات/الأجزاء، سقف سرعة للمهمة الواحدة، تشخيص الخطأ، التحقق من SHA-256، ومستكشف ملفات ZIP).
- **الهاتف (`width < 900.dp`):**
  - عمود واحد مرن، شريط إضافة مدمج + زر `+`، سحب/نقر طويل لفتح `QuickActionSheet` و`TaskInspectorSheet` و`MediaPickerSheet`.

## 2. المكونات الفرعية المشتركة
1. **`QuickAddBar` + خيارات متقدمة:** إدخال رابط مباشر، سحب وإفلات ملف `.torrent` (Desktop)، لصق ذكي من الحافظة، خيار `LinkGrabber` متعدد الروابط، وفحص `MediaProbe`.
2. **`TaskCard`:**
   - اسم ملف مختصر من المنتصف (`middleEllipsizeFilename`).
   - شريط تقدم أحادي سلس (`animateFloatAsState`).
   - أرقام `tabular-nums` معزولة `LTR` (الحجم، السرعة، الوقت المتبقي).
   - شريط تحديد جماعي (`TaskSelectionBar`) عند تحديد مهمة أو أكثر.
3. **إدماج تحويلات `Flow`:** عرض `FlowTransferFeedCard` داخل قائمة التنزيلات مباشرة (نفس نمط `v3.4.8+`) مع أزرار التحديد والحذف الفردي/الجماعي وزر `تنظيف` للفاشلة/الملغاة/المكتملة.
4. **النوافذ المتقدمة (Desktop + Android حيث ينطبق):**
   - `MediaPickerSheet` (اختيار دقة الفيديو والصوت).
   - `HuggingFaceModal` (جلب مستودعات HF وتحديد الملفات).
   - `ZipPeekPanel` (عرض واستخراج ملفات محددة داخل أرشيف ZIP).
   - `MiniWidget` (نافذة عائمة مصغّرة اختيارية على Desktop، تُفتح عبر `Ctrl+K` وليس من Topbar).

## 3. معايير القبول
- صفر تكرار للأزرار بين `Sidebar` و`SummaryRail` و`Topbar`.
- محاذاة يمنى/يسرى صحيحة 100% لجميع أرقام `KPI` والسرعات في RTL.
- تمرير سلس مع `1000+` مهمة باستخدام `LazyColumn(key = { it.id })` وحسابات `derivedStateOf`.

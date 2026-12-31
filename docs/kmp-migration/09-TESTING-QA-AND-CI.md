# 09 — الاختبارات، التحقق البصري، CI/CD، والانتقال النهائي

## 1. هرم الاختبارات
1. **Rust (`downloader-core` / `flow-core` / `mobile-core`):**
   - `cargo test -p argon-downloader-core -p argon-flow-core`
   - `cargo check -p argon-mobile-core`
2. **KMP المشترك (`shared-core`):**
   - اختبارات وحدة (`kotlin.test`) لـ: `formatSpeed`/`formatBytes`/`middleEllipsizeFilename`، `ErrorDiagnostics` (عربي/إنجليزي)، `DownloadsStore`، `FlowStore` (التنظيف والتحديد وحفظ المعرّفات المخفاة)، وتحليل JSON لـ UniFFI.
3. **Desktop Bridge Contract:**
   - اختبار تكامل يتحقق من أن `BrowserBridgeServer` يطابق نفس عقد `tests/browser-extension/bridge-client.test.js` و`background.test.js` بدون تعديل الإضافة.
4. **Compose UI Tests:**
   - اختبارات سلوكية على `CommandPalette` (أسهم/Enter/Esc)، `SpeedLimitPopover` (KB/MB/تطبيق/غير محدود)، `SlidingCapsuleTabs`، وحارس `StatusBanner` ضد النص الفارغ.
5. **Android:**
   - `./gradlew :androidApp:compileDebugKotlin :androidApp:testDebugUnitTest`.

## 2. مسارات GitHub Actions (`.github/workflows/`)
- تحديث `ci.yml` تدريجياً لإضافة job لبناء واختبار `kmp/`:
  - بناء `argon_mobile_core.dll` (Windows MSVC) و`libargon_mobile_core.so` (Linux/Android).
  - تشغيل `./gradlew :shared-core:allTests :desktopApp:check :androidApp:testDebugUnitTest`.
- إضافة workflow منفصل تجريبي `release-desktop-kmp.yml` لإصدار نسخ معاينة (`v4.0.0-alpha.x`) بالتوازي مع `release.yml` الحالي (Tauri).

## 3. قائمة التحقق البصري الإلزامية (قبل إعلان الجاهزية)
- [ ] فحص **العربية RTL** و**الإنجليزية LTR** على الحاسب (`1920×1080`، `1440×900`، `1024×768`) والهاتف.
- [ ] فحص الوضعين **الداكن (`#050505`)** و**الفاتح (`#FAFAFB`)**.
- [ ] صفر بقايا أزرق أو قوس قزح، صفر كلمة `آرغون`، خط `IBM Plex Sans Arabic` محمّل فعلياً.
- [ ] كل رقم تقني وسرعة وحجم و`IP:Port` و`Ctrl+K` معزول `LTR` بدون تشوّه.
- [ ] صفر وميض أبيض عند التشغيل، وتبديل فوري (`0ms`) بين الشاشات.
- [ ] اختبار حقيقي لالتقاط تحميل مباشر من **`browser-extension/`** إلى `desktopApp`.
- [ ] اختبار نقل **`Flow LAN`** حقيقي بين Windows وAndroid بسرعة الشبكة الكاملة.

## 4. خطة الانتقال الآمن (Cutover & Rollback)
1. **حتى `v4.0.0-rc.1`:** يبقى Tauri (`src/` + `src-tauri/`) هو الإصدار الرسمي المستقر.
2. **بعد اجتياز جميع بنود القسم 3:** يُرقّى `desktopApp` ليصبح إصدار Desktop الرسمي في **`v4.0.0`**.
3. **بعد أسبوعين من الاستخدام الفعلي المستقر:** أرشفة وحذف `src/` و`src-tauri/` و`package.json` (مع الإبقاء على `tests/browser-extension/`).

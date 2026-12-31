# 02 — جسر Rust UniFFI (توحيد Desktop وAndroid)

## 1. الوضع الحالي (تم التحقق من الملفات)
- `mobile-core/Cargo.toml` يستخدم `uniffi = "0.28"` وينتج `cdylib` + `rlib` باسم `argon_mobile_core`، ومعه أداة `uniffi-bindgen`.
- `mobile-core/src/lib.rs` يصدّر حالياً `ArgonMobileEngine` بـ **34 دالة** (`pub fn`) تغطي الأساسيات لـ Android (إضافة/إيقاف/استئناف/حذف/إعادة تشغيل/تحديث رابط/تحقق hash/حد سرعة/Flow أساسي).
- `src-tauri/src/lib.rs` يحتوي **وظائف إضافية غير موجودة بعد في `mobile-core`**.

## 2. جدول الفجوات الكامل (ما يجب إضافته لـ `mobile-core` لتحقيق تكافؤ 100%)

| المجموعة | دوال `src-tauri/src/lib.rs` الحالية | الحالة في `mobile-core` | المطلوب إضافته |
|---|---|---|---|
| الطوابير والأولويات | `dl_add_batch`, `dl_set_task_queue`, `dl_set_task_priority`, `dl_bump_task_queue` | ❌ مفقودة | تصدير دوال UniFFI مطابقة وموحدة بين المنصتين |
| فحص الروابط والتورنت | `probe_url`, `parse_torrent_info` | جزئي (`probe_media` فقط) | إضافة `probe_url_json` و`parse_torrent_json` |
| الأدوات المتقدمة | `zip_peek_list`, `zip_peek_extract`, `hf_fetch_repo`, `antivirus_scan_file` | ❌ مفقودة | نقل المنطق من `src-tauri` إلى `downloader-core` ثم تصديره عبر UniFFI |
| الترحيل والإحصائيات | `dl_migrate_legacy`, `poll_telemetry_binary` | ❌ مفقودة (يوجد `downloader_snapshot_json`) | إضافة `telemetry_delta_json` أو `poll_telemetry_bytes` لتقليل استهلاك CPU/GC |
| أدوات الوسائط (Desktop) | `yt-dlp` / `ffmpeg` / `cookies.txt` | يختلف بين Android وDesktop | إبقاء استدعاء الأدوات خلف `MediaToolsBridge` في `desktopApp` أو `downloader-core` |
| Flow LAN | `flow_start`, `flow_stop`, `flow_connect`, `flow_pair_peer`, `flow_confirm_pairing`, `flow_respond_incoming`, `flow_send_files`, `flow_send_text`, `flow_cancel`, `flow_revoke` | ✅ موجودة كاملة | إضافة `flow_remove_transfer` / `flow_clear_finished` إن أردناها في Rust بدل حفظها محلياً |

## 3. ملاحظة تقنية مهمة على Windows
- البناء المحلي لـ `ring v0.17.14` على Windows يفشل حالياً في بيئة `w64devkit` لغياب `stddef.h` وMSVC `link.exe`.
- **الحل المعماري:**
  1. تطوير واختبار `shared-core` و`shared-ui` و`desktopApp` باستخدام **`MockArgonEngineBridge`** متكامل (للـ UI والاختبارات السريعة بدون انتظار Rust).
  2. بناء ملف `argon_mobile_core.dll` (Windows) عبر **GitHub Actions (MSVC runner)** أو محلياً بعد تثبيت **Visual Studio Build Tools (C++ workload)**.
  3. توليد ملفات `uniffi/argon_mobile_core/argon_mobile_core.kt` لـ JVM Desktop وتخزينها في `shared-core/build/generated/uniffi` أو ربطها عبر مهمة Gradle تلقائية.

## 4. واجهة Kotlin الموحّدة (`ArgonEngineBridge`)
نضع واجهة نقية (`interface ArgonEngineBridge`) داخل `shared-core/commonMain`:
- كل عمليات I/O تكون `suspend` وتُنفَّذ على `Dispatchers.IO`.
- تحديثات الحالة تصل عبر `StateFlow<DownloaderSnapshot>` و`StateFlow<FlowSnapshot>` (بدل `poll` عشوائي متكرر في كل شاشة).
- `RealArgonEngineBridge` (يلتف حول `ArgonMobileEngine` المولّد بـ UniFFI).
- `FakeArgonEngineBridge` (للاختبارات، المعاينة البصرية، والتصميم الفوري).

## 5. معايير القبول
- صفر تراجع في `android/` (نفس توقيعات الدوال الحالية تظل متوافقة).
- `cargo test -p argon-downloader-core -p argon-flow-core` و`cargo check -p argon-mobile-core` تنجح في CI على Windows/Linux/Android.
- وجود نسخة `FakeArgonEngineBridge` تغطي حالات: فارغ، تحميل نشط متعدد المسارات، خطأ يحتاج تدخل، Flow مقترن، Flow فاشل.

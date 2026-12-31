# 08 — تكامل مضيف سطح المكتب (`desktopApp` بديل `src-tauri`)

يستبدل `desktopApp/` جميع مهام `src-tauri` التي لا تنتمي إلى واجهة المستخدم أو `downloader-core`:

## 1. جسر إضافة المتصفح (`BrowserBridgeServer.kt`)
- خادم HTTP محلي (مثل **Ktor Server CIO** أو `com.sun.net.httpserver.HttpServer` المدمج في JDK بدون اعتماديات ثقيلة) يستمع حصراً على **`127.0.0.1:41523`**.
- **متوافق 100% مع `browser-extension/` الحالية:**
  - نفس المسارات (endpoints).
  - نفس ترويسة التوثيق (`bridge token`) مع مقارنة زمن ثابت (`MessageDigest.isEqual`).
  - نفس JSON payload لإرسال الروابط و`cookies`/`User-Agent`/`Referer`.
  - يغلق أي إشعار مكرر عند استقبال التحميل مباشرة في `DownloadsStore`.

## 2. مضيف الرسائل الأصلية (`NativeMessagingHost.kt`)
- يستبدل منطق `register_native_messaging_host` في `src-tauri/src/lib.rs`:
  - ملف manifest لـ Chromium/Brave/Edge/Firefox يشير إلى منفّذ خفيف يوقظ `desktopApp` إن كان مغلقاً ثم يمرر الرسالة.
  - حفظ معرّفات الإضافات المخصصة في مجلد إعدادات المستخدم (`%APPDATA%\ARGON\`).

## 3. تكامل النظام (Windows أولاً)
- **Single Instance Lock:** منع تشغيل نسختين (باستخدام `FileLock` أو local socket؛ النسخة الثانية تمرّر الرابط للنسخة النشطة وتبرز نافذتها).
- **System Tray:** أيقونة ARGON الأحادية الجديدة مع قائمة سريعة (`فتح ARGON`، `إيقاف الكل مؤقتاً`، `استئناف الكل`، `خروج`).
- **Frameless Window / Titlebar:** نافذة بخلفية `#050505` منذ أول إطار (صفر وميض أبيض عند التشغيل) مع أزرار تصغير/تكبير/إغلاق متناسقة مع ZOETX.
- **Clipboard Watcher:** مراقبة الحافظة اختيارياً (مع تنبيه غير مزعج لإضافة الروابط المكتشفة).
- **Autostart & Shell Actions:** `openFile`، `revealInFolder`، `deleteFile`، `systemShutdown` (محصورة بجذور مجلدات التحميل المعتمدة نفس منطق `allowed_download_roots`).

## 4. التغليف والتثبيت
- استخدام `compose.desktop.application.nativeDistributions`:
  - `TargetFormat.Msi` و`TargetFormat.Exe` على Windows (`x64`).
  - أيقونة التطبيق الموحدة الأحادية (`.ico`).
  - تضمين `argon_mobile_core.dll` داخل حزمة التطبيق (`appResources`).

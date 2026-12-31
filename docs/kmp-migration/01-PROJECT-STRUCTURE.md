# 01 — هيكل مشروع Kotlin + Compose Multiplatform

## 1. الوضع الحالي (تم التحقق من الملفات)
- `android/build.gradle.kts` يستخدم:
  - AGP `9.3.1`
  - Kotlin `2.2.10`
  - Compose Compiler Plugin `2.2.10`
- `android/settings.gradle.kts` يحتوي حالياً وحدة واحدة فقط: `:app` (`rootProject.name = "ArgonMobile"`).
- `android/app/build.gradle.kts`: `compileSdk = 35`، `minSdk = 26`، `targetSdk = 35`، `applicationId = "com.otium.downloader"`.

## 2. الهيكل المستهدف (تطوير `android/` تدريجياً دون كسره)

بدلاً من إنشاء مستودع جديد، نوسّع إعداد Gradle في مجلد `kmp/` (أو جذر المستودع مع إبقاء `android/app` كوحدة `:androidApp` داخل `settings.gradle.kts` — **يُفضّل مجلد `kmp/` مستقل في البداية حتى يكتمل الربط ثم يصبح هو الجذر**):

```text
ARGON/
├── downloader-core/          # محرك التحميل (Rust — بدون تغيير معماري)
├── flow-core/                # محرك Flow LAN (Rust — بدون تغيير معماري)
├── mobile-core/              # طبقة UniFFI المشتركة (تُوسَّع لدعم Desktop)
├── browser-extension/        # إضافة المتصفح (بدون تغيير في بروتوكول 127.0.0.1:41523)
├── src/ & src-tauri/         # تبقى متجمدة للصيانة الحرجة حتى cutover v4.0
└── kmp/                      # [جديد] مشروع Kotlin + Compose Multiplatform
    ├── settings.gradle.kts
    ├── build.gradle.kts
    ├── gradle/libs.versions.toml
    ├── shared-core/          # commonMain + androidMain + jvmMain
    │   └── src/commonMain/kotlin/com/argon/core/
    │       ├── model/        # DownloadTask, DownloadStats, FlowSnapshot, AppSettings
    │       ├── bridge/       # expect/actual ArgonEngineBridge
    │       ├── format/       # Byte/Speed/ETA/MiddleEllipsize formatters
    │       ├── diagnostics/  # ErrorDiagnostics + localized Flow error mapping
    │       ├── i18n/         # Strings (ar/en)
    │       └── state/        # StateFlow stores (DownloadsStore, FlowStore, SettingsStore)
    ├── shared-ui/            # Compose Multiplatform UI (commonMain + androidMain + jvmMain)
    │   └── src/commonMain/
    │       ├── composeResources/font/  # ibm_plex_sans_arabic_{regular,medium,semibold,bold}.ttf + plus_jakarta_sans
    │       └── kotlin/com/argon/ui/
    │           ├── theme/    # ZOETX Monochrome Obsidian tokens & Typography
    │           ├── components/
    │           ├── downloads/
    │           ├── flow/
    │           ├── history/
    │           ├── browser/
    │           └── settings/
    └── desktopApp/           # JVM Desktop host (Windows أولاً، مع جاهزية Linux/macOS)
        └── src/main/kotlin/com/argon/desktop/
            ├── Main.kt
            ├── WindowChrome.kt
            ├── TrayController.kt
            ├── ClipboardWatcher.kt
            ├── BrowserBridgeServer.kt  # HTTP 127.0.0.1:41523
            └── NativeMessagingHost.kt
```

> [!TIP]
> إبقاء `android/` يعمل بشكل مستقل حتى نهاية المرحلة 2، ثم ربطه كـ `includeBuild` أو نقل مصدره إلى `:androidApp` يضمن **عدم تعطل إصدارات Android** في أي لحظة.

## 3. إدارة الإصدارات (`gradle/libs.versions.toml`)
- `kotlin = "2.2.10"` (متطابق مع `android/`).
- `compose-multiplatform` (أحدث إصدار متوافق مع Kotlin `2.2.10`).
- `kotlinx-coroutines`, `kotlinx-serialization-json` (لإلغاء الاعتماد على JSON parsing اليدوي المتناثر).
- `jna` (مطلوب لربط UniFFI على JVM Desktop؛ Android يحمله أصلاً عبر UniFFI Kotlin bindings).
- `lucide` أو `compose-icons` (أو SVG vectors مضبوطة) لتوحيد الأيقونات الخطية الأحادية (`1.75dp` stroke).

## 4. الأنظمة المستهدفة (Desktop)
1. **المرحلة الأولى (أولوية قصوى):** `Windows x64` (MSI / EXE عبر `compose.desktop.application.nativeDistributions`).
2. **جاهزية معمارية منذ اليوم الأول:** عزل كل استدعاء خاص بنظام التشغيل خلف واجهات `DesktopPlatformAdapter` (`openFile`, `revealInFolder`, `autostart`, `tray`, `nativeMessaging`) ليكون دعم `Linux` و`macOS` إضافة محلية بسيطة دون لمس `shared-ui`.

## 5. معايير القبول
- تشغيل `./gradlew :shared-core:allTests` و`./gradlew :desktopApp:run` و`./gradlew :androidApp:assembleDebug` بنجاح من نفس `settings.gradle.kts`.
- صفر مراجع `java.io.File` أو `android.*` داخل `shared-core/commonMain` أو `shared-ui/commonMain`.

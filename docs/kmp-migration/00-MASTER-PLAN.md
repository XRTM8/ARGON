# خطة التحول الرئيسية: ARGON → Kotlin + Compose Multiplatform

**الوضع الحالي المرجعي:** `v3.4.9` (commit `b4d2e95` على `main`)  
**الهدف:** تحويل تدريجي مدروس لواجهة **Desktop + Android** إلى **Kotlin + Compose Multiplatform (KMP)** مع **الاحتفاظ بمحركات Rust الحالية (`downloader-core` و`flow-core`) دون إعادة كتابتها**، والتخلص نهائياً من WebView / React / CSS لصالح تجربة أصلية واحدة فائقة السلاسة ودعم RTL حقيقي على المنصتين.

> [!IMPORTANT]
> هذه الخطة **تخطيطية بالكامل** (لم يُعدَّل أي ملف كود في التطبيق). التنفيذ يتم على مراحل مستقلة؛ يبقى إصدار **Tauri `v3.4.9`** مستقراً وقابلاً للإصدار حتى يحقق تطبيق `desktopApp` تكافؤاً كاملاً (`100% parity`).

---

## 1. المعمارية المستهدفة

```mermaid
flowchart TB
    subgraph Rust["محركات Rust (لا تُعاد كتابتها)"]
        DC["downloader-core/"]
        FC["flow-core/"]
        UC["mobile-core/ → UniFFI (cdylib)<br/>Android (.so) + Desktop (.dll/.so/.dylib)"]
        DC --> UC
        FC --> UC
    end

    subgraph KMP["Kotlin + Compose Multiplatform"]
        SC["shared-core<br/>(Models, State, Repositories, Formatters, I18n, ErrorDiagnostics)"]
        SU["shared-ui<br/>(ZOETX Theme, IBM Plex Sans Arabic, Shared Components & Screens)"]
        UC --> SC
        SC --> SU
    end

    subgraph Hosts["تطبيقات المنصات (Platform Hosts)"]
        AND["android/ (:app)<br/>ForegroundService, NSD, MediaStore, QuickTile"]
        DSK["desktopApp/<br/>Tray, SingleInstance, Clipboard, Bridge 127.0.0.1:41523, NativeMessaging"]
        EXT["browser-extension/<br/>(تبقى كما هي بدون تغيير بروتوكول)"]
        SU --> AND
        SU --> DSK
        EXT -. "HTTP + Native Messaging" .-> DSK
    end
```

---

## 2. لماذا هذا النهج هو الأفضل؟

1. **لا نُهدر محركات Rust:** `downloader-core` و`flow-core` و`mobile-core` (UniFFI `0.28`) جاهزة وتعمل بالفعل على Android.
2. **لا نُهدر كود Android:** `android/` مكتوب أصلاً بـ Kotlin `2.2.10` + Jetpack Compose + `IBM Plex Sans Arabic` + ألوان ZOETX الأحادية، وسيتطور في مكانه تدريجياً.
3. **إلغاء ألم CSS/WebView:** نظام تخطيط موحّد (`Compose`)، دعم `LayoutDirection.Rtl` أصلي، خطوط مدمجة، وحركة متسقة `60–120fps` بدون تأخير WebView.
4. **تقسيم آمن ومستقل:** كل خطة فرعية لها مخرجات واضحة ومعايير قبول واختبار مستقلة.

---

## 3. فهرس الخطط الفرعية

| # | الملف | النطاق | المخرج الرئيسي |
|---|---|---|---|
| 01 | [01-PROJECT-STRUCTURE.md](01-PROJECT-STRUCTURE.md) | هيكل Gradle/KMP وإدارة الاعتماديات | بنية `shared-core` + `shared-ui` + `desktopApp` + `:app` |
| 02 | [02-RUST-UNIFFI-BRIDGE.md](02-RUST-UNIFFI-BRIDGE.md) | جسر Rust UniFFI لـ Desktop وAndroid | جدول الفجوات الكامل بين `src-tauri/src/lib.rs` و`mobile-core/src/lib.rs` |
| 03 | [03-DESIGN-SYSTEM-THEME.md](03-DESIGN-SYSTEM-THEME.md) | نظام التصميم `ZOETX Monochrome Obsidian` | توكنات الألوان، خطوط `IBM Plex Sans Arabic`، قواعد RTL/BiDi والحركة |
| 04 | [04-SHARED-UI-COMPONENTS.md](04-SHARED-UI-COMPONENTS.md) | مكتبة المكونات المشتركة التكيفية | `SidebarRail`/`FloatingNavBar`، `Topbar`، `CommandPalette`، `SpeedLimitPopover` |
| 05 | [05-FEATURE-DOWNLOADS.md](05-FEATURE-DOWNLOADS.md) | مساحة التنزيلات (الأهم) | `QuickAddBar`، `TaskList`، `SummaryRail`، `TaskInspector`، `ZipPeek`، `MiniWidget` |
| 06 | [06-FEATURE-FLOW-LAN.md](06-FEATURE-FLOW-LAN.md) | المشاركة المحلية `Flow LAN` | دمج أصلي في التنزيلات + شاشة الأجهزة + QR + تنظيف الفاشلة |
| 07 | [07-FEATURE-SECONDARY-VIEWS.md](07-FEATURE-SECONDARY-VIEWS.md) | السجل، إضافة المتصفح، الإعدادات، التحديثات | `History`، `Browser`، `Settings` (4 أقسام)، `UpdatesPanel` |
| 08 | [08-DESKTOP-HOST-INTEGRATION.md](08-DESKTOP-HOST-INTEGRATION.md) | تكامل سطح المكتب (بديل `src-tauri`) | `Tray`، `Bridge 127.0.0.1:41523`، `NativeMessaging`، `Clipboard`، المثبّت |
| 09 | [09-TESTING-QA-AND-CI.md](09-TESTING-QA-AND-CI.md) | الاختبارات، CI/CD، وخطة الانتقال النهائي | اختبارات موحدة، بناء GitHub Actions، معايير إزالة Tauri/React بأمان |

---

## 4. خارطة التنفيذ التدريجي (مراحل متسلسلة)

```mermaid
flowchart LR
    P1["المرحلة 1<br/>هيكل KMP + جسر UniFFI"] --> P2["المرحلة 2<br/>نظام التصميم + المكونات المشتركة"]
    P2 --> P3["المرحلة 3<br/>شاشة التنزيلات + Flow LAN"]
    P3 --> P4["المرحلة 4<br/>السجل + المتصفح + الإعدادات + التحديثات"]
    P4 --> P5["المرحلة 5<br/>مضيف سطح المكتب + الحزم + CI"]
    P5 --> P6["المرحلة 6<br/>QA بصري وأدائي + الانتقال الكامل"]
```

- **بوابة كل مرحلة (Stage Gate):** لا تنتقل للمرحلة التالية قبل نجاح البناء والاختبارات على Android **و** Desktop معاً.
- **نقطة الرجوع (Rollback):** تبقى مجلدات `src/` و`src-tauri/` دون حذف حتى اجتياز المرحلة 6 واستقرار أول إصدار KMP Desktop (`v4.0.0`).

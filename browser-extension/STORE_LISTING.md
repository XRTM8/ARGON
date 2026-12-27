# ARGON Integration — Store Listing & Submission Guide

Official store metadata, descriptions, single-purpose statement, and permission justifications for publishing **ARGON Integration** to the Chrome Web Store and Microsoft Edge Add-ons.

---

## 1. Basic Metadata

- **Name:** ARGON Integration
- **Short Description (max 132 chars):**
  - *EN:* Connects your browser to the local ARGON desktop app to hand off downloads and detected media.
  - *AR:* يربط متصفحك بتطبيق ARGON المحلي لإرسال التنزيلات وملفات الوسائط المكتشفة.
- **Category:** Productivity / Utilities
- **Languages:** English & Arabic
- **Privacy Policy URL:** `https://github.com/XRTM8/ARGON/blob/main/docs/PRIVACY.md`
- **Support / Source URL:** `https://github.com/XRTM8/ARGON`

---

## 2. Store Description

### English
> **ARGON Integration** connects Chrome, Brave, and Microsoft Edge to your locally installed **ARGON** desktop app.
>
> - **Download handoff:** Intercepts browser downloads when enabled and asks whether to send them to ARGON, keep them in the browser, cancel, or exclude the site.
> - **Media detection:** Detects direct video/audio files and supported platform pages on the active tab, with an optional button over playing videos.
> - **Page link scan:** Opens a 340px popup listing detected files with category filters and batch handoff (`Grab all`).
> - **Per-site controls:** Exclude domains/subdomains and set a minimum file size threshold.
> - **Local bridge:** Sends download requests only to `http://127.0.0.1:41523` using a user-entered Bridge Key, and uses Native Messaging only to wake the desktop app if it is closed. No remote servers are contacted by the extension.
>
> Requires the ARGON desktop app installed on your computer.

### العربية
> إضافة **ARGON Integration** تربط متصفحك (Chrome، Brave، Edge) بتطبيق **ARGON** المثبّت محلياً على جهازك.
>
> - **تحويل التنزيلات:** تلتقط تنزيلات المتصفح عند التفعيل وتعرض نافذة تأكيد للاختيار بين التحميل عبر ARGON أو المتصفح أو الإلغاء أو استثناء الموقع.
> - **اكتشاف الوسائط:** ترصد ملفات الفيديو والصوت المباشرة وصفحات المنصات المدعومة، مع زر اختياري فوق الفيديو أثناء التشغيل أو التمرير.
> - **فحص روابط الصفحة:** نافذة منبثقة (`340px`) تعرض الملفات المكتشفة مع تصفية حسب النوع وزر تحميل الكل.
> - **تحكم لكل موقع:** استثناء النطاقات وتحديد الحد الأدنى لحجم الملفات الملتقطة.
> - **اتصال محلي فقط:** ترسل الطلبات إلى `http://127.0.0.1:41523` بمفتاح ربط (Bridge Key)، وتستخدم `Native Messaging` فقط لإيقاظ التطبيق عند إغلاقه، بدون أي خوادم خارجية.
>
> تتطلب الإضافة تثبيت تطبيق ARGON على جهازك.

---

## 3. Chrome Web Store Policy Justifications

### Single Purpose Statement
> The sole purpose of ARGON Integration is to detect downloadable files and media streams in the browser and hand them off to the locally installed ARGON desktop application.

### Permission Justifications

| Permission | Justification |
|---|---|
| `downloads` | Pause intercepted browser downloads when capture is enabled, hand them off to ARGON, and cancel the browser copy only after local confirmation (resuming in the browser on failure). |
| `nativeMessaging` | Wake the locally installed ARGON desktop application (`com.otium.downloader`) when the loopback HTTP bridge (`127.0.0.1:41523`) is offline. |
| `webRequest` | Passively inspect HTTP response headers to detect direct media streams (`.m3u8`, `.mpd`, video/audio MIME types). |
| `storage` | Store user preferences locally (`minSizeBytes`, `excludedHosts`, `bridgeToken`, capture toggles), transient per-tab media (`storage.session`), and recovery IDs for interrupted handoffs. |
| `activeTab` & `scripting` | Scan links on the active tab when the user clicks the extension icon, display the confirmation dialog, and mount the optional video button. |
| `contextMenus` | Add right-click actions to send a link or media item to ARGON. |
| `notifications` | Display handoff confirmation or failure notices. |
| `alarms` | Retry interrupted local handoffs in the Manifest V3 service worker. |
| `cookies` *(optional)* | Read session cookies only when the user enables cookie forwarding, sending them directly to the local bridge for authenticated downloads. |
| `<all_urls>` | Required because downloads and media streams originate from arbitrary websites chosen by the user. |

---

## 4. Visual Assets Checklist

- [x] `128x128` icon at `browser-extension/icons/icon128.png`.
- [ ] Screenshot 1 (`1280x800`): Popup showing detected files and Bridge Key pairing.
- [ ] Screenshot 2 (`1280x800`): Inline video download button overlay.
- [ ] Promo tile (`440x280`, optional): Clean ARGON mark.

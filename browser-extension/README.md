# ARGON browser extension

Manifest V3 integration for Chrome, Brave, and Edge (plus a separate `manifest.firefox.json` for manual Firefox testing), versioned with the desktop app.

Extract the extension ZIP into a permanent folder, then load it via **Load unpacked** in `chrome://extensions`, `brave://extensions`, or `edge://extensions`. ARGON also ships this folder in desktop bundles. After updating files, reload the extension and any open media tabs.

## Pairing

The extension communicates with the local desktop app over loopback HTTP (`http://127.0.0.1:41523`) authenticated with a **Bridge Key**. Copy the Bridge Key from ARGON's **Extension** page and paste it once into the extension popup. `nativeMessaging` (`com.otium.downloader`) is used only to wake the desktop app if it is closed when you send a download (on Windows, manually loaded unpacked extensions must register their 32-character extension ID in ARGON → Extension → Advanced).

## Features

- **340px Arabic/English popup** with dark/light theme toggle, connection status, page file scanning, category filters (`All`, `Media`, `Archives`, `Files`), and `Grab all`.
- **Automatic download capture** (`autoIntercept: true` by default) with a confirmation dialog (`askBeforeDownload: true`) letting you edit the filename, send to ARGON, keep in the browser, cancel, or exclude the site.
- **Partial browser entry cleanup** (`autoCancelBrowserDownload: true`): after a confirmed handoff, the browser download is cancelled and removed from browser download history. Toggle this off in Options if you prefer keeping browser entries.
- **Media detection**: detects direct audio/video by MIME type and extension, keeps entries in `storage.session` (40 items per tab, 30-minute expiry), and shows an inline download button over videos (disable in Options or exclude the site).
- **Per-site controls**: exclude domains/subdomains (source-page exclusions also apply to CDN URLs) and configure a minimum file size threshold.
- **Confirmed handoff (`staged-handoff`)**: generates a request ID before pausing the browser download; ARGON saves the prepared task before the browser cancels its copy. A recovery journal handles interrupted handoffs.
- Incognito, flagged, paused, completed, extension-created, non-HTTP, and unsupported playlist downloads stay in the browser unless explicitly forwarded.

## Permissions

- `downloads`: intercept, pause, and cancel handed-off browser downloads.
- `contextMenus`: add explicit send actions to links and media.
- `storage`: persist preferences, transient tab media, and recovery records.
- `alarms`: retry interrupted local handoffs in Manifest V3.
- `notifications`: show handoff errors or results.
- `webRequest`: observe HTTP response headers for media detection.
- `activeTab` & `scripting`: scan links on the active tab when opening the popup and show the confirmation dialog / video button.
- `nativeMessaging`: wake the local ARGON desktop app when offline.
- `cookies` *(optional)*: forward cookies to the local bridge when enabled for authenticated sites.
- `<all_urls>`: required because downloads and media come from arbitrary sites.

Unprotected HLS/DASH streams require FFmpeg installed inside ARGON's Settings.

## Validation

Run `npm test` for rule, MIME, signed-URL preservation, session persistence, acknowledgement, and recovery tests. Before shipping, load the unpacked extension in Chrome/Edge and verify offline wake, Bridge Key pairing, storage failures, redirects, large resumable files, excluded CDN sources, worker restarts, and unsupported playlists against a built desktop binary.

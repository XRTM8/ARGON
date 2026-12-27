# ARGON Privacy Policy

**Last Updated:** December 27, 2026

This policy applies to the **ARGON** desktop application (Windows), the **ARGON** Android app, and the **ARGON Integration** browser extension (Chrome, Edge, Brave, and manual Firefox testing).

---

## 1. Data Collection

ARGON does not collect, sell, or transmit analytics, telemetry, or account data to a developer-controlled server. There are no analytics SDKs, crash-reporting services, or user accounts.

---

## 2. Optional External Network Requests

When you explicitly use or enable specific features, ARGON connects directly to the corresponding service from your device:

- **Downloads:** Connects to the URLs (and mirror URLs) you add.
- **Updates:** Checks `https://api.github.com/repos/XRTM8/ARGON/releases` when you trigger a check or opt in to automatic checks. No user identifiers are included.
- **Media Tools (Desktop):** Downloads `FFmpeg` / updates `yt-dlp` only when you click install/update inside Settings.
- **Real-Debrid (optional):** When enabled with your API token, Magnet/torrent/filehost links are sent to `api.real-debrid.com`.
- **Hugging Face (optional):** Queries `huggingface.co` (or `hf-mirror.com` if checked) when you open the Hugging Face dialog and fetch a repository.

SHA-256 verification runs locally on your device.

---

## 3. Browser Extension

- Communicates only with `http://127.0.0.1:41523` using a user-entered **Bridge Key**, and uses Native Messaging (`com.otium.downloader`) only to wake the desktop app if it is closed.
- Inspects DOM video elements and active tab links locally when needed for the video button or popup scan. No browsing history is sent off-device.
- **Cookies (optional):** When enabled, session cookies for the target download URL are forwarded directly to the local bridge (`127.0.0.1:41523`) for authenticated downloads.
- Stores preferences, transient tab media (`storage.session`), and recovery records locally in the browser.

---

## 4. Local Sharing (`argon-flow/2`)

- Transfers between paired devices run directly over your local network (LAN / Wi-Fi) with Noise XX encryption and a 6-digit pairing confirmation code. No relay server is used.
- Sharing starts disabled on every launch.

---

## 5. Source Code & Contact

ARGON is licensed under GPL-3.0-or-later:
https://github.com/XRTM8/ARGON

Issues and privacy questions:
https://github.com/XRTM8/ARGON/issues

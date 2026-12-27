# ARGON UI/UX Guidelines

Single source of truth across **Desktop/Web (`src/`)**, **Android (`android/`)**, and **Browser Extension (`browser-extension/`)**.

## Core Principles

1. **Quiet by Default**
   - Do **not** show status pills bragging that the app works (`المحرك جاهز`, `Engine ready`, `جاهز`, `Ready`, `Flow`). Show status **only** when starting, in preview, actively transferring, or offline/error.
   - Do **not** show the app version number in the main workspace, sidebar, or extension popup footer. It lives **only** inside **Settings → Updates** (Desktop) and **Settings → About** (Android). Keep `CURRENT_VERSION` exported from `src/components/Header.tsx` for `scripts/check-version.mjs`.
   - Do **not** add pulsing idle animations (`rememberInfiniteTransition`, beacon rings, shimmer progress bars).

2. **Honest Copy (Zero Slop)**
   - Never use marketing buzzwords (`Studio`, `Sovereign`, `Zero-Knowledge`, `Zero-Cloud`, `ultra-fast`, `zero packet loss`, `Smart`, `HUD`, `Titanium`, `Local discovery`, or competitor trademarks like `(IDM)` / `(IDM Mode)`).
   - Never use internal protocol jargon as navigation labels (`Flow v2` → `Share` / `المشاركة`).
   - Always localize every visible label in both Arabic (`ar`) and English (`en`), including dynamic category and inspector labels.
   - Privacy docs and store listings must match actual behavior (including optional outbound requests like `Real-Debrid` and `Hugging Face`, default `autoIntercept`, and `Bridge Key` HTTP pairing).

3. **Shared Flat Visual System**
   - **Dark tokens:** canvas `#090B10`, panel `#10141E`, elevated `#171D29`, hover `#1E2534`, hairline border `rgba(255, 255, 255, 0.065)`, accent `#5C9DFF`.
   - **No gradients** on cards, buttons, progress bars, or page backgrounds (`linear-gradient` / `radial-gradient` / `Brush.verticalGradient`).
   - **No glow halos** (`text-shadow`, `box-shadow: 0 0 ...`) on switches, badges, brand marks, status dots, inputs, or hover buttons.
   - Keep `dir="ltr"` and `tabular-nums` on speeds, sizes, ports, URLs, and paths.

4. **Platform Structure & Progressive Disclosure**
   - **Desktop (`> 760px`)**: Slim sidebar (`200px`) with **no Topbar**. Live throughput and active speed limit appear at the bottom of the sidebar **only** when downloading or capped (`> 0`). Keep Theme & Language in **Settings → General** and `Ctrl+K` (Mini Mode in `Ctrl+K`).
   - **Mobile Web (`<= 760px`)**: Keep the compact safe-area Topbar and bottom navigation bar (`src/styles/mobile.css`).
   - **Downloads (Desktop)**: Default quick-add row keeps `[URL + Paste] [Download]` with `Options` and `Torrent`. `Hugging Face` stays inside `Options`. Pasting multiple links or a wildcard range opens `LinkGrabberPanel`. Hide `Downloads (0)` when empty; show quick category chips only when `tasks > 2` and `>= 2` categories exist. Show parsed `.torrent` file lists inside `TaskInspector`.
   - **Android (`android/`)**: Minimal header (`ARGON` + icon only; status pill hidden when idle). No duplicate quick-action cards in the empty state. Use localized category/status/detail labels (`Strings.kt`). Collapse `Proxy` & `Real-Debrid` inside **Advanced Settings**. Reuse `rememberMediaThumbnail()` from `DownloadsHelpers.kt`.
   - **Browser Extension (`browser-extension/`)**: `340px` flat popup with no footer chrome. `grabAllBtn` shares one `ensureBridgeReady()` call and reports one summary status. Keep `confirm-dialog.js` and `video-button.js` aligned to `#090B10` / `#10141E` / `#5C9DFF` without glows.
   - **Local Sharing**: When disabled, show only a centered prompt and the Enable Sharing button. Hide direct IP connect, QR controls, and file staging until enabled.
   - **Settings & Browser Extension Setup**: Keep primary cards short; fold power-user options inside collapsible **Advanced** sections.

## Regression Checklist

- [ ] `node scripts/check-version.mjs` passes.
- [ ] `tsc -b`, `vite build`, and `vitest run` pass.
- [ ] `node --check browser-extension/popup.js confirm-dialog.js video-button.js` passes.
- [ ] No banned hype/competitor words or glowing CSS introduced across `src/`, `android/`, or `browser-extension/`.
- [ ] Arabic (RTL) and English (LTR) strings are complete and consistent.
- [ ] Desktop, mobile web (`<= 760px`), Android, and extension work cleanly in dark and light modes (where applicable).

# ARGON UI/UX Guidelines

Single source of truth for keeping ARGON's interface calm, honest, fast, and free of AI slop or visual bloat.

## Core Principles

1. **Quiet by Default**
   - Do **not** show status pills bragging that the app works (`المحرك جاهز`, `Engine ready`, `Ready`). Show status **only** when starting, in preview, or offline/error.
   - Do **not** show the app version number in the sidebar or main workspace. It lives **only** inside **Settings → Updates** (keep `CURRENT_VERSION` exported from `src/components/Header.tsx` for `scripts/check-version.mjs`).

2. **Honest Copy (Zero Slop)**
   - Never use marketing buzzwords (`Studio`, `Sovereign`, `Zero-Knowledge`, `Smart`, `HUD`, `Titanium`, `Advanced Settings` for normal settings, or competitor names like `IDM Mode`).
   - Describe what a feature actually does in short, plain Arabic and English.
   - Always localize every visible label in both Arabic (`ar`) and English (`en`), including dynamic category/option keys.

3. **Navigation & Chrome**
   - **Desktop (`> 760px`)**: Slim left/right sidebar (`200px`) with **no Topbar**. Live throughput and active speed limit appear at the bottom of the sidebar **only** when downloading or when a speed cap is set (`> 0`).
   - **Mobile (`<= 760px`)**: Keep the compact safe-area Topbar and bottom navigation bar (`src/styles/mobile.css`).
   - Theme & Language toggles live in **Settings → General** and the Command Palette (`Ctrl+K`). Mini Mode is available via `Ctrl+K` (and the mobile Topbar).

4. **Progressive Disclosure**
   - **Downloads**: Default quick-add row keeps only `[URL + Paste] [Download]` with `Options` and `Torrent` underneath. Specialized tools (`Hugging Face`) appear inside `Options`. Hide the `Downloads (0)` header when the list is empty.
   - **Task Rows**: Secondary row actions dim on desktop hover devices until hover, focus, selection, or inspection.
   - **Settings**: Primary cards stay short (2–5 rows). Power-user toggles (`SHA-256`, auto-retry, clipboard detection, Real-Debrid, night scheduler, completion action, proxy, antivirus, category directories, browser repair) live inside the collapsible `<details className="settings-advanced">`.
   - **Browser Extension (desktop)**: Lead with the single unified local bridge + Bridge Key card and the numbered setup steps. Keep unpacked extension ID registration and external site links inside `<details className="settings-advanced">`. On Android, keep the built-in WebView sniffer card first.
   - **Local Sharing**: When disabled, show only the centered prompt and the Enable Sharing button. Hide direct IP connect, QR controls, and file staging until sharing is enabled. No static side column explaining encryption — keep it to a single caption line.

5. **Visual System (`src/styles/tokens.css`)**
   - Three clear dark surface levels: canvas `#090B10`, panel `#10141E`, elevated `#171D29`.
   - Hairline borders (`rgba(255, 255, 255, 0.065)` dark / `rgba(15, 16, 20, 0.09)` light).
   - **No glowing `box-shadow` halos** on switches, status dots, badges, or progress bars.
   - Keep `dir="ltr"` and `font-variant-numeric: tabular-nums` on speeds, sizes, ports, URLs, and paths.

## Regression Checklist Before Merging UI Changes

- [ ] Does `node scripts/check-version.mjs` pass?
- [ ] Does `tsc -b` + `vite build` pass cleanly?
- [ ] Do all `vitest run` tests pass?
- [ ] Are both Arabic (RTL) and English (LTR) strings clear, natural, and free of untranslated labels?
- [ ] Does the change work in both dark and light themes?
- [ ] Does the desktop layout have zero unnecessary top chrome or idle status badges?
- [ ] Is mobile (`<= 760px`) safe-area Topbar and bottom nav intact?

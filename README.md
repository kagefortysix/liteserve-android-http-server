# LiteServe — Android HTTP Server

[![Build Android APK](https://github.com/kagefortysix/liteserve-android-http-server/actions/workflows/build-apk.yml/badge.svg)](https://github.com/kagefortysix/liteserve-android-http-server/actions/workflows/build-apk.yml)
[![Latest Release](https://img.shields.io/github/v/release/kagefortysix/liteserve-android-http-server)](https://github.com/kagefortysix/liteserve-android-http-server/releases/latest)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%2B)-3DDC84?logo=android&logoColor=white)](https://github.com/kagefortysix/liteserve-android-http-server/releases/latest)

**LiteServe** is an Android HTTP server app built with Kotlin and Jetpack Compose (Material 3) that combines **comprehensive server configuration inside the app** with a **clean, minimalist, fast browser interface** when opened from any device.

---

## Download APK

Get the latest pre-built APK (`LiteServe-vX.Y.Z-release.apk` or `debug.apk`) from the Latest Release page:

- **[Download Latest Release](https://github.com/kagefortysix/liteserve-android-http-server/releases/latest)**
- **[Browse All Releases](https://github.com/kagefortysix/liteserve-android-http-server/releases)**

> **Note:** Allow *Install unknown apps* on your Android device if prompted during installation.

---

## Key Features

### Simple, Minimalist Browser UI
- Clean single-column directory browser with **zero external CDN dependencies** (100% offline/LAN-ready).
- **Multi-Select & Streaming ZIP Download:** Select individual files, folders, or all visible items via subtle checkboxes and download them together as a streamed `.zip` archive (HTTP/1.1 chunked streaming — zero browser memory limits).
- Automatic Light/Dark theme support (or manually selectable from app settings).
- Path breadcrumbs, one-click column sorting (Name, Size, Modified), and optional instant client-side search filter.
- Read-only by default — `Upload` (with drag-and-drop and progress bar), `+ Folder`, and delete actions only appear when explicitly enabled in Settings.

### Multi-Language Support (Auto System Default)
- Automatically matches your Android device's system language by default (with English fallback) and lets you switch languages live anytime in **Settings → Language & General** (applies to both the Android app and browser interface):
  - **English**, **Bahasa Indonesia**, **Español**, **Português**, **Deutsch**, **Français**, **中文 (简体)**, **日本語**, and **한국어**.

### Comprehensive In-App Settings
- **Network & Server:** Custom port (`1024–65535`), bind interface (`0.0.0.0`, Wi-Fi only, `127.0.0.1`, or custom IP), max concurrent connections, socket timeout, HTTP/1.1 Keep-Alive, WakeLock & Wi-Fi Lock, auto-start on boot, and auto-start on app launch.
- **Root Directory & Routing:** Ready-to-use default folder, Android Storage Access Framework (SAF) folder picker, direct filesystem path mode, configurable index files (`index.html`, `index.htm`), directory listing toggle, dotfiles (`.hidden`) toggle, and **SPA Fallback** mode (for React/Vue/Angular apps).
- **File Operations & ZIP:** Toggle browser multi-select & ZIP download, configurable max ZIP size limit (MB), master read-only lock, toggleable browser file upload, folder creation, file deletion, configurable max upload size (MB), and overwrite vs. automatic duplicate renaming (`file (1).ext`).
- **Security & Access Control:** HTTP Basic Authentication (username, password, realm), IP filtering (Allow All / Whitelist / Blacklist with single IP, wildcard `192.168.1.*`, and CIDR `192.168.1.0/24` rules), and security headers (`X-Content-Type-Options`, `Referrer-Policy`).
- **HTTP, Performance & Headers:** Automatic **GZIP** compression, **HTTP Range (`206 Partial Content`)** for media streaming and resumable downloads, **ETag (`304 Not Modified`)**, customizable `Cache-Control`, full **CORS** configuration, custom HTTP response headers, custom MIME type overrides, and configurable `Server` header.
- **Browser Appearance:** Custom page title, theme (`Auto`, `Light`, `Dark`), default file sort order, search bar toggle, and footer toggle.
- **Dashboard, QR, Logs, In-App File Manager & Auto-Updater:** Real-time traffic metrics (uptime, active connections, requests, bytes sent/received), scannable QR code, persistent foreground service with Stop action, live filterable HTTP access logs, built-in root file explorer with **multi-select & create ZIP archive**, JSON configuration export/import, and a built-in **in-app updater** (check GitHub Releases, view release notes, download APK with live progress, and launch the Android installer directly without opening a browser).

---

## Changelog

### v1.3.0
- Added **in-app update checker & downloader**: check GitHub Releases directly from **Settings → About & Developer** (or silently on launch via the **Auto-Check for Updates** toggle), view release notes, download the permanently-signed release APK with a live progress bar, and trigger Android's native installer directly via `FileProvider` without leaving the app.

### v1.2.1
- Switched release builds to a **persistent signing key** (stored in GitHub Actions Secrets) so all future updates from `v1.2.1` onward can be installed directly in-place without uninstalling or losing saved settings. *(One-time reinstall required when upgrading from `<= v1.2.0`.)*

### v1.2.0
- Added **About & Developer** section in Settings (localized in all 9 languages) with dynamic app version, developer link, GitHub repository link, and one-tap **Check for Updates**.
- Added subtle developer attribution (`by kagefortysix`) to the toggleable minimalist browser footer.

### v1.1.0
- Added **multi-language support** for 9 major languages (English, Indonesian, Spanish, Portuguese, German, French, Simplified Chinese, Japanese, Korean) with **System Default** auto-detection and live language switching for both the app and browser UI.
- Added **multi-select & streaming ZIP download** in the minimalist browser UI (with configurable toggle and max ZIP size limit in Settings).
- Added **in-app multi-select & Zip** archive creation in the Files tab.

### v1.0.0
- Initial release of LiteServe Android HTTP Server with comprehensive in-app settings and a minimalist browser UI.

---

## Building from Source

### Requirements
- JDK 17+
- Android SDK (API 36)

### Commands
```bash
# Run HTTP server unit tests
./gradlew :app:testDebugUnitTest

# Build Debug & Release APKs
./gradlew :app:assembleDebug :app:assembleRelease
```

APKs are automatically tested, built, and published to GitHub Releases via [GitHub Actions](https://github.com/kagefortysix/liteserve-android-http-server/actions/workflows/build-apk.yml) on every push to `main`.

---

## Developer

Developed by **[kagefortysix](https://github.com/kagefortysix)**.


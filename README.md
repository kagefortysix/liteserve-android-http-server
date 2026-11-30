# LiteServe — Android HTTP Server

[![Build Android APK](https://github.com/kagefortysix/liteserve-android-http-server/actions/workflows/build-apk.yml/badge.svg)](https://github.com/kagefortysix/liteserve-android-http-server/actions/workflows/build-apk.yml)
[![Latest Release](https://img.shields.io/github/v/release/kagefortysix/liteserve-android-http-server)](https://github.com/kagefortysix/liteserve-android-http-server/releases/latest)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%2B)-3DDC84?logo=android&logoColor=white)](https://github.com/kagefortysix/liteserve-android-http-server/releases/latest)

**LiteServe** is an open-source Android HTTP server app built with Kotlin and Jetpack Compose (Material 3) that combines **comprehensive server configuration inside the app** with a **clean, minimalist, fast browser interface** when opened from any device.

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

### Multi-Language & Dark Mode
- **App Theme (Dark Mode):** Choose **Auto (System)**, **Light**, or **Dark** in **Settings → Language & General** with full system bar adaptation.
- **9 Major Languages (Auto System Default):** Automatically matches your Android device's system language by default (with English fallback) and lets you switch languages live anytime in **Settings → Language & General** (applies to both the Android app and browser interface):
  - **English**, **Bahasa Indonesia**, **Español**, **Português**, **Deutsch**, **Français**, **中文 (简体)**, **日本語**, and **한국어**.

### Comprehensive In-App Settings
- **Network & Server:** Custom port (`1024–65535`), bind interface (`0.0.0.0`, Wi-Fi only, `127.0.0.1`, or custom IP), max concurrent connections, socket timeout, HTTP/1.1 Keep-Alive, WakeLock & Wi-Fi Lock, auto-start on boot, and auto-start on app launch.
- **Root Directory & Routing:** Ready-to-use default folder, Android Storage Access Framework (SAF) folder picker, direct filesystem path mode, configurable index files (`index.html`, `index.htm`), directory listing toggle, dotfiles (`.hidden`) toggle, and **SPA Fallback** mode (for React/Vue/Angular apps).
- **File Operations & ZIP:** Toggle browser multi-select & ZIP download, configurable max ZIP size limit (MB), master read-only lock, toggleable browser file upload, folder creation, file deletion, configurable max upload size (MB), and overwrite vs. automatic duplicate renaming (`file (1).ext`).
- **Security & Access Control:** HTTP Basic Authentication (username, password, realm), IP filtering (Allow All / Whitelist / Blacklist with single IP, wildcard `192.168.1.*`, and CIDR `192.168.1.0/24` rules), and security headers (`X-Content-Type-Options`, `Referrer-Policy`).
- **HTTP, Performance & Headers:** Automatic **GZIP** compression, **HTTP Range (`206 Partial Content`)** for media streaming and resumable downloads, **ETag (`304 Not Modified`)**, customizable `Cache-Control`, full **CORS** configuration, custom HTTP response headers, custom MIME type overrides, and configurable `Server` header.
- **Browser Appearance:** Custom page title, theme (`Auto`, `Light`, `Dark`), default file sort order, search bar toggle, and footer toggle.
- **Dashboard, QR, Logs, In-App File Manager & Updater:** Real-time traffic metrics (uptime, active connections, requests, bytes sent/received), scannable QR code, persistent foreground service with Stop action, live filterable HTTP access logs, built-in root file explorer with **multi-select & create ZIP archive**, JSON configuration export/import, and an in-app GitHub Releases updater (included in the `github` flavor; stripped in the `fdroid` flavor).

---

## Building from Source

### Requirements
- JDK 17+
- Android SDK (API 36)

### Product Flavors
- **`github`** — Includes the in-app GitHub Releases updater (`REQUEST_INSTALL_PACKAGES` + `FileProvider`).
- **`fdroid`** — 100% FOSS F-Droid build with the self-updater and `REQUEST_INSTALL_PACKAGES` permission removed, Google `DependencyInfoBlock` disabled, and unsigned release output.
<img width="900" height="1600" alt="Screenshot_20261201-031057" src="https://github.com/user-attachments/assets/4b2f5e16-d812-42cc-8bbd-5523911da73a" />
<img width="900" height="1600" alt="Screenshot_20261201-031049" src="https://github.com/user-attachments/assets/d8e7f257-5663-4042-a36f-36c4c1c67423" />
<img width="900" height="1600" alt="Screenshot_20261201-031042" src="https://github.com/user-attachments/assets/d05f376d-fbb8-4d79-a44c-46bd85f69e8d" />
<img width="900" height="1600" alt="Screenshot_20261201-031012" src="https://github.com/user-attachments/assets/cee64b2f-1a77-4e06-a923-bcdcfa27ca41" />

### Commands
```bash
# Run unit tests for both flavors
./gradlew :app:testGithubDebugUnitTest :app:testFdroidDebugUnitTest

# Build GitHub APKs
./gradlew :app:assembleGithubDebug :app:assembleGithubRelease

# Build F-Droid unsigned release APK
./gradlew :app:assembleFdroidRelease
```

Tests and APK artifacts are built via [GitHub Actions](https://github.com/kagefortysix/liteserve-android-http-server/actions/workflows/build-apk.yml). GitHub Releases are published only when explicitly triggered (via version tags or manual workflow dispatch).

---

## License & Developer

Licensed under the [MIT License](LICENSE). Developed by **[kagefortysix](https://github.com/kagefortysix)**.

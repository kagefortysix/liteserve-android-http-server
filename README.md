<p align="center">
  <img src="fastlane/metadata/android/en-US/images/featureGraphic.png" width="520" alt="LiteServe — Android HTTP Server" />
</p>

<h1 align="center">LiteServe — Android HTTP Server</h1>

<p align="center">
  <a href="https://github.com/kagefortysix/liteserve-android-http-server/actions/workflows/build-apk.yml"><img src="https://github.com/kagefortysix/liteserve-android-http-server/actions/workflows/build-apk.yml/badge.svg" alt="Build Android APK" /></a>
  <a href="https://github.com/kagefortysix/liteserve-android-http-server/releases/latest"><img src="https://img.shields.io/github/v/release/kagefortysix/liteserve-android-http-server" alt="Latest Release" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-blue.svg" alt="License: MIT" /></a>
  <a href="https://github.com/kagefortysix/liteserve-android-http-server/releases/latest"><img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026%2B)-3DDC84?logo=android&logoColor=white" alt="Android 8.0+" /></a>
</p>

<p align="center">
  An open-source Android HTTP server built with Kotlin and Jetpack Compose (Material 3) combining <strong>comprehensive server configuration inside the app</strong> with a <strong>clean, minimalist, fast browser interface</strong>.
</p>

---

## Download APK

Get the latest pre-built APK (`LiteServe-vX.Y.Z-release.apk` or `debug.apk`) from the Latest Release page:

- **[Download Latest Release](https://github.com/kagefortysix/liteserve-android-http-server/releases/latest)**
- **[Browse All Releases](https://github.com/kagefortysix/liteserve-android-http-server/releases)**

> **Note:** Allow *Install unknown apps* on your Android device if prompted during installation.

---

## Screenshots

| Dashboard | Settings | Access Logs | Root Files |
| :---: | :---: | :---: | :---: |
| <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="185" alt="Dashboard" /> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="185" alt="Settings" /> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="185" alt="Access Logs" /> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="185" alt="Root Files" /> |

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
- **Network & Server:** Custom port (`1024–65535`), bind interface (`All Networks`, Wi-Fi only, `127.0.0.1`, or custom IP), max concurrent connections, socket timeout, HTTP/1.1 Keep-Alive, WakeLock & Wi-Fi Lock, auto-start on boot, and auto-start on app launch.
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

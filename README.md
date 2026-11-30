# LiteServe — Android HTTP Server

[![Build Android APK](https://github.com/kagefortysix/liteserve-android-http-server/actions/workflows/build-apk.yml/badge.svg)](https://github.com/kagefortysix/liteserve-android-http-server/actions/workflows/build-apk.yml)
[![Latest Release](https://img.shields.io/github/v/release/kagefortysix/liteserve-android-http-server)](https://github.com/kagefortysix/liteserve-android-http-server/releases/latest)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%2B)-3DDC84?logo=android&logoColor=white)](https://github.com/kagefortysix/liteserve-android-http-server/releases/latest)

**LiteServe** is an Android HTTP server app built with Kotlin and Jetpack Compose (Material 3) that combines **comprehensive server configuration inside the app** with a **clean, minimalist, fast browser interface** when opened from any device.

---

## Download APK

Click below to download the latest pre-built APK directly:

- **[Download LiteServe-release.apk (Recommended)](https://github.com/kagefortysix/liteserve-android-http-server/releases/latest/download/LiteServe-release.apk)**
- **[Download LiteServe-debug.apk](https://github.com/kagefortysix/liteserve-android-http-server/releases/latest/download/LiteServe-debug.apk)**
- **[View All Releases](https://github.com/kagefortysix/liteserve-android-http-server/releases)**

> **Note:** Enable *Install unknown apps* on your Android device if prompted when installing the APK.

---

## Key Features

### Simple, Minimalist Browser UI
- Clean single-column directory browser with **zero external CDN dependencies** (100% offline/LAN-ready).
- Automatic Light/Dark theme support (or manually selectable from app settings).
- Path breadcrumbs, one-click column sorting (Name, Size, Modified), and optional instant client-side search filter.
- Read-only by default — `Upload` (with drag-and-drop and progress bar), `+ Folder`, and delete controls only appear when explicitly enabled in the app.

### Comprehensive In-App Settings
- **Network & Server:** Custom port (`1024–65535`), bind interface (`0.0.0.0`, Wi-Fi only, `127.0.0.1`, or custom IP), max concurrent connections, socket timeout, HTTP/1.1 Keep-Alive, WakeLock & Wi-Fi Lock, auto-start on boot, and auto-start on app launch.
- **Root Directory & Routing:** Ready-to-use default folder, Android Storage Access Framework (SAF) folder picker, direct filesystem path mode, configurable index files (`index.html`, `index.htm`), directory listing toggle, dotfiles (`.hidden`) toggle, and **SPA Fallback** mode (for React/Vue/Angular apps).
- **Write & Upload Controls:** Master read-only lock, toggleable browser file upload, folder creation, file deletion, configurable max upload size (MB), and overwrite vs. automatic duplicate renaming (`file (1).ext`).
- **Security & Access Control:** HTTP Basic Authentication (username, password, realm), IP filtering (Allow All / Whitelist / Blacklist with single IP, wildcard `192.168.1.*`, and CIDR `192.168.1.0/24` rules), and security headers (`X-Content-Type-Options`, `Referrer-Policy`).
- **HTTP, Performance & Headers:** Automatic **GZIP** compression, **HTTP Range (`206 Partial Content`)** for media streaming and resumable downloads, **ETag (`304 Not Modified`)**, customizable `Cache-Control`, full **CORS** configuration, custom HTTP response headers, custom MIME type overrides, and configurable `Server` header.
- **Browser Appearance:** Custom page title, theme (`Auto`, `Light`, `Dark`), default file sort order, search bar toggle, and footer toggle.
- **Dashboard, QR, Logs & File Browser:** Real-time traffic metrics (uptime, active connections, requests, bytes sent/received), scannable QR code for instant access, persistent foreground service with Stop notification action, live filterable HTTP access logs, built-in root file explorer, and JSON configuration export/import.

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

APKs are also automatically tested, built, and published via [GitHub Actions](https://github.com/kagefortysix/liteserve-android-http-server/actions/workflows/build-apk.yml) on every push to `main`.

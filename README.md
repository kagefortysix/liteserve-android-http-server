# LiteServe — Android HTTP Server

Aplikasi Android HTTP Server (Kotlin + Jetpack Compose Material 3) yang memiliki **pengaturan lengkap di aplikasi**, namun menampilkan **antarmuka browser yang simpel, bersih, ringan, dan bebas bloat** saat dibuka.

## Fitur Utama

### Tampilan Browser (Simpel & Cepat)
- Desain minimalis satu kolom yang responsif di desktop maupun HP (tanpa dependensi CDN eksternal — 100% offline/LAN).
- Otomatis mengikuti tema Terang/Gelap (atau dapat diatur manual).
- Breadcrumb navigasi folder, penyortiran klik kolom (Nama, Ukuran, Diubah), dan filter pencarian cepat.
- Kontrol tulis (`Upload` dengan drag-and-drop & progress bar, `+ Folder`, hapus) hanya muncul jika diaktifkan di pengaturan aplikasi.

### Pengaturan Lengkap di Aplikasi Android
1. **Jaringan & Server**: Port (`1024–65535`), Bind Interface (`0.0.0.0`, Wi-Fi saja, Localhost, IP kustom), batas koneksi maksimal, socket timeout, HTTP Keep-Alive, WakeLock & Wi-Fi Lock, Auto-Start saat Boot / saat buka aplikasi.
2. **Folder Root & Routing**: Mode Folder Bawaan (`www`), SAF Folder Picker (aman di semua versi Android), Direct Path, daftar file index (`index.html, index.htm`), toggle Directory Listing, toggle file tersembunyi (`.dotfiles`), dan mode SPA Fallback (React/Vue/Angular).
3. **Akses Tulis & Upload**: Kunci Read-Only paksa, toggle Upload, Buat Folder, Hapus, batas ukuran maksimal upload (MB), dan opsi timpa file atau auto-rename `(1)`.
4. **Keamanan & Kontrol Akses**: HTTP Basic Auth (Username, Password, Realm), Filter IP (Whitelist / Blacklist dengan dukungan IP tunggal, wildcard `192.168.1.*`, dan CIDR `192.168.1.0/24`), serta header keamanan (`X-Content-Type-Options`, `Referrer-Policy`).
5. **HTTP, Performa & Header**: Kompresi GZIP, HTTP Range / `206 Partial Content` (streaming video/audio & resume download), `ETag` / `304 Not Modified`, `Cache-Control`, CORS lengkap, Custom HTTP Headers, Custom MIME Types, dan header `Server`.
6. **Tampilan Browser**: Judul halaman, Tema (Auto/Light/Dark), Urutan default berkas, toggle kotak pencarian, dan toggle footer.
7. **Monitoring & Utilitas**: Dashboard real-time (uptime, koneksi aktif, request, bandwidth), QR Code siap pindai, Log Akses HTTP live dengan filter & salin, penjelajah Berkas bawaan, serta Export/Import konfigurasi JSON.

## Unduh APK

APK hasil build otomatis tersedia di halaman **Releases** atau tab **Actions** pada repositori ini (`LiteServe-release.apk` / `LiteServe-debug.apk`).

## Build Manual

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleRelease
```

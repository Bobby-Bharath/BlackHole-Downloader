# BlackHole Downloader

**BlackHole Downloader** is a pure Kotlin, local-first Android download manager built with Jetpack Compose — no ads, no tracking.

It combines adaptive multi-threaded HTTP downloads, authenticated cookie support (including Google Drive), `yt-dlp` + FFmpeg video/audio extraction, BitTorrent (`libtorrent4j`), multi-queue scheduling, auto-organize rules with a live Name Formatter, a Playlists Manager, and a modular AniList + RSS Anime Hub inside a **Swiss Glass** UI.

---

## Features

### Engines
- **Adaptive HTTP Engine** (`engine:http`) — Dynamic work-stealing across up to 16 parallel threads, buffered I/O, resume support, and segmented progress tracking.
- **Encrypted Cookie Store** (`core:network`) — Android Keystore AES-256-GCM cookie vault shared between `OkHttp` (Google Drive & authenticated downloads) and `yt-dlp`, with in-app WebView sign-in and Netscape `cookies.txt` import.
- **`yt-dlp` + FFmpeg** (`engine:ytdlp`) — Video and audio extraction with quality presets and one-tap in-app updates.
- **BitTorrent** (`engine:torrent`, `libtorrent4j`) — Magnet links, remote HTTP `.torrent` URLs, sequential downloading, live peer/seed/connection/ratio stats, tracker boosting, `Force Recheck`, auto re-announce on stall, and clear **Seeding** status with a **Stop Seed** control.

### Interface & Experience
- **Swiss Glass Design System** — **Light**, **Dark**, and **AMOLED** themes with 6 selectable accent presets (**Signal**, **Cobalt**, **Emerald**, **Violet**, **Amber**, **Graphite**).
- **Uniform Typography** — Bundled **Archivo** variable sans-serif font (`app/src/main/res/font/archivo_var.ttf`).
- **120Hz Motion & Frosted Glass Navigation** — High-refresh-rate opt-in, frosted floating dock with spring-animated sliding pill indicator, button ripples, animated progress bars with shimmer & trailing particles, smooth tab/page transitions, and full back-gesture navigation.
- **Non-Intrusive Intercept Popup** — Translucent bottom sheet triggered over the browser for HTTP, `yt-dlp`, **magnet links**, and `.torrent` files (pre-fills `&dn=` display names), with inline **Choose/Change folder** and **+ New Queue** controls.

### Organization & Media
- **Multi-Queue Management** — Built-in `Main Queue` and `Download Later` plus custom queues with pause/resume and a global speed limit.
- **Batch Torrents** — Per-file management with file-type badges, stream-while-downloading for videos (`≥ 2 MB`), individual pause/resume, priorities, and smart `Stream`/`Play` visibility (shown only when playable video data exists).
- **Playlists Manager** — Create/delete playlists, reorder items, play externally, export `.m3u` files, and save media files directly from any batch torrent.
- **Open in File Manager** — Quick folder access on every task, individual torrent file, and playlist item.
- **Auto-Organize Rules & Name Formatter** — Route downloads by extension/domain/category and rename with tokens: `{clean}`, `{name}`, `{group}`, `{ep}`, `{res}`, `{codec}`, `{ext}`.
- **Anime Hub** (`feature:anime`) — Modular AniList binding/sync + user-configured RSS feeds with cover art, dynamic tag filters, missing-episode search merge, season folder routing, and 6-hour background new-episode checks via `WorkManager`.

---

## Project Structure

```text
Project_Download/
├── app/              # Compose UI, Swiss Glass theme, MainActivity, InterceptActivity, Settings, Playlists
├── core/
│   ├── model/        # Shared domain models & request types
│   ├── database/     # Room database (downloads, segments, queues, events, rules, torrent files, anime)
│   ├── rules/        # AutoOrganizeEngine & Name Formatter
│   ├── network/      # OkHttp factory, EncryptedCookieStore, BandwidthLimiter, NetworkMonitor
│   └── service/      # DownloadQueueManager, Foreground Service, FormatUtils
├── engine/
│   ├── api/          # Engine interfaces & callbacks
│   ├── http/         # Adaptive work-stealing HTTP engine & GoogleDriveHelper
│   ├── ytdlp/        # yt-dlp + FFmpeg wrapper
│   └── torrent/      # libtorrent4j BitTorrent engine
└── feature/
    └── anime/        # AniList client, release title parser, modular RSS source provider
```

---

## Requirements & Build

- **Android:** 8.0+ (API 26), `arm64-v8a`
- **Toolchain:** JDK 17, Android SDK 35, Gradle Wrapper (`8.11.1`)

### Debug Build
```powershell
.\gradlew.bat :app:assembleDebug
```

### Signed Release Build
1. Generate a keystore (keep it backed up and **never commit it**):
   ```powershell
   keytool -genkeypair -v -keystore blackhole-release.jks -alias blackhole -keyalg RSA -keysize 2048 -validity 10000
   ```
2. Create `keystore.properties` in the project root (already gitignored):
   ```properties
   storeFile=blackhole-release.jks
   storePassword=YOUR_STORE_PASSWORD
   keyAlias=blackhole
   keyPassword=YOUR_KEY_PASSWORD
   ```
3. Build the signed APK:
   ```powershell
   .\gradlew.bat :app:assembleRelease
   ```
   Output: `app/build/outputs/apk/release/app-release.apk`

---

## Privacy
- All downloads, rules, playlists, and settings stay local on your device.
- Saved cookies are encrypted with **Android Keystore (AES-256-GCM)**.
- No ads, analytics, or telemetry.

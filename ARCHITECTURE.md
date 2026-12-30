# Architecture Blueprint — Pure Kotlin Android Download Manager

> **Working Title:** Project Download  
> **Stack:** Pure Kotlin · Jetpack Compose (Material 3) · Coroutines & Flow · Room (SQLite) · OkHttp · Hilt (DI) · Foreground Service + WorkManager  
> **Design Goal:** FDM-level download stability and speed, modern Material 3 UI, non-intrusive intercept popup, unified cookies + `yt-dlp`, smart auto-organization, and a modular AniList-linked anime hub.

---

## 1. High-Level Architecture

The app follows a clean, multi-layer **modular** design so heavy or fast-changing features (`yt-dlp`, torrents, anime source feeds) never destabilize the core HTTP downloader.

```mermaid
flowchart TD
    subgraph UI["UI Layer (Jetpack Compose / Material 3)"]
        Popup["Intercept Popup\n(Translucent Activity + ModalBottomSheet)"]
        Main["Main App\n(Queue · Library · Anime Hub · Settings)"]
        Login["On-Demand Login Sheet\n(System WebView Cookie Capture)"]
    end

    subgraph Core["Orchestration & Rules"]
        Classifier["Link Classifier & Router"]
        Queue["Download Queue Manager\n(Foreground Service + Wake/WifiLock)"]
        Rules["Auto-Organize & Rename Engine"]
        Cookies["Encrypted Cookie Store\n(Android Keystore · Netscape format)"]
    end

    subgraph Engines["Pluggable DownloadEngine Implementations"]
        Http["HttpEngine\n(OkHttp Multi-Thread + Adaptive Fallback)"]
        YtDlp["YtDlpEngine\n(youtubedl-android + FFmpeg)"]
        Torrent["TorrentEngine\n(libtorrent4j / aria2 — Phase 3)"]
    end

    subgraph Data["Persistence & Integrations"]
        DB["Room DB\n(Downloads · Chunks · Rules · Anime Links)"]
        AniList["AniList GraphQL + OAuth2 Client"]
        Sources["Modular SourceProvider Interface\n(RSS / Atom / JSON Feeds & Plugins)"]
        Parser["Release Title Parser\n(Group · Ep · Quality · Codec · Audio)"]
    end

    Popup --> Classifier --> Queue
    Main --> Queue
    Login --> Cookies
    Queue --> Rules
    Queue --> Http
    Queue --> YtDlp
    Queue --> Torrent
    Cookies --> Http
    Cookies --> YtDlp
    Http --> DB
    YtDlp --> DB
    Torrent --> DB
    Sources --> Parser --> AniList --> DB
```

---

## 2. Proposed Gradle Module Layout

Splitting by responsibility keeps builds fast and isolates risky dependencies:

```text
Project_Download/
├── app/                      # Compose UI, MainActivity, InterceptActivity, Navigation, DI wiring
├── core/
│   ├── model/                # Pure Kotlin domain models (DownloadTask, Segment, Rule, MediaItem)
│   ├── database/             # Room DB, DAOs, Entities, Migrations
│   ├── network/              # OkHttp client factory, Encrypted CookieStore, Header helpers
│   ├── rules/                # Auto-organize engine, MIME/extension categorization, rename templates
│   └── service/              # DownloadForegroundService, Notifications, Wake/WifiLock, Queue scheduler
├── engine/
│   ├── api/                  # Shared DownloadEngine interface & progress/state Flow contracts
│   ├── http/                 # Phase 1: Segmented HTTP/HTTPS engine + Drive interstitial detector
│   ├── ytdlp/                # Phase 2: youtubedl-android wrapper, format prober, in-app updater
│   └── torrent/              # Phase 3: BitTorrent / magnet engine with sequential piece priority
└── feature/
    └── anime/                # Phase 3: AniList GraphQL/OAuth, ReleaseParser, SourceProvider API
```

---

## 3. How We Guarantee FDM-Level Stability

1. **Foreground Service Lifecycle:**
   - Dedicated `dataSync` foreground service kept alive only while tasks are active.
   - Partial `WakeLock` + `WifiLock` acquired during active transfers and released immediately on pause/idle.
   - One-time battery-optimization exemption prompt in Settings / onboarding.
2. **Crash-Safe Atomic Persistence:**
   - Every download and **each segment's exact byte offset (`startByte`, `currentByte`, `endByte`)** is persisted to Room on a throttled interval (and immediately on pause, error, or process trim).
   - Direct-to-disk streaming via `RandomAccessFile` / `FileChannel` — zero large in-memory buffers.
3. **Adaptive Multi-Threading & Fallback:**
   - Probe `HEAD` / `GET Range: bytes=0-0` first to inspect `Accept-Ranges`, `Content-Length`, `ETag`, and `Content-Disposition`.
   - Start with configurable segments (default 4–8). If a server returns `200` instead of `206`, `429`, `503`, or drops parallel sockets, automatically scale down to fewer threads (or 1) with exponential backoff.
4. **Refresh Expired Link:**
   - On `403`/`404`/`410` mid-download, allow pasting a fresh URL, verify `Content-Length` / `ETag` compatibility, and resume from the saved byte offset.
5. **Network-Aware Recovery:**
   - Observe connectivity via `ConnectivityManager.NetworkCallback`. Pause cleanly when offline and resume immediately on reconnect (respecting Wi-Fi-only rules).

---

## 4. Key Features Design

### A. Non-Intrusive Intercept Popup
- `InterceptActivity` uses a translucent theme (`Theme.Translucent.NoTitleBar`) and hosts a **Material 3 `ModalBottomSheet`**.
- Triggered by `ACTION_VIEW` (direct links), `ACTION_SEND` (Share Sheet), and an optional clipboard/quick-tile trigger.
- Shows: editable filename, detected size, category/destination folder, thread count (`Auto`), expandable **Advanced** headers (`Cookie`, `Referer`, `User-Agent`, `Authorization`), and **Download / Queue / Start Paused**.
- Dismisses straight back to the previous app without bringing the main window to the foreground.

### B. Unified Encrypted Cookie Store (Phase 2)
- Single source of truth stored per domain using **Android Keystore** encryption.
- Exports on demand to **Netscape `cookies.txt`** format so `yt-dlp` shares the exact same login sessions as `OkHttp`.
- Input options:
  1. On-demand system `WebView` login sheet (`CookieManager` capture).
  2. Import existing `cookies.txt`.
  3. Per-download header override in the popup.

### C. `yt-dlp` Engine (Phase 2)
- Powered by `youtubedl-android` (bundled Python + `yt-dlp` + optional FFmpeg for merging high-res video/audio and audio extraction).
- In-app one-tap **"Update `yt-dlp`"** button (`YoutubeDL.updateYoutubeDL`) so extractor fixes don't require APK rebuilds.
- Build with ABI splits (`arm64-v8a` primary) to keep APK size reasonable.

### D. Auto-Organize & Rename Rules
- Default categories: `Videos`, `Audio`, `APKs`, `Archives`, `Documents`, `Images`, `Torrents`, `Subtitles`.
- Custom rule matching: extension/MIME, domain, source/plugin, keyword/regex.
- Template renaming: e.g. `{anime_title} - E{ep:02d} [{quality}].{ext}`.

### E. AniList + Modular Anime Hub (Phase 3)
- **AniList Integration:** GraphQL API + OAuth2 for metadata binding (canonical title, synonyms, cover art, total episodes, airing schedule) and tracker sync.
- **Strict Separation:** `Downloaded` episode state is tracked locally and separately from `Watched` state on AniList (so grabbing a batch never falsely marks episodes watched).
- **Modular `SourceProvider` Interface:** Core app defines the contract (`search(query)`, `fetchFeed(url)`, `resolveItem(id)`). Sources are user-configured feeds (RSS/Atom/JSON) or decoupled modules.
- **Release Parser & Grouping:** Parses release titles into `[Release Group]`, `Title`, `Episode`, `Resolution`, `Codec`, `Audio`, `Batch`. Groups results under the AniList entry by release group and highlights your preferred quality profile.
- **External Player Handoff:** One-tap open in MPV / VLC with optional prompt on return to increment AniList watched progress.

---

## 5. Core Room Database Schema (Draft)

| Table | Purpose |
| :--- | :--- |
| `downloads` | Task metadata, URL, target URI/path, engine type (`HTTP`/`YTDLP`/`TORRENT`), status, total bytes, downloaded bytes, headers ref, ETag, anime binding ID, timestamps |
| `download_segments` | Per-chunk byte ranges (`downloadId`, `index`, `startByte`, `currentByte`, `endByte`, `status`) for crash-safe HTTP resume |
| `organization_rules` | Priority-ordered rules mapping match criteria (extension, MIME, domain, regex, source) → target folder + rename template + auto-action |
| `cookie_entries` | Encrypted domain-scoped cookies + expiry metadata |
| `anime_bindings` | Cached AniList metadata (id, title, coverUrl, totalEpisodes, status, watchedCount, preferredGroup, preferredProfile) |
| `anime_episodes` | Maps downloaded file IDs to `(anilistId, episodeNumber, releaseGroup, qualityTag)` |

---

## 6. Phased Roadmap

### Phase 1 — Core MVP (Current Target)
- [ ] Gradle multi-module setup (Pure Kotlin + Compose Material 3 + Room + OkHttp)
- [ ] `HttpEngine` with adaptive segmented downloading, pause/resume, backoff retry, and crash recovery
- [ ] `DownloadForegroundService` with rich notifications (speed, ETA, Pause/Resume/Cancel)
- [ ] Translucent `InterceptActivity` popup (`ACTION_VIEW`, `ACTION_SEND`)
- [ ] Main UI: Active / Queued / Completed / Failed tabs + Settings + Auto-Organize rules
- [ ] Refresh Expired Link + network-aware pause/resume

### Phase 2 — Auth & Media Sources
- [ ] Encrypted Cookie Store + on-demand `WebView` login capture + `cookies.txt` import
- [ ] Google Drive virus-scan interstitial handler
- [ ] `YtDlpEngine` (`youtubedl-android` + FFmpeg) with quality/audio selector in the popup
- [ ] One-tap in-app `yt-dlp` updater

### Phase 3 — Torrents & Anime Hub
- [ ] `TorrentEngine` behind `DownloadEngine` (magnet/torrent + sequential episode priority)
- [ ] AniList OAuth2 + GraphQL client
- [ ] Release Title Parser + release-group clustering UI
- [ ] Pluggable `SourceProvider` interface + RSS/feed auto-catch notifications
- [ ] External player handoff + AniList progress sync prompt

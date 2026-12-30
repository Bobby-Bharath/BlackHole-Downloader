# BlackHole Downloader — Complete UI & UX Blueprint

> **Version:** Based on `v0.8.2`  
> **Purpose:** Reference blueprint for redesigning **every page, modal sheet, and component** cleanly—including a full multi-screen **Settings** architecture—without breaking any underlying engines (`HTTP`, `yt-dlp`, `BitTorrent`, `Room`, `AniList`).

---

## 1. Design System & Tokens

| Token | Current Value | Role |
| :--- | :--- | :--- |
| `Void` | `#060709` | App background canvas (OLED-friendly) |
| `Surface` | `#101216` | Modal sheets & dialogs |
| `SurfaceElevated` | `#161920` | Primary cards, active download rows, floating nav |
| `SurfaceHigh` | `#1E222B` | Active tab pill, circular icon buttons, chips |
| `Border` | `#232732` | 1dp hairline card/control strokes |
| `TextPrimary` | `#F3F6FB` | Titles, big numbers, primary labels |
| `TextSecondary` | `#9AA3B2` | Metadata, subtitles, inactive tabs |
| `TextMuted` | `#636B79` | Timestamps, dividers, counts |
| `Accent` | `#8CA6DB` | Primary CTA, sparkline, active tab underline, segment fill |
| `Success` | `#4ADE80` | Completed state, Doctor OK, online dot |
| `Warning` | `#FBBF24` | Paused event, low-storage/duplicate warning |
| `Danger` | `#F87171` | Failed state, destructive delete, offline dot |

**Category Dot Palette:**  
`Video #A78BFA` · `Audio #38BDF8` · `Archive #FBBF24` · `APK #4ADE80` · `Document #60A5FA` · `Image #F472B6` · `Torrent #FB923C` · `Subtitle #94A3B8` · `Other #CBD5E1`

**Typography & Geometry:**
- **Screen titles:** `28sp Bold`
- **Hero speed:** `40sp Bold` (unit `16sp` secondary)
- **Card corners:** `18–24dp` (`20dp` standard, `24dp` hero, `32dp` floating nav)
- **Borders:** Subtle `1dp` hairline on elevated cards; **flat transparent** rows for History items
- **Icon containers:** `44–46dp` rounded square (`14dp`) + `10dp` corner category dot
- **Action buttons:** `40dp` circular surface button on right edge of rows

---

## 2. Global Navigation Shell

```text
┌─────────────────────────────────────────────┐
│  [ Screen Content Area (scrolls behind nav) ]│
│  bottom padding: 108dp                      │
│                                             │
│  ┌────────────────────────────────┐  ┌───┐  │
│  │ Downloads  Anime  Rules  Settings│ │ + │  │
│  └────────────────────────────────┘  └───┘  │
└─────────────────────────────────────────────┘
```

- **Tab 0:** `Downloads` (`+` opens New Download popup)
- **Tab 1:** `Anime` (`+` opens Add RSS Feed or Add Download)
- **Tab 2:** `Rules` (`+` opens New Auto-Organize Rule dialog)
- **Tab 3:** `Settings` (`+` hidden or opens quick action)
- **Selection Mode Override:** Replaces the floating pill nav with a **Bulk Action Bar** (`Select All · Resume · Pause · Delete · Close`).

---

## 3. Page-by-Page Blueprint

### Page 1 — `Downloads`
1. **Header:** `Downloads` title + live network dot (`Wi-Fi · Ready` / `Cellular · Ready` / `Offline`) + circular **Search** & **View/Sort** buttons.
2. **Collapsible Search Bar:** Inline text field with clear button (shown when Search toggled).
3. **Hero Live Throughput Card:**
   - Top row: `LIVE THROUGHPUT` dot label + huge live speed (`18.9 MB/s`) + circular **Pause All / Resume All** button.
   - Middle: **Dot-grid area sparkline** (`Canvas`, 28 samples).
   - Footer: `Active X · Free space Y GB`.
   - Tap → opens **Live Throughput Sheet**.
4. **Queue Selector Row:** `All Queues` · `Main Queue (n)` · `Download Later (n)` · custom queues · `+ Queue` · `Start/Pause Queue`.
5. **Underlined Status Tabs (with live counts):** `All` · `Downloading` · `Completed` · `Paused` · `Failed`.
6. **Category Dot Pills:** Horizontally scrollable pills showing only categories with ≥ 1 item (`Video 7`, `Archive 3`).
7. **`In progress` Section:** Highlighted elevated cards (`speed · ETA · % · done/total · engine`) + **real multi-segment bar** + right circular Pause button.
8. **`History` Section:** Flatter borderless rows (`Paused` / `Completed` / `Failed`) + right circular Resume / Open / Retry button.
9. **Empty State:** Minimal icon/dot mark + `"Nothing here yet"` + hint.

---

### Modal 1A — `Download Details Sheet`
1. **Header:** `CategoryIconBadge` + file name (2 lines max) + `Status · Engine`.
2. **Progress Header:** Segmented bar + big `%` (`12.2%`) + `done / total`.
3. **Quick Action Row:** `Pause/Resume` (primary) · `Open/Play` · `More (⋮)` (`Refresh Link`, `Copy URL`, `Share Link`, `Delete Record`, `Delete + File`).
4. **Segmented Inner Tabs:**
   - **`General`:** Status, Engine, Size, Downloaded, Category, Threads/Seeds, Save Path, URL, **Queue switcher chips**, `Copy URL`.
   - **`Speed`:** 4 mini stat cards (`Current`, `Average`, `Peak`, `Time`) + **Live per-download sparkline** + *(Torrents only)* **Torrent Details card** (`State`, `Seeds`, `Peers`, `Connections`, `Upload Speed`, `Uploaded + Ratio`, `Pieces`, `Sequential`, **`Force Recheck`** button).
   - **`Files` *(Torrents)*:** `All` / `None` header + per-file rows showing **state-aware controls**:
     - *Completed:* Green `Play` button + `Open / Play`, `Copy path`, `Delete file`.
     - *Incomplete:* Checkbox + `done/total · % · speed/Paused/Skipped` + progress bar + **Stream/Play icon** (for video ≥ 2 MB) + **Pause/Resume** (only shows Pause when whole batch is active) + `⋮` (`Play while downloading`, `Priority: High/Normal/Low/Skip`, `Copy path`, `Delete file`).
   - **`Segments` *(HTTP)*:** `X/Y complete` + per-segment horizontal progress bars.
   - **`Log`:** Timestamped persistent event feed (`QUEUED`, `STARTED`, `PAUSED at X% (Y/Z)`, `RESUMED`, `FAILED`, `COMPLETED`, `RECHECK`).

---

### Modal 1B — `New Download / Intercept Popup`
Used both as the **translucent overlay Activity** (from browser `ACTION_VIEW` / `ACTION_SEND` / `magnet:`) and from the `+` button:
1. **Header:** `New Download` + live probe spinner (`Checking link...`).
2. **Engine Toggle Row:** `Direct HTTP` · `Video / yt-dlp` · `Saved cookies active` badge.
3. **Probe Status Badges *(HTTP)*:** Size badge + `Multi-thread & Resume` / `Single stream`.
4. **Quality Preset Row *(`yt-dlp`)*:** `Best Video (MP4)` · `1080p HD` · `720p HD` · `480p` · `Audio Only (M4A)` · `Audio Only (MP3)`.
5. **Warnings:** Duplicate link alert (`⚠ Already queued`) + Low storage alert (`⚠ Need X, only Y free`).
6. **URL Input:** Multi-line (one link per line for **batch enqueue**) + inline **`TXT`** file import button.
7. **File Name Input** *(hidden in multi-URL batch mode)*.
8. **Queue Selector Chips:** `Main Queue` · `Download Later` · custom queues.
9. **Category Chips:** Horizontal row with resolved destination folder preview.
10. **Threads Slider *(HTTP)*:** `1–16 threads`.
11. **Wi-Fi-Only Switch.**
12. **Expandable Advanced Headers:** `Referer`, `User-Agent`, `Cookie`.
13. **Footer Buttons:** `Queue Paused` (outlined) · `Download` / `Add N` (primary).

---

### Modal 1C — `View & Sort Sheet`
- **Sort by:** `Smart` · `Created` · `Name` · `Size` · `Progress` · `Speed` + `Asc / Desc`.
- **Density:** `Comfortable` · `Compact`.
- **Quick Task Actions:** `Select tasks` · `Pause All` · `Resume All` · `Clear completed records (files kept)`.

---

### Modal 1D — `Live Throughput Sheet` *(to upgrade from current AlertDialog)*
- Big speed readout + full sparkline (`Download` solid line)
- 3 stat boxes: `Active` · `Queued` · `Retrying / Failed`
- `Pause All` · `Resume All` pill buttons
- `Free space` bar

---

### Page 2 — `Anime Hub`
Top section chips (`Library` · `AniList` · `Sources`) + AniList OAuth token key icon.
- **`Library`:**
  - `Auto-check new episodes` card (6h toggle + manual `Check` button).
  - Bound series cards: **AniList cover art poster** (`54×76dp`), title, `Downloaded` vs `Watched` count, `- / Ep X / +` sync controls, `Find Releases` button, Delete.
- **`AniList`:** Search bar + live GraphQL result cards with cover art, episode count, score, status, **`Bind`** button.
- **`Sources`:**
  - Search bar + `Configured RSS Sources` card list (toggle, delete, `+ Add Feed`).
  - Results header: `Showing X of Y` + **`Batch All (N)`** dialog (Series/Season/Movie/OVA folder preview + presets + `Prefer Magnet`) + **`Missing (<Group>)`**.
  - Release Group chips + collapsible **`Filters`** toggle (`Quality`, `Codec`, `Sound`, `All Types / Single Ep / Batches`).
  - Release cards: `[Group] Title`, metadata (`source · size · seeders`), parsed tag chips, **`Magnet`** + **`.torrent`** buttons.

---

### Page 3 — `Rules (Auto-Organize)`
- Built-in extension sorting summary header (future upgrade: list & toggle built-in categories!).
- Custom rule cards: Name, condition summary (`ext`, `domain`, `fmt`, `→ Folder`), enable switch, delete.
- **`Add / Edit Rule Dialog`:** Name, Extensions, Domain contains, Subfolder, **Name Formatter** input + clickable token chips (`{clean}`, `{name}`, `{group}`, `{ep}`, `{res}`, `{codec}`, `{ext}`) + **live preview**, Category chips.

---

### Page 4 — `Settings` *(Recommended Full Redesign: Hub → Sub-Pages)*
Instead of one long scrolling screen, split Settings into a clean **Flux-style Hub + dedicated sub-pages**:

```text
Settings Home
├── Search settings...
├── [Accounts & Cookies]  → Saved domains · WebView login · cookies.txt · AniList token
├── Personal
│   ├── General           → Default folder · Auto-resume · Keep awake · Links & Defaults
│   ├── Appearance        → Theme (OLED/Dark/Light/System) · Accent · Density · Units (MB/MiB)
│   └── Notifications     → Completion (Open/Share) · Failures · New anime episodes
├── Engines
│   ├── Download          → Threads · Max concurrent · Global speed limit · Retries · Duplicate policy
│   ├── BitTorrent        → DHT · Sequential default · Seed after complete · Tracker Boost
│   └── yt-dlp            → Version · Update channel · Update button · Default quality/format
└── Maintenance
    ├── Doctor            → Live checks (Notifications, Battery, Storage, Network, Engines)
    ├── Backup & Restore  → Export/Import JSON (Rules, RSS sources, Queues, AniList library)
    └── About BlackHole   → Dotted vortex logo · Version · Local-first / No ads badge
```

---

### Utility Activity — `LoginWebViewActivity`
Minimal system `WebView` with top close/URL bar and bottom **`Save Cookies & Done`** bar (no tabs/bookmarks/browser chrome).

---

## 4. Reusable Component Inventory (for clean redesign)
- `BlackHoleLogoMark` (dotted vortex icon usable in About & empty states)
- `LiveThroughputCard` + `SpeedSparkline`
- `SegmentedProgressBar`
- `CategoryIconBadge`
- `FloatingPillNavBar` + `SelectionActionBar`
- `DownloadRowCard` (`Comfortable` / `Compact` / `Highlighted` / `Selected`)
- `SettingsRowCard` + `SettingsGroupCard` + `SettingsSubPageScaffold`
- `StatusBadge` / `DoctorRow` / `StatMiniCard`
- `ConfirmSheet` / `EmptyStateView`

---

## 5. Suggested Redesign Order (Zero Risk to Engines)
1. **Settings Hub + Sub-Pages** (biggest UX cleanup right now — cleanly separates General, Appearance, Download, BitTorrent, `yt-dlp`, Cookies, Doctor, About).
2. **Live Throughput Sheet + Download Row / Card polish** (spacing, typography, swipe actions or subtle polish).
3. **Anime Hub visual polish** (cover art grid/cards, cleaner filter sheet, empty states).
4. **Rules page polish** (show built-in categories + edit existing custom rules).
5. **Final `v1.0.0` polish** (Backup/Restore JSON, Git checkpoint, package rename, signed release APK).

# Phobe Autopilot

**Phobe Autopilot** is a native Android website monitoring app built with Kotlin, Jetpack Compose, Material 3, Room, DataStore, WorkManager, OkHttp, and an allowlisted Android WebView.

It performs scheduled, **read-only** checks on websites you own or have verified—tracking uptime, load time, HTTP status codes, broken internal links, SEO tags (`<title>`, meta description, `H1`–`H3` headings), content changes, and page screenshots.

## Key Features

- **Home Dashboard**: Displays greeting, live monitoring status (`Ready`, `Running`, `Paused`), global start/pause toggle, active monitor cards, upcoming WorkManager checks, and a friendly empty state when no monitors exist.
- **Monitor Setup**: Supports `Website Check`, `Site Crawl`, `Content Change`, and `Screenshot` modes, live URL validation, Mobile/Desktop/Both viewports, 1–10 minute max run duration, frequency (`Once`, `Hourly`, `Daily`, `Weekly`), and notification switches. Paste any valid public website URL and tap **Save and Start** to open it immediately in Live View and schedule checks.
- **Runs (Live View & History)**:
  - Embedded WebView showing the target site with a header bar (site name, URL, viewport, start time, run count, status badge, Stop/Start, screenshot capture, reload).
  - Domain allowlisting keeps navigation inside the monitor's domain and its subdomains.
  - Read-only JavaScript extracts only page title, meta description, headings, link count, and text snapshot (no ad clicks, form submissions, or simulated engagement).
  - History list with tappable run detail sheet (SEO tags, broken links, content change summary, captured screenshot) and CSV export via `FileProvider`.
- **Network Profiles**: Choose between `Direct (no proxy)`, `Company Proxy`, `Custom Proxy`, or add your own HTTP/SOCKS5 proxy profile with optional credentials and a live connection test. No automatic proxy rotation is performed.
- **Account & Reports**: Local profile editing, dark mode toggle, notification preferences, default check interval, weekly report generation/export, Privacy Policy, Terms of Use, and one-tap **Delete my data**.

## Privacy Notice

All automation in Phobe Autopilot is strictly **read-only**:

1. **Local-first storage**: Monitors, check results, text snapshots, screenshots, reports, and optional proxy configurations are stored locally on your device using Room and DataStore.
2. **Responsible monitoring**: Only monitor websites you own or have permission to inspect.
3. **No deceptive automation**: The app never generates fake traffic, clicks ads, submits forms, resets device identifiers, rotates proxies, or attempts to evade detection.
4. **Honest User-Agent**: Outbound requests identify themselves as `PhobeAutopilot/1.0`.

## Project Setup

1. Open the repository in **Android Studio** (or build via Gradle CLI).
2. Ensure JDK 17+ and Android SDK matching `compileSdk` in `app/build.gradle.kts` are installed.
3. Build the debug APK:
   ```bash
   ./gradlew assembleDebug
   ```
4. Run unit and Robolectric tests:
   ```bash
   ./gradlew :app:testDebugUnitTest
   ```

## Architecture

- `app/src/main/java/com/example/core/` — Domain enums, `UrlValidator`, `DomainAllowlist`, and `ContentComparator`.
- `app/src/main/java/com/example/data/db/` — Room entities, DAOs, and `PhobeAutopilotDatabase` (with `MIGRATION_1_2`).
- `app/src/main/java/com/example/data/prefs/` — DataStore `AppPreferencesRepository`.
- `app/src/main/java/com/example/data/repo/` — `PhobeRepository` and `ReportExporter`.
- `app/src/main/java/com/example/network/` — `OkHttpClientFactory` (Direct/HTTP/SOCKS5), `DomainVerifier`, and `HtmlInspector`.
- `app/src/main/java/com/example/work/` — `MonitorCheckRunner`, `MonitorCheckWorker`, `WeeklyReportWorker`, `MonitorScheduler`, and `NotificationHelper`.
- `app/src/main/java/com/example/ui/` — Material 3 theme, custom fonts (`Space Grotesk`, `Plus Jakarta Sans`, `JetBrains Mono`), `MainViewModel`, reusable components, and all five screens.

## Screenshots

Emulator screenshots are not generated in this headless build container. Run the app on an Android device or emulator to preview Home, Monitor Setup, Runs (Live View & History), Network, and Account.

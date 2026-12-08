# ServerWatch – Uptime Monitor for Android

[![Android CI](https://github.com/umair935/ServerWatch-Android/actions/workflows/android.yml/badge.svg)](https://github.com/umair935/ServerWatch-Android/actions/workflows/android.yml)

**Know the moment your website, API or server goes down.**
ServerWatch checks your services on a schedule, alerts you when they go down or come back, warns before SSL certificates expire, and keeps uptime statistics and incident history — all on your phone, with no backend and no subscription.

Built with **Java · XML · Room (SQLite) · WorkManager** in Android Studio.

![Feature graphic](store/feature_graphic_1024x500.png)

## Features
| Area | What it does |
|---|---|
| Monitors | Website (HTTP 2xx/3xx), **Keyword** (page must contain text) and **TCP port** checks; interval 15 min – 24 h; timeout 5–30 s |
| Background checks | WorkManager periodic work (15 min), network constraint, skips checks while offline, survives reboots |
| Alerts | Down alert with reason, Recovered alert with downtime, **SSL expiry warning** (≤14 days), failures confirmed by a retry |
| Dashboard | Overall status, Up/Down/Paused counts, 24-hour uptime, average response, "Check all now" |
| Monitor detail | Status and duration, uptime 24h/7d/30d, SSL certificate expiry, response-time chart, recent checks and incidents, Check now, Pause, Open |
| Incidents | Full outage history with start time, duration and cause; filter Ongoing / Resolved |
| Data | CSV export (Storage Access Framework), retention 7/30/90 days, clear history |
| Accounts | Local register/login with salted PBKDF2-SHA256 hashes, edit profile, change password, delete account |
| Quality | Material 3, dark mode, edge-to-edge (Android 15+), validation, accessibility labels, R8 shrinking |
| Tests | 23 JUnit tests, including real HTTP/TCP checks against a local test server |

## Tech
- **minSdk 26 (Android 8.0) · targetSdk 36 (Android 16)**
- Room tables: `users`, `monitors`, `checks`, `incidents`
- `MonitorChecker` uses `HttpURLConnection` / `Socket` and reads the HTTPS certificate expiry

## Project structure
```
app/src/main/java/com/serverwatch/app/
├── ServerWatchApp.java        Application: theme, channels, schedule background work
├── data/                      Entities, DAOs, AppDatabase, UptimeStats
├── monitor/                   MonitorChecker, MonitorRepository, CheckWorker, WorkScheduler, NotificationHelper
├── ui/auth/                   Login, Register
├── ui/main/                   MainActivity (bottom navigation)
├── ui/dashboard/              DashboardFragment
├── ui/monitors/               MonitorsFragment, AddEditMonitorActivity, MonitorDetailActivity, ResponseChartView
├── ui/incidents/              IncidentsFragment
├── ui/profile/                Settings (ProfileFragment), PrivacyPolicyActivity
└── util/                      UrlUtils, Formatters, CsvBuilder, PasswordUtils, Validator, Prefs …
```

## Download the APK (no Android Studio needed)
Every push is built and tested by GitHub Actions. Go to **[Releases](https://github.com/umair935/ServerWatch-Android/releases/latest)**, download `ServerWatch-v1.0.0.apk` on your Android phone (8.0+), open it and allow "Install unknown apps".

## Run it
1. Android Studio → **File → New → Project from Version Control** → `https://github.com/umair935/ServerWatch-Android.git`
2. Wait for Gradle sync → press **Run ▶** (emulator or phone with USB debugging).
3. Unit tests: right-click `app/src/test` → **Run Tests** (or `gradlew test`).

## Publish it
See **[PLAY_STORE_GUIDE.md](PLAY_STORE_GUIDE.md)**. Icon, feature graphic, listing text and privacy policy are in `store/`.

> Only monitor services you own or are allowed to monitor.

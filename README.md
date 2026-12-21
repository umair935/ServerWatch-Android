# ServerWatch

An Android app that checks your websites, APIs and servers on a schedule and notifies you when one goes down, when it comes back, and before its SSL certificate expires. Everything runs on the phone: no backend and no account on any server.

[![Android CI](https://github.com/umair935/ServerWatch-Android/actions/workflows/android.yml/badge.svg)](https://github.com/umair935/ServerWatch-Android/actions/workflows/android.yml)
![Java](https://img.shields.io/badge/Java-17-ED8B00?style=flat&logo=openjdk&logoColor=white)
![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat&logo=android&logoColor=white)
![Room](https://img.shields.io/badge/Room-SQLite-003B57?style=flat&logo=sqlite&logoColor=white)

<p align="center"><img src="docs/images/poster.jpg" alt="ServerWatch overview" width="460"></p>

## Screenshots

<p>
  <img src="docs/images/01-status-at-a-glance.jpg" alt="Status at a glance" width="49%">
  <img src="docs/images/02-alerts-that-tell-you-why.jpg" alt="Alerts that tell you why" width="49%">
  <img src="docs/images/03-every-monitor-in-one-list.jpg" alt="Every monitor in one list" width="49%">
  <img src="docs/images/04-30-days-of-uptime.jpg" alt="30 days of uptime" width="49%">
  <img src="docs/images/05-status-on-your-home-screen.jpg" alt="Status on your home screen" width="49%">
</p>

## Features

- Three kinds of checks: a website (any 2xx or 3xx counts as up), a keyword that must appear on the page, and an open TCP port
- Check interval from 15 minutes to 24 hours and a timeout from 5 to 30 seconds per monitor
- Background checks with WorkManager; they skip while the phone is offline and continue after a reboot
- A failure is retried once before it counts, so a single dropped request does not send an alert
- Down alerts with the reason, recovery alerts with how long it was down, and a warning 14 days before an HTTPS certificate expires
- Up to 100 monitors per account; background checks run 6 at a time
- Dashboard with up, down and paused counts, 24-hour uptime and average response time; pull down to check everything
- Monitor detail with 30 daily uptime bars, uptime for 24 hours, 7 days and 30 days, a response-time chart (24h / 7d / 30d), recent checks and incidents
- Groups such as "Client A" or "Production", with a filter chip for each group
- Swipe a monitor to pause or resume it, with Undo
- Share a status report of all monitors or of one monitor through any app
- Home-screen widget with the overall status, counts and a refresh button
- "Check again" button on outage notifications
- Incident history with start time, duration and cause
- CSV export through the system file picker, and history kept for 7, 30 or 90 days
- Local accounts with salted PBKDF2-SHA256 password hashes, and an optional fingerprint / face / screen-lock app lock
- Material You: colours from the wallpaper on Android 12+, dark mode, animated splash screen, onboarding and Material motion between screens

## How it works

`CheckWorker` runs every 15 minutes and asks `MonitorRepository` which monitors are due. `MonitorChecker` does the actual check with `HttpURLConnection` or a plain `Socket`, and for HTTPS it reads the certificate expiry date from the connection. Results, incidents and monitors are stored in Room in four tables: `users`, `monitors`, `checks` and `incidents`. Database version 2 adds the monitor group with a migration, so existing data is kept.

Uptime is calculated from the stored checks, and 9,999 successful checks out of 10,000 show as 99.99%, not 100%.

## Tests

23 JUnit tests in `app/src/test`. The checker tests run real HTTP and TCP checks against a small server started inside the test.

```bash
./gradlew testDebugUnitTest
```

## Project structure

```
app/src/main/java/com/serverwatch/app/
  ServerWatchApp.java   theme, notification channels, schedules the background work
  data/                 Room entities, DAOs, database, uptime statistics
  monitor/              MonitorChecker, MonitorRepository, CheckWorker, notifications
  ui/                   splash, onboarding, app lock, login, dashboard, monitors, incidents, settings
  widget/               home-screen widget
  util/                 URL checks, formatting, CSV export, password hashing, validation
```

## Getting started

Open the project in Android Studio, wait for the Gradle sync and run it on a phone or emulator with Android 8.0 or newer.

A debug APK is built by GitHub Actions on every push. It is attached to the run as an artifact, and to a GitHub Release when a version tag is pushed.

Only monitor services you own or are allowed to check.

## License

MIT

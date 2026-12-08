# ServerWatch – Play Store Publishing Guide

Follow these steps in order. (Har step ek ek kar ke karein.)

---

## 0. Before you start – make the app yours

1. **Change the package name.** `com.serverwatch.app` may already be taken on Play.
   In `app/build.gradle` change `applicationId` to something unique, e.g. `com.umair935.serverwatch`.
   (Only `applicationId` needs to change; the Java package can stay as it is.)
2. **Put your email in the privacy policy.** Replace `your-email@example.com` in:
   - `app/src/main/res/values/strings.xml` (string `privacy_policy_html`)
   - `store/privacy_policy.html`
3. Optional: change the app name in `strings.xml` → `app_name`.

---

## 1. Open and run the project

1. Install the latest **Android Studio**.
2. *File → Open* → select the `ServerWatch` folder (or *File → New → Project from Version Control* with `https://github.com/umair935/ServerWatch-Android.git`). Let Gradle sync finish (first time takes a few minutes; it downloads everything).
3. Run on an emulator or your phone (*Run ▶*).
4. Test: register → add a monitor for `https://example.com` → tap **Test connection** (should show 200 OK) → save → the dashboard turns green. Then add a monitor for a URL that does not exist (e.g. `https://does-not-exist.invalid`) → it shows **Down** and you get an outage notification.

> If Android Studio offers to "upgrade Android Gradle Plugin", you can accept it.

---

## 2. Create a signing key (one time only – keep it safe forever!)

In Android Studio: **Build → Generate Signed App Bundle / APK → Android App Bundle → Create new…**

- Key store path: somewhere **outside** the project, e.g. `D:\keys\serverwatch.jks`
- Set a strong password, alias `serverwatch`, validity 25+ years.

Then create a file `keystore.properties` in the project root (it is already in `.gitignore`):

```properties
storeFile=D:/keys/serverwatch.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=serverwatch
keyPassword=YOUR_KEY_PASSWORD
```

⚠️ **If you lose this key or password you can never update the app.** Back it up (Google Drive / USB).
(Play App Signing in the console also keeps a copy of the app-signing key for you.)

---

## 3. Build the release file (.aab)

Android Studio → **Build → Generate Signed App Bundle / APK → Android App Bundle → release**

or in the terminal:

```
gradlew bundleRelease
```

Output: `app/build/outputs/bundle/release/app-release.aab` ← this is what you upload.

Each time you upload a new version, increase `versionCode` (1 → 2 → 3…) and `versionName` in `app/build.gradle`.

---

## 4. Google Play Console account

1. Go to <https://play.google.com/console> → create a developer account (one-time US$25 fee, ID verification).
2. **Personal accounts created after 13 Nov 2023:** you must run a **closed test with at least 12 testers, opted in for 14 days in a row**, before you can apply for Production. Start arranging 12 Gmail users (friends, classmates) early.

---

## 5. Create the app in Play Console

**Create app** → Name: *ServerWatch – Uptime Monitor* → App → Free.

### Main store listing (copy from `store/STORE_LISTING.md`)
- App name, short description, full description
- App icon: `store/icon_512.png`
- Feature graphic: `store/feature_graphic_1024x500.png`
- Phone screenshots: at least 2 (take them from the emulator: Dashboard, Monitors, Add monitor, Monitor detail, Incidents – dark mode looks great too)
- Category: **Tools** (or Productivity) · Contact email

### App content (Policy → App content) – answers for ServerWatch
| Section | Answer |
|---|---|
| Privacy policy | URL of your hosted `store/privacy_policy.html` (see step 6) |
| Ads | No, the app has no ads |
| App access | All functionality available without special access (users create a local account inside the app) |
| Content rating | Fill the questionnaire → utility app, no violence etc. → usually "Everyone" |
| Target audience | 18+ (or 13+) – not designed for children |
| Data safety | **No data collected or shared** – everything is stored on the device. The app only sends check requests to the URLs/hosts the user adds; nothing goes to the developer. Data can be deleted in-app (Settings → Delete account). |
| Health apps declaration | Not a health app – answer No. |
| Government app / Financial features / News | No |

### Testing → Closed testing
1. Create track → upload `app-release.aab` → add release notes.
2. Testers → create email list with your 12+ testers → save → copy the opt-in link and send it to them.
3. After 14 days: **Dashboard → Apply for production** → answer the questions honestly (what you tested, what feedback you fixed).
4. Once approved: **Production → Create release** → upload the same/newer `.aab` → roll out. Review usually takes from a few days up to about a week.

---

## 6. Host the privacy policy (free)

Any public URL works. Easiest options:
- **GitHub Pages:** create a repo, upload `privacy_policy.html` as `index.html`, Settings → Pages → enable.
- **Google Sites:** create a page and paste the text.

Put that URL in Play Console → App content → Privacy policy.

---

## 7. Checklist before submitting

- [ ] `applicationId` changed to your own
- [ ] Your email in both privacy policies
- [ ] `versionCode` increased for every upload
- [ ] Tested on Android 13+ (notification permission prompt) and that background checks run (leave the phone for 30+ minutes; Settings → Battery optimisation if they are delayed)
- [ ] Release `.aab` signed with your key, key backed up
- [ ] Store listing + screenshots + Data safety + Health declaration done

Good luck! 🚀

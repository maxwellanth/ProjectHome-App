# ProjectHome

A **monochromatic, ADHD-proof Android Home launcher** (`CATEGORY_HOME`) with dynamically evolving project dashboards, an intelligent Focus Coach, a built-in live coding agent with hot-reloading HTML/CSS/JS widgets, and a **1-tap in-app self-updater**.

## Highlights
- **Asymmetric Swipe Navigation**:
  - **Swipe Left (Page 0) — Command Center**: Neutral grayscale portfolio overview, Focus Coach recommendation, cross-project active roadblocks, and 1-tap Update button.
  - **Center (Page 1) — Home Launcher**: Transparent live Android wallpaper, monochrome-filtered app icons (ON by default), live Focus Pill / Sprint countdown, searchable All-Apps Drawer, and a 5-second **Distraction Friction Gate** for user-flagged apps.
  - **Swipe Right (Pages 2..N) — Dynamic Monochromatic Project Dashboards**: Strict single-hue tonal worlds that evolve across `Spark → Building → Velocity → Shipped` (`0% → 100%`) across 6 procedural motifs, with inverted monochrome tension framing when roadblocks are active.
- **Built-In Live Agent & Hot-Reloading Code Widgets**:
  - Prompt the agent from any screen to mutate projects, phases, tasks, roadblocks, slice overwhelming tasks into 2-minute micro-steps, redesign themes, or code/hot-reload interactive monochrome HTML/CSS/JS widgets bridged via `window.ProjectHome` (with Code Inspector & 1-tap Rollback).
  - Supports **Google Gemini API**, **OpenAI-compatible endpoints** (encrypted via `AndroidKeyStore`), and an **Offline Local Mode** out of the box.
- **1-Tap In-App Self-Updater**:
  - Pre-configured for `maxwellanth/ProjectHome-App` GitHub Releases (or any Direct APK URL in **Settings → App Updates**).
  - Push a `v*` tag (e.g. `v1.0.1`) or run the **Build & Publish ProjectHome APK Release** GitHub Actions workflow to publish a new APK release, then tap the Update icon in Command Center on your phone.

## Persistent Signing for Seamless In-Place Updates
Android requires future update APKs to be signed with the **same keystore** as the installed app. To enable automatic signed release builds in `.github/workflows/release-apk.yml`:

1. Generate a personal keystore once on your machine:
   ```bash
   keytool -genkeypair -v -keystore projecthome-release.jks \
     -alias projecthome -keyalg RSA -keysize 2048 -validity 10000
   ```
2. Base64-encode the keystore and add these 4 repository secrets under **Settings → Secrets and variables → Actions** (or via `gh secret set`):
   - `ANDROID_KEYSTORE_BASE64` — output of `base64 -i projecthome-release.jks | tr -d '\n'`
   - `ANDROID_KEYSTORE_PASSWORD` — your keystore password
   - `ANDROID_KEY_ALIAS` — `projecthome`
   - `ANDROID_KEY_PASSWORD` — your key password

Once configured, every release tag (`v1.0.1`, `v1.0.2`, ...) automatically stamps `versionName` and an incrementing `versionCode` and publishes a consistently signed release APK that upgrades in place without uninstalling.

## Build & Test
```bash
./gradlew testDebugUnitTest assembleDebug
```
The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

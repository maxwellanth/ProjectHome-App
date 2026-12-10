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
  - Pre-configured for `maxwellanth/ProjectHome` GitHub Releases (or any Direct APK URL in **Settings → App Updates**).
  - Push a `v*` tag (e.g. `v1.0.1`) or run the **Build & Publish ProjectHome APK Release** GitHub Actions workflow to publish a new APK release, then tap the Update icon in Command Center on your phone.

## Build & Test
```bash
./gradlew testDebugUnitTest assembleDebug
```
The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

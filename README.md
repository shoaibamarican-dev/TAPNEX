# Nexo Editor — Android project

This project wraps the supplied single-file Nexo Editor UI in Capacitor and adds a custom Android plugin for system media picking, Unity LevelPlay ad units, credit balance and MP4 export.

## App identity

- App name: **Nexo Editor**
- Android application ID: `com.nexo.editor`
- Minimum Android version configured by the preparation script: Android 10 (API 29)
- App logo: supplied NEXO EDITOR artwork, used in the UI and Android launcher icon

## Features included in this source

- Existing editor UI and editing workspace are retained from the supplied `Editor (12).html` source.
- Android system document/gallery picker for videos, photos and audio; selected files are copied into app-private storage so the WebView can reopen them.
- Native MP4 export using AndroidX Media3 Transformer, with H.264 video and AAC audio output, native progress events and cancel action.
- Native export currently applies main-track clip order, trim in/out, constant clip speed, crop rectangle and crop rotation; image clips can be included with a still duration.
- Separate audio-lane sources imported using the Android picker are passed to the native composition. The audio track is placed at its editor timeline offset.
- Unity LevelPlay Android SDK initialization and the supplied rewarded, interstitial and banner ad-unit identifiers.
- Rewarded-ad callback adds 5 credits only after LevelPlay reports the reward. A successful MP4 export costs 5 credits; a failed/cancelled export does not deduct credits.
- Credit balance stored in Android SharedPreferences.
- Native Android back-button event closes the editor/picker/modal in a sensible order.
- Welcome/project-created/export-completed community popup. Configure its WhatsApp invite URL in `www/nexo-config.js` before release.
- GitHub Actions debug APK build workflow.

## Important limitations (read before distributing)

This is a working implementation source, **not a device-tested final APK**. It has not been built and exercised on your Android phone in this environment. The GitHub Actions workflow is provided to produce a debug APK after you push the project; its first run may expose Gradle/SDK issues that need correction.

The original browser editor contains more preview/editing features than the native export path currently renders. Export currently does **not** render timeline transitions, overlay video/image lanes, text overlays, visual filters, noise reduction, or per-track volume percentages. The existing editor still shows those controls in its preview UI, so do not assume those effects will appear in the exported file yet. Global mute and zero-volume mute are respected for the main clip audio. Speed, crop, rotation, trim and still images are wired to Media3.

Project list metadata and native media paths are saved locally. The complete edit history/timeline state (including all tool settings, overlays and text) is not yet persisted across app restarts.

The WhatsApp invite URL is deliberately blank rather than inventing a group link. Paste your actual invite URL into `www/nexo-config.js`.

The LevelPlay base SDK and the three supplied ad-unit IDs are configured. Your chosen mediation-network adapters and app dashboard placements must also be configured in your LevelPlay account. Ad availability depends on SDK initialization, network adapters, account status, regional inventory and policy configuration; test ad delivery on a device before publishing.

Do not commit private signing keystores, passwords or secret credentials. The supplied LevelPlay app key and ad-unit IDs are SDK identifiers, not account login credentials.

## Build APK on GitHub

1. Upload/commit the project to your GitHub repository's `main` branch.
2. Open the repository's **Actions** tab.
3. Select **Build Nexo Editor Android APK** and open the latest successful run.
4. Download the artifact named **Nexo-Editor-debug-apk**. It contains `app-debug.apk`.

The APK from this workflow is a debug build for testing, not a Google Play release-signed APK.

## Build locally with Android Studio / command line

Requirements: Node.js 22, Java JDK 21, Android SDK Platform 36, Android Build Tools 36.0.0, Android Studio (Capacitor 8 compatible).

```bash
npm install
npm run build
npx cap add android
npx cap sync android
node scripts/prepare-android.mjs
cd android
./gradlew assembleDebug
```

APK output:

`android/app/build/outputs/apk/debug/app-debug.apk`

If the `android/` folder already exists, do not run `npx cap add android` again. Use `npm run build`, `npx cap sync android`, then `node scripts/prepare-android.mjs` and the Gradle build.

## Termux + GitHub quick update

After unzipping the project to a known folder and copying its contents into your cloned repository:

```bash
git add .
git commit -m "Update Nexo Editor Android project"
git push origin main
```

Then download the APK artifact from the repository Actions run.

# Nexo Editor — Android project

This repository preserves the supplied single-file editor as `www/index.html` and wraps it with Capacitor for Android. Package ID: `com.nexo.editor`.

## Build APK on GitHub (recommended for Android/Termux users)

1. Create a new empty GitHub repository named `Nexo-Editor`.
2. Upload/push every file in this folder to the repository's `main` branch.
3. Open the repository → **Actions** → **Build Nexo Editor Android APK**.
4. Wait for the workflow to finish with a green check.
5. Open the finished workflow run → **Artifacts** → download `Nexo-Editor-debug-apk`.
6. Extract the artifact ZIP. The APK inside is `app-debug.apk`.

Every push to `main` or `master` triggers a new debug APK build. This is a debug APK, not a signed Play Store release.

## Termux commands (run inside the extracted project folder)

```bash
pkg update -y
pkg install nodejs-lts git -y
node -v
npm install
git init
```

Then connect your empty GitHub repository. Replace `YOUR_GITHUB_USERNAME` with your own GitHub username:

```bash
git branch -M main
git add .
git commit -m "Initial Nexo Editor project"
git remote add origin https://github.com/YOUR_GITHUB_USERNAME/Nexo-Editor.git
git push -u origin main
```

For later updates:

```bash
git add .
git commit -m "Update Nexo Editor"
git push
```

If Git says `remote origin already exists`, use:

```bash
git remote set-url origin https://github.com/YOUR_GITHUB_USERNAME/Nexo-Editor.git
git push -u origin main
```

## Current implementation status — read before publishing

This package is a Capacitor Android build scaffold containing the original HTML source and an automated debug-APK workflow. It is **not yet a completed native video editor**. The following items are still not implemented and must not be advertised as working:

- The source HTML's Export button currently displays `EXPORT // COMING SOON`; there is no MP4/H.264/AAC export engine.
- A custom MediaStore gallery browser with Videos/Photos tabs and multi-select is not implemented. The original HTML file input remains, so Android's standard file picker may be used by WebView.
- Native Unity LevelPlay SDK initialization, banner/interstitial/rewarded loading/showing/listeners, and server-side or SDK reward validation are not implemented. `nexo-ads-config.json` only stores the supplied IDs and key; it does not make ads appear.
- The requested WhatsApp welcome popup and lifecycle triggers are not implemented.
- Project persistence, native share/save-to-Movies integration, and full-screen/back-button/keep-screen-on native handling are not implemented.

The APK workflow compiles the Android wrapper around the existing HTML; a successful build does not mean the above features work. Do real-device testing before distribution.

## Technical references

- Capacitor Android: https://capacitorjs.com/docs/v8/android
- Unity LevelPlay Android SDK integration: https://docs.unity.com/en-us/grow/levelplay/sdk/android/sdk-integration

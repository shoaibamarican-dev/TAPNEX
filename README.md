# Path Breaker - Android app (LevelPlay ads wired in)

Ads already set up in MainActivity.kt:
- App Key:          2a446238d
- Rewarded:         3cnxi7p931gazqlx   (gem / coins / hint / revive / double coins)
- Interstitial:     4i5bvi6rflx1ldff   (every 3rd level clear)
- Banner:           pc8f7ta3u23y7hy1   (menu, map, shop... hidden during gameplay)

## How to build
1. Install Android Studio (latest). Unzip this folder.
2. File > Open > choose the PathBreaker_Android folder. Wait for Gradle sync.
3. If an import is red in MainActivity.kt: click it, press Alt+Enter, "Import".
4. Plug in a phone (USB debugging on) and press Run. For Play Store: Build > Generate Signed Bundle (AAB).

## Notes
- Game file: app/src/main/assets/index.html (replace it when you update the game).
- applicationId is com.pathbreaker.game - change it in app/build.gradle.kts to your own before uploading.
- Play Store may require a newer targetSdk than 35. Raise compileSdk/targetSdk in app/build.gradle.kts when asked.
- In the dashboard add your phone under "Test devices" while testing. Do not click your own ads.
- First ads can take a few minutes to start filling on a new app.
- There is no login in this version. Progress is saved on the phone automatically.

## Build APK from phone (GitHub Actions)
Push this folder to a GitHub repo. The file .github/workflows/build.yml builds app-debug.apk in the cloud.
GitHub > Actions tab > Build APK > latest run > Artifacts > PathBreaker-APK.

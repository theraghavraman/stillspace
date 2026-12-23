# Stillspace
**A moment for you.** A quiet space for guided meditation, breathing exercises and journaling on Android.

[**Download the Android APK**](https://github.com/theraghavraman/stillspace/releases/latest/download/Stillspace.apk) · [Releases and checksums](https://github.com/theraghavraman/stillspace/releases) · [Build history](https://github.com/theraghavraman/stillspace/actions)

## Find a practice
- **Meditate** with guided sessions or set a timer for your own practice.
- **Breathe** along with visual cues and choose a rhythm that feels comfortable.
- **Listen** to 19 sounds made on your device, from rain and birdsong to soft noise and theta waves. Layer them into your own mix and set a sleep timer.
- **Reflect** with mood check-ins, gratitude entries and a record of your sessions.
- **Stay with it** with an optional daily reminder, set in Progress & settings. It skips days you have already practiced.

## Install on Android
Use Android 8.0 or newer with an up-to-date Android System WebView. Open the APK on your phone and follow Android’s installation prompts. If prompted, temporarily allow your browser or file manager to install apps from this source. You can revoke that permission afterward.

For spoken guidance, install an English voice in your device’s text-to-speech settings. Choose an offline voice for use without connectivity.

With Appearance set to System, Stillspace follows your phone’s dark mode, and the status and navigation bars match the app. The back button closes the menu or player first, then returns to Today, then leaves the app. The screen stays on during the timer, breathing exercises and guided sessions, and can sleep as usual during sleep stories and soundscapes.

## Your data
Stillspace has no account or server. The APK requests no internet permission. It asks to show notifications only when you turn on the daily reminder, and keeps the reminder scheduled after a restart. Android’s speech engine handles spoken guidance under its own settings. Journal entries and preferences are saved on the phone, in a file only Stillspace can open, and are kept out of Google's cloud backup. The file is written in full before it replaces the old one, so a crash or an empty battery cannot leave half a file, and there are two more copies to fall back on. Export a JSON backup from settings before clearing storage, uninstalling or switching devices. Keep exported files private.

## Source and builds
The self-contained [web app](assets/index.html) runs in Android WebView. [Main.java](Main.java) connects it to Android speech and the system file picker. To preview the browser version, download the HTML file and open it locally.

The [release workflow](.github/workflows/android.yml) compiles against Android SDK 35, packages the assets and verifies the APK signature before publishing a version tag. Forks need their own signing key in the APK_KEY secret (base64-encoded PKCS#12) and its password in APK_PASS.

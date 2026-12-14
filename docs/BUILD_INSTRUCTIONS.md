# Build instructions

## Requirements
* JDK 17, Android SDK Platform 34 + build-tools (Android Studio Koala/Ladybug or later works)
* Internet for the first Gradle sync (the *built app* needs none)

## Android Studio
1. Open the project folder → let Gradle sync → Run ▶ on a device/emulator (API 26+).

## Command line
Linux/macOS:
```bash
./gradlew clean
./gradlew testDebugUnitTest
./gradlew assembleDebug     # app/build/outputs/apk/debug/app-debug.apk
./gradlew bundleRelease     # app/build/outputs/bundle/release/app-release.aab (unsigned)
```
Windows: use `gradlew.bat` with the same tasks.

## Validate bundled content
```bash
python3 scripts/build_content.py     # merges content_src -> assets, checks duplicates/answer keys/translations
python3 scripts/gen_ui_strings.py    # regenerates localized UI strings
```

## Release signing (never commit keys)
1. `keytool -genkey -v -keystore smartsip-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias smartsip`
2. Keep the keystore outside the repo; create `keystore.properties` (git-ignored) with `storeFile`, `storePassword`, `keyAlias`, `keyPassword`.
3. Add a `signingConfigs.release` block reading that file (or enrol in Play App Signing and upload the AAB, which Play signs).
4. For updates keep the same applicationId and signing key and increment `versionCode`.

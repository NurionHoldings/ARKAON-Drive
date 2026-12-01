# ARKAON DRIVE

Android voice assistant that hands off confirmed destinations to the installed TMAP app.

## Current status

**MVP development scaffold. Not yet built, installed, or verified on an Android device.**

- Voice recognition: Android `SpeechRecognizer`, user-initiated only
- Voice feedback: Android `TextToSpeech`
- Destination resolution: user-provided local saved destinations only
- Navigation: TMAP external-app invocation requires verified coordinates and the official integration spec
- No continuous listening, wake word, background microphone, or claimed route-control functionality
- No TMAP secret or API key in version control

## Safety boundaries

Never navigate based on a fuzzy place-name match or made-up coordinates. Confirm the saved destination aloud and require explicit user confirmation before opening navigation. Do not access contacts, call logs, or location by default.

## Android Studio

Open the repository in Android Studio after the Gradle wrapper is generated with a compatible Gradle installation. The first draft uses Android Gradle Plugin 8.7.3, Kotlin 2.0.21, Java 17, compileSdk 35, minSdk 26. Run on a real device with TMAP installed.

## Test milestones

1. APK builds locally and app launches
2. User grants microphone permission; Korean speech recognition works
3. Spoken saved destination is correctly recognized and confirmed
4. TMAP app launch works
5. Official, coordinate-based TMAP navigation handoff verified on-device (not yet implemented/verified)
6. Headset/Bluetooth and microphone lifecycle verified

Do not merge or release until device tests and official API/SDK usage terms are checked.

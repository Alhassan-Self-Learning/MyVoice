# MyVoice

A voice-to-action brain dump for Android. Say what is on your mind, and MyVoice sorts it into tasks, ideas, notes and journal entries that you can copy with one tap. It speaks Arabic and English.

- Hold the power button and speak, even on a locked phone. A Quick Settings tile, a widget and the app icon start it too.
- Google Gemini sorts it with your own API key. Without a key or a connection, the phone does it.
- Copy an item, a dump or a whole day with one tap.
- Tasks with a time remind you, and a daily review helps with what is left.
- Everything stays on your phone. Save a backup from the settings.

[The plan](docs/PLAN.md) has the decisions and what each stage added.

## Install

Open the latest green run under [Actions](https://github.com/Alhassan-Self-Learning/MyVoice/actions/workflows/android.yml), download `MyVoice-<number>.apk` from Artifacts on your phone, and open it. You need to be signed in to GitHub. Android 10 or later.

## Build

Needs JDK 17 or later and the Android SDK.

```sh
./gradlew :app:assembleRelease      # APK in app/build/outputs/apk/release
./gradlew :app:testDebugUnitTest    # tests, no device needed
./gradlew :app:lintDebug
```

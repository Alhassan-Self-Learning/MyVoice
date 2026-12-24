# MyVoice

A voice-to-action brain dump for Android. Say what is on your mind, and MyVoice sorts it into tasks, ideas, notes and journal entries that you can copy with one tap. It speaks Arabic and English.

Voice capture and the power button shortcut are on the way. Today you can type a dump and have it sorted, on the phone or by Google Gemini with your own API key, which you enter in the app's settings. See [the plan](docs/PLAN.md) for the stages.

## Install

Open the latest green run under [Actions](https://github.com/Alhassan-Self-Learning/MyVoice/actions/workflows/android.yml), download `MyVoice-<number>.apk` from Artifacts on your phone, and open it. You need to be signed in to GitHub. Android 10 or later.

## Build

Needs JDK 17 or later and the Android SDK.

```sh
./gradlew :app:assembleDebug        # APK in app/build/outputs/apk/debug
./gradlew :app:testDebugUnitTest    # tests, no device needed
./gradlew :app:lintDebug
```

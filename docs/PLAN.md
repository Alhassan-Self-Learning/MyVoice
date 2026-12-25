# MyVoice plan

MyVoice is a voice-to-action brain dump for Android. You hold a button, say whatever is on your mind in Arabic, English or both, and the app keeps every word and sorts it into tasks, ideas, notes and journal entries. Anything it catches can be copied with one tap.

This file is the shared reference for every stage. Update it in the same pull request that changes a decision.

## What must be there

1. **AI integration.** Google Gemini organizes the dump, using the owner's own API key.
2. **Copy everywhere.** Every item and every whole dump has a copy button.
3. **Power button shortcut.** Holding the power button opens MyVoice already listening.
4. **Built for Android**, with a distinctive look and a simple icon that reflects the idea.

## Decisions

| Topic | Decision | Who decided |
| --- | --- | --- |
| AI provider | Google Gemini, behind a swappable interface | Owner |
| Languages | Arabic and English are equals, also mixed in one dump | Owner |
| Phones | Xiaomi 12 Pro first, Samsung second, other Android phones after that | Owner |
| Merging | A stage merges itself once its build and tests pass | Owner |
| Android versions | Android 10 (API 29) and later | Working choice |
| App id | `com.myvoice.app` | Working choice, fixed once published to a store |
| Accounts, sync | None. Data stays on the phone | Working choice |
| Cloud backup | Off, because dumps are private. The owner saves and restores a backup file from Settings | Working choice |

A working choice was made without asking and is easy to change.

The Xiaomi 12 Pro's [last system version is HyperOS 3 on Android 15](https://www.gizmochina.com/2026/03/31/last-hyperos-update-rolling-out-for-xiaomi-12-and-xiaomi-12-pro/), so anything that needs Android 16 must be optional.

## What similar apps teach

Most of this comes from store listings and vendor pages, so treat it as what the apps claim.

| App | Worth taking | Worth avoiding |
| --- | --- | --- |
| [Todoist Ramble](https://www.todoist.com/help/articles/use-ramble-to-add-tasks-by-voice-P1Raq7vVF) | One ramble becomes many tasks with dates and priorities. "Actually, I meant…" corrects the last one | Tasks only; ideas and feelings have no home |
| [Letterly](https://apps.apple.com/us/app/id6464049772) | Offline recording, recording with the screen off, one-tap widget, rewrite styles, tags | Subscription |
| [AudioPen](https://apps.apple.com/il/app/audiopen/id6450907086) | Cleans up rambling speech, can ask questions about your notes | [15-minute limit on recordings](https://speakwiseapp.com/blog/talknotes-vs-audiopen), according to a competitor |
| [Voicenotes](https://voicenotes.com/blog/talknotes-vs-voicenotes) | Simple editing and organizing of transcripts | [Reviewers report recordings that vanished or never uploaded](https://nz.trustpilot.com/review/voicenotes.com?page=2) |
| [Voiceliner](https://apps.apple.com/gb/app/voiceliner/id1585943144) | Hold to record, everything stays on the device | No AI sorting |

The clearest lesson is that losing a recording is the worst thing such an app can do. That gives the project its first rule: **words are saved before anything else happens to them.**

## Features by stage

| Stage | Contents |
| --- | --- |
| 1. Plan and foundation | This plan, app skeleton, local storage, navigation, typed dumps, basic sorting, copy buttons, CI with an APK |
| 2. Look and icon | Palette, type, motion, app icon, dark and light, right to left |
| 3. Voice capture | Live words on screen, pause and resume, long sessions, crash-safe saving, offline, language switch |
| 4. AI organizing | Gemini, API key screen, dates from phrases like "tomorrow at 5", tags, short summary, sort again, edit items |
| 5. Power button | Assistant role, start listening from the lock screen, setup guide for Xiaomi and Samsung, Quick Settings tile, one-button widget, icon shortcut |
| 6. Extras and polish | Reminders for dated tasks, times like "tomorrow at 5" without AI, daily review, pins, sharing in and out, backup and restore, release build tried on an emulator |

Left out on purpose, because they conflict with a quick, private, one-person app: accounts, team sharing, meeting recording, always-on wake word (battery cost), and a floating button that needs the Accessibility permission.

Good candidates for later: asking questions about past dumps, and rewriting a dump in a chosen style.

## Architecture

One Gradle module, Kotlin, Jetpack Compose with Material 3, Navigation 3, Room 3. Objects are wired by hand in `AppContainer`; a dependency injection library is not worth its cost at this size.

```
com.myvoice.app
├── domain            kinds and states, no Android code
│   └── organize      Organizer interface and OnDeviceOrganizer
├── ai                owner's key and choices, AiFirstOrganizer
│   └── gemini        Gemini API calls and GeminiOrganizer
├── reminder          the one alarm, reminders and the daily review
├── backup            the backup file
├── shortcut          power button, tile, widget and the window they open
├── voice             listening, recording and speech recognition
├── data              DumpRepository, the only way to read or write dumps
│   └── local         Room entities, DAO, database
└── ui                one package per screen, plus theme, components, navigation
```

### Data

- A **dump** is one session: the exact words, where they came from, and how far sorting got (`CAPTURED`, `ORGANIZED`, `FAILED`).
- An **item** is one sorted piece: `TASK`, `IDEA`, `NOTE` or `JOURNAL`. An event is a task with a due time.
- **Tags** belong to items.
- A **section** is a tab the owner made. An item is in one section or none, and always stays under All.

Any schema change needs a Room migration, a committed schema file in `app/schemas` and a case in `MigrationTest`. Never use destructive migration.

### Organizing

`Organizer` takes the words and returns sorted items. `DumpRepository.capture` saves the dump, returns, and sorts in the background with `requestOrganize(dumpId)`. That function also sorts dumps saved any other way, and can be called again after words were added. If the organizer throws, the dump stays with status `FAILED` and nothing is lost. Dumps left unsorted by a crash are sorted at the next start.

`AiFirstOrganizer` asks Gemini when the owner has entered a key and left it on. Otherwise, or when Gemini fails, `OnDeviceOrganizer` works from cue phrases in both languages, with no key and no network. `dumps.organizedBy` says which one did it.

Sorting again replaces the items of a dump, except those the owner has changed in any way. It is no longer offered once every item has been changed. Those have `updatedAt` later than `createdAt`, so every change to an item must move `updatedAt`.

## Notes for later stages

### Stage 2: look

Screens read colours and type only from `MaterialTheme`; item kind and listening colours are in `MaterialTheme.voice`. Check every screen in Arabic, because the layout mirrors.

- Everything caught hangs on one line down the start edge, which bends into a different mark for each kind (`LineRow` and `LineMark`). Keep the rest quiet: no filled cards or gradients.
- The owner asked for thin outlines between notes and between settings (`RowOutline` and `OutlinedGroup`). All rows of one dump share one outline, to the side of the voice line. They can be turned off, and then no space is kept for them.
- Mango (`colorScheme.tertiary`) is only for the microphone and the way into a capture.
- `VoiceWave` draws the line while listening. Stage 3 puts it on the capture screen.
- There is no tab bar. Today opens the library and settings from its header, and `CaptureBar` sits at the bottom.

### Stage 3: voice

Everything is in the `voice` package. `VoiceCapture` runs one dump from the first word to the last. It belongs to the app, not to a screen; `VoiceService` keeps it going with the screen off.

- Android's [`SpeechRecognizer`](https://developer.android.com/reference/android/speech/SpeechRecognizer) is not meant for continuous use and stops at pauses. `VoiceCapture` starts it again, and `Transcript` joins the pieces without losing or repeating words.
- **Order of attempts:** Google's recognizer, then offline recognizers, then a plain recording in the app's private storage. A recording can be played and turned into text later from its dump (Android 13 and later).
- Words are saved at most 0.4 seconds after they arrive, in a dump with status `CAPTURED`. `requestOrganize` runs when the owner taps Done.
- Never use the phone's default recognizer. Pick a service by name and skip this app's own package, because an assistant app has to declare an empty recognizer that can become the default.
- Android can switch between Arabic and English by itself only when both offline packs are installed and the phone supports it. The one-tap switch always works.
- `CaptureScreen` listens as soon as it is shown. Opened while a dump is running, it continues that dump.
- Audio is never sent anywhere by the app. The phone's speech service may use its own servers when online. Ask the owner before sending audio to Gemini.

Still to try on a real phone, because no emulator has these services:

- Whether Google's recognizer beeps each time it starts again.
- How well listening continues with the screen off on HyperOS and One UI.
- Which phones can turn a recording into text.
- How mixed Arabic and English comes out.

### Stage 4: Gemini

- The key is typed into settings, encrypted with a key held in Android Keystore, and never logged, exported or committed. It is sent only to Google, in a header.
- Only the text of a dump is sent, never audio, together with the time it was said, the time zone, the language and any items to keep.
- The model is `gemini-3.8-flash`, with `gemini-flash-latest` as the way out when Google retires it. Both names are in `GeminiApi`. Look them up again when touching this. Google has [announced a price rise for January 2027](https://startupcredits.fyi/blog/gemini-api-pricing/), according to third parties; a free tier exists.
- The answer is JSON in a fixed shape and is checked before saving. A cut-off, blocked or empty answer counts as a failure.
- A day without a time is stored as 09:00, because items have no "all day" flag. Reminders in stage 6 should know this.
- Google's free tier may use the text to improve products, with human review. The settings screen says so.
- Not yet tried: a real key against the real service, and Android Keystore on a real phone. Tests use a local stand-in for both.

### Stage 5: power button

An app gets the power button by becoming the phone's **digital assistant app**. Everything for this is in `shortcut`, and the setup guide is `ui/shortcut/ShortcutScreen`.

- `ListenActivity` is the one way in from outside the app: the assistant, the Quick Settings tile, the widget and the "Speak" shortcut on the app icon all open it. It shows over the lock screen, so it must never show anything caught earlier. After a dump on a locked phone it says only "Saved". Opened again while listening, it carries on with the same dump.
- `AssistantService` is what Android looks for. The phone lists MyVoice as an assistant only if `res/xml/assistant.xml` is complete, and gives no error otherwise. `AssistantServiceTest` runs Android's own check on it.
- An assistant must name a `RecognitionService`. On Android 10 and 11, choosing the assistant also makes that the speech recognizer of the whole phone, so the service is switched off there (`@bool/assistant_service`) and those versions use `ACTION_ASSIST`. From Android 12 the two are separate. This was read from the code of Android 10, 12L and 15.
- Always pick the speech recognizer by name and skip our own package.
- Apps can't ask for the assistant role with a dialog. The guide opens the settings page and checks the result when the owner returns.
- Installing an update may [clear the assistant setting](https://github.com/anthropics/claude-code/issues/41696). `AssistantShortcut` notices, and the first screen offers to set it again.

The hold time belongs to the phone, so an exact 3 seconds cannot be promised.

| | Xiaomi (HyperOS) | Samsung (One UI) |
| --- | --- | --- |
| Turn the button on | [Settings → Additional settings → Gesture shortcuts → Launch digital assistant](https://xiaomifirmware.com/guides-and-tips/turn-off-gemini-power-button-xiaomi-hyperos/) → hold the power button for 0.5 s | [Settings → Advanced features → Side button → Long press](https://www.samsung.com/ca/support/mobile-devices/how-to-customize-the-side-button-with-new-features-on-your-galaxy-phone-and-tablet/) → Digital assistant |
| Choose MyVoice | Settings → Apps → Default apps → Digital assistant app | The same path, wording varies |
| Also needed | Other permissions → "Show on Lock screen" and "Open new windows while running in the background" | Nothing known |
| Known risk | On China ROMs the button is reported to go to Xiaomi's own assistant whatever the setting says | Long press then no longer opens the power menu |

**Not tried on a phone yet:** whether HyperOS gives the power button to an assistant that isn't Google's (no source confirmed it), whether listening starts over the lock screen there, and whether the two Xiaomi permissions are needed. The settings paths come from web pages and may be worded differently. The tile, widget and icon shortcut do not depend on any of this.

### Stage 6: extras

- **Reminders.** There is only one alarm, for whatever comes next. `Reminders.check` shows everything that came due since the last check, so a reminder that the phone held back appears when the app next runs. It runs when the alarm rings, when tasks change, and after a restart, an update or a clock change. A time that was already past when it was set (`dueAt <= updatedAt`) never reminds.
- `USE_EXACT_ALARM` makes reminders punctual without asking. Google Play [allows it only for alarm and calendar apps](https://developer.android.com/about/versions/14/changes/schedule-exact-alarms), so a store release may have to switch to `SCHEDULE_EXACT_ALARM`, which the owner must turn on.
- Reminders hide their words on a locked phone and have buttons for done, one hour later and copy.
- **Times without AI.** `DuePhrases` finds common English and Arabic phrases, so reminders work without a key or a connection. It gives the same hours to "morning" and the like as the instructions in `GeminiOrganizer`; change both together.
- **Daily review** is off until the owner turns it on. The screen is always there, from the first screen.
- **Backup** is a zip with a readable text, `myvoice.json` and the recordings. Restoring adds the dumps that are not there yet and never changes or deletes one. It is not encrypted and never holds the Gemini key. When a column is added, add it to `BackupFile` with a default value.
- Text shared to MyVoice from another app becomes a dump.
- The first screen loads 20 dumps and more while scrolling.
- `scripts/phone-test.py` runs in CI on Android 10 and 15 emulators. It installs the release build over the debug build and checks reminders, the key store, backup and the assistant button.

Still to try on a real phone: whether HyperOS and One UI let reminders through while the app is closed.

### After stage 6: the owner's own sections

The owner adds a section with the plus next to the tabs, and renames, moves or deletes it from its tab. Holding an item puts it in one, and so does its editor.

- Gemini gets the names of the sections with each dump and may answer only with one of them. The settings screen says that the names are sent.
- Without Gemini, `SectionNames` puts an item in the section it mentions by name. It allows for joined Arabic letters and for the loose spelling of speech recognition.
- An `Organizer` works with names, and `saveOrganized` looks the name up while saving, because the owner may have changed the sections meanwhile.
- Existing dumps are not sorted again when a section is added. "Sort again" does it for one dump.
- Screens read the sections from `LocalSections`.

### After stage 6: appearance

`AppearanceSettings` holds the theme (system, light, dark, black), one of five palettes, the text size, whether notes are bold and whether there are outlines. Both windows start with `setThemedContent`, which also gives the system bars the right icons.

- A palette is the petrol one with its hue turned at the same brightness (`Palette.tint`). `AppearanceTest` checks the contrast of every combination. Mango and the marks of the items stay as they are.
- The text size scales the type styles, not the density, because dialogs don't inherit a changed density.
- From Android 12 the phone also remembers the theme, so the app starts in the right colours. Earlier versions show the phone's theme for a moment.

### After stage 6: one note, not two

The owner wants to see each note once. Opening a dump shows its items and nothing that repeats them.

- The exact words stay in `dumps.transcript` and in backups, because sorting may drop some. The screen shows them only while there are no items. Gemini's summary is stored but not shown.
- A note is changed in place and each change is saved at once: words, colour, section, kind, time. A dump with one note opens it; with more, tapping one does. There is no edit dialog.
- Clearing all the words does not clear the note. Deleting is a separate step that asks first.
- `NoteColor` is a soft fill inside the outline (`LineRow(fill)`), and no colour is the default. `AppearanceTest` checks that text stays readable on each. None of them is mango.
- There is no tab for open tasks, at the owner's request. They are in the review.

### After stage 6: opening and closing

The owner did not like the library's own animation, a crossfade of 0.7 seconds. Everything that opens or closes inside the app now takes its timing from `Motion`: 0.22 seconds at most.

- The old screen fades out first and the new one slides in a short way, fully visible after half of the time. Screens have no background of their own, so two of them at full strength would show through each other.
- Deeper screens come from the end edge, which is the left one in Arabic. The capture screen comes from the bar below.
- Animate only position and transparency of whole screens. Android's own "remove animations" setting is respected without any code.
- `baseline-prof.txt` has Android prepare the app's own code in advance. It counts from the first time the phone is idle after an update.

### Background and battery limits, for stages 3, 5 and 6

| | Xiaomi (HyperOS) | Samsung (One UI) |
| --- | --- | --- |
| What happens | Autostart is off by default, and Battery Saver stops background services aggressively | Unused apps are put to sleep; "deep sleeping" apps cannot run in the background |
| What the owner sets | Battery saver → No restrictions, and Autostart on | Add MyVoice to "Never sleeping apps" |
| After a system update | Autostart may be reset | Settings may revert |

These come from [third-party help pages](https://adguard.com/kb/adguard-for-android/solving-problems/background-work/), so confirm them on a phone. In the app, show the steps for the phone in use, and only when they matter. Never depend on staying alive: recording runs in a visible foreground service, and a stopped app must lose at most the last few words.

## Building

CI builds, tests and lints every pull request and every push to `main`, and tries the release build on emulators. Each run has a `MyVoice-<number>.apk` under Artifacts, which needs a GitHub sign-in to download. It is the release build: about a tenth of the size of the debug build, and faster.

### Signing

`app/debug.keystore` is a normal Android debug key with the standard public password. Release builds use it too. It is shared so that each APK installs over the last one without deleting your dumps. It protects nothing, so a store release needs its own private key, kept in GitHub secrets. Moving from the debug key to that one means reinstalling: save a backup first and restore it after.

## Rules for every stage

- No API key, token or private key in the repository. The repository is public.
- Never log what the owner said.
- Every visible string exists in English and Arabic.
- Everything the app catches has a copy button (`ui/components/CopyButton`).
- New behaviour comes with a test, and CI is green before merging.

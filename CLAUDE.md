# MyVoice

Read `docs/PLAN.md` before changing anything: it holds the decisions, the stage notes and the rules for every stage.

- Build: `./gradlew :app:assembleDebug`, or `:app:assembleRelease` for the build people install. Test: `./gradlew :app:testDebugUnitTest`. Lint: `./gradlew :app:lintDebug`.
- Dependencies are in `gradle/libs.versions.toml`.
- Room is version 3 (`androidx.room3`): KSP only, a driver is required, DAO functions are `suspend` or return `Flow`.
- Navigation is Navigation 3: screens are `NavKey`s in `ui/navigation/Destinations.kt`, wired in `ui/MyVoiceApp.kt`.

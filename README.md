# Tank Battle Retro

Android tank game inspired by classic 8-bit tank games.

## Current Android foundation

- Kotlin Android application, landscape orientation and immersive full-screen activity.
- Procedural Canvas-based retro visuals.
- Main menu, single-player / local co-op mode selection and six level slots.
- Grid-based 13×13 gameplay prototype.
- Player tank movement by holding on-screen direction buttons; holding fire repeats shots.
- Independent simultaneous touch controls for both local co-op players.
- Two-player local co-op: P1 controls on the left, P2 controls on the right; pointer-down events allow both players to tap independently.
- Separate player lives, shared score and enemy waves.
- Brick blocks destructible by shells; steel blocks stop shells.
- Base tile, enemy tanks with basic target-seeking movement and shooting.
- Game-over screen with retry and return-to-menu actions.

## Known limitations

- Controls are tap-to-move, not continuous joysticks or press-and-hold movement.
- Co-op is local on one touchscreen; external gamepads and network multiplayer are not supported.
- The six level choices currently reuse three procedural obstacle layouts.
- No sound, saved high scores, persistent progress, power-ups or advanced enemy behavior yet.
- The prototype has not been built as an APK or tested on a physical Android device.

## Build configuration

- Application ID: `com.kurkinr.tankbattleretro`
- Minimum Android version: API 23
- Compile / target SDK: 36
- Java bytecode target: 17
- Android Gradle Plugin: 8.13.2
- Kotlin Gradle Plugin: 2.2.20

Open the repository in Android Studio and sync Gradle. A Gradle wrapper is not included yet.

## Working branch

`rebuild/android-foundation`


## Automated APK build

GitHub Actions builds a debug APK when source files change on `rebuild/android-foundation`.
Open the repository's Actions tab, select **Android APK**, and download the
`tank-battle-retro-debug-apk` artifact from a successful run. The artifact is retained for 14 days.

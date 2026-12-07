# Tank Battle Retro

Android tank game inspired by classic 8-bit tank games.

## Current Android foundation

- Kotlin Android application, landscape orientation and immersive full-screen activity.
- Procedural Canvas-based retro visuals.
- Main menu, single-player / local co-op mode selection and six level slots.
- Grid-based 13×13 gameplay prototype.
- Player tank movement by on-screen direction buttons and a separate fire button.
- Brick blocks that can be destroyed by shells; steel blocks that stop shells.
- Base tile, enemy tanks with basic movement and shooting, player lives, score and waves.
- Game-over screen with retry and return-to-menu actions.

## Known limitations

- Controls are tap-to-move, not continuous joystick controls.
- Local co-op is selectable in the menu but the second-player controls and gameplay are not implemented yet.
- The six level choices currently reuse three procedural obstacle layouts; they are not six fully designed maps.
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

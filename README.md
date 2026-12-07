# Tank Battle Retro

Android tank game inspired by classic 8-bit tank games.

## Current foundation

- Kotlin Android application with a landscape, immersive full-screen activity.
- Procedural Canvas-based retro visual style.
- Main menu.
- Single-player and local co-op mode selection.
- Six selectable level slots.
- A gameplay placeholder screen to be replaced by the actual game loop.

## Not implemented yet

Tank movement and touch controls, enemy AI, projectiles, destructible brick walls, steel obstacles, base defense, waves, scoring, sound effects, and persistent high scores/progress still need implementation. The six level buttons are selection placeholders, not six completed maps.

## Build configuration

- Application ID: `com.kurkinr.tankbattleretro`
- Minimum Android version: API 23
- Compile / target SDK: 36
- Java bytecode target: 17
- Android Gradle Plugin: 8.13.2
- Kotlin Gradle Plugin: 2.2.20

Open the repository in Android Studio and sync Gradle. A Gradle wrapper is not included yet. No APK build or device test has been performed as part of this commit.

## Package note

The application ID is currently `com.kurkinr.tankbattleretro`. Change it before release if a different package name is required.

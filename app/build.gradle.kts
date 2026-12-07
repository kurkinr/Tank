// Debug APK builds run in GitHub Actions for the rebuild/android-foundation branch.
// CI uses Java 17, Android SDK 36 and Gradle 8.13.
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.kurkinr.tankbattleretro"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.kurkinr.tankbattleretro"
        minSdk = 23
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

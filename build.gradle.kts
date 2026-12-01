// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp.plugin) apply false
    kotlin("plugin.serialization") version libs.versions.kotlin apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.hilt) apply false
}

// The Compose BOM is newer than this project's API-21-compatible Material3 release.
// Force both the multiplatform module and its Android implementation across every subproject;
// otherwise the BOM can silently select a newer Material3 whose expressive APIs are internal.
val api21Material3Version = libs.versions.material3.get()
subprojects {
    configurations.configureEach {
        resolutionStrategy.force(
            "androidx.compose.material3:material3:$api21Material3Version",
            "androidx.compose.material3:material3-android:$api21Material3Version",
        )
    }
}

buildscript {
    repositories {
        maven { url = uri("https://jitpack.io") }
        google()
        mavenCentral()
    }
    dependencies {
        classpath(libs.buildkeys)
    }
}
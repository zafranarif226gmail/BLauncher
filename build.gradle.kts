// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp.plugin) apply false
    kotlin("plugin.serialization") version libs.versions.kotlin apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.hilt) apply false
}

// Pin every Compose compile/runtime graph to the API-21-compatible line in every subproject.
// :Guide also compiles against Compose; an app-only runtime pin lets that library compile against
// the newer BOM and emit calls to UI methods missing from the APK runtime.
val api21ComposeVersion = libs.versions.androidxCompose.get()
val api21JetbrainsComposeRuntimeVersion = libs.versions.jetbrainsComposeRuntime.get()
val api21ComposeGroups = setOf(
    "androidx.compose.animation",
    "androidx.compose.foundation",
    "androidx.compose.material",
    "androidx.compose.runtime",
    "androidx.compose.ui",
)
// Material3 is versioned independently and the newer BOM can select an API-23 artifact.
val api21Material3Version = libs.versions.material3.get()
subprojects {
    configurations.configureEach {
        resolutionStrategy.eachDependency {
            if (requested.group in api21ComposeGroups) {
                useVersion(api21ComposeVersion)
            }
            if (requested.group == "org.jetbrains.compose.runtime") {
                useVersion(api21JetbrainsComposeRuntimeVersion)
            }
        }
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
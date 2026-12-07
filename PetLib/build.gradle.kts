import java.io.File
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.movtery.petlib"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        minSdk = 26
        consumerProguardFiles("proguard-rules.pro")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_11)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.material3)
}

/*
 * Rust 交叉编译：经 cargo-ndk 构建 cdylib 并注入 jniLibs。
 * 需要本机安装 rustup、cargo-ndk（cargo install cargo-ndk），
 * 以及四个 Android target（rustup target add <triple>）。
 */
val rustAbis = mapOf(
    "arm64-v8a" to "aarch64-linux-android",
    "armeabi-v7a" to "armv7-linux-androideabi",
    "x86" to "i686-linux-android",
    "x86_64" to "x86_64-linux-android",
)
val petlibJniLibs = layout.buildDirectory.dir("petlib-jniLibs")


val cargoBuild = tasks.register("cargoBuild") {
    group = "build"
    description = "Builds PetLib Rust core for every supported Android ABI via cargo-ndk."
    inputs.dir("rust/src")
    inputs.file("rust/Cargo.toml")
    inputs.file("rust/Cargo.lock")
    outputs.dir(petlibJniLibs)

    doLast {
        val rustDir = project.file("rust")
        val output = petlibJniLibs.get().asFile

        val command = listOf(
            "cargo", "ndk", "--platform", "26", "-o", output.absolutePath
        ) + rustAbis.keys.flatMap { listOf("-t", it) } +
            listOf("build", "--release", "--locked", "-j", "2")

        val process = ProcessBuilder(command)
            .directory(rustDir)
            .redirectErrorStream(true)
            .start()

        val log = process.inputStream.bufferedReader().readText()
        val exit = process.waitFor()
        println(log)

        if (exit != 0) {
            throw GradleException("PetLib Rust cargo-ndk build failed:\n$log")
        }

        rustAbis.keys.forEach { abi ->
            val library = File(output, "$abi/libpetlib.so")
            check(library.isFile) { "libpetlib.so was not generated: ${library.absolutePath}" }
        }
        println("PetLib libraries built for ${rustAbis.keys}")
    }
}


androidComponents {
    onVariants { variant ->
        // cargo-ndk 产物目录（build/petlib-jniLibs/<abi>/libpetlib.so）。
        variant.sources.jniLibs?.addStaticSourceDirectory(
            petlibJniLibs.get().asFile.apply { mkdirs() }.absolutePath
        )
    }
}

tasks.named("preBuild") {
    dependsOn(cargoBuild)
}

plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.blauncher.core"
    compileSdk = 37
    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

val rustAbis = listOf("arm64-v8a", "armeabi-v7a", "x86", "x86_64")
val rustDir = file("rust")
val rustJniLibs = layout.buildDirectory.dir("rust-jniLibs")

fun runCargo(command: List<String>) {
    val process = ProcessBuilder(command).directory(rustDir).redirectErrorStream(true).start()
    val log = process.inputStream.bufferedReader().readText()
    val exit = process.waitFor()
    println(log)
    check(exit == 0) { "BLauncher Rust core build failed (exit $exit)" }
}

val cargoBuildAndroid = tasks.register("cargoBuildAndroid") {
    group = "build"
    description = "Build the real Rust launcher core for all supported Android ABIs."
    inputs.dir("rust/src")
    inputs.files("rust/Cargo.toml", "rust/Cargo.lock")
    outputs.dir(rustJniLibs)
    doLast {
        val output = rustJniLibs.get().asFile
        runCargo(listOf("cargo", "ndk", "--platform", "26", "-o", output.absolutePath) +
            rustAbis.flatMap { listOf("-t", it) } + listOf("build", "--release", "--locked", "-j", "2"))
        rustAbis.forEach { abi ->
            check(output.resolve("$abi/libblauncher_core.so").isFile) { "Missing Rust core for $abi" }
        }
    }
}

val cargoHostBuild = tasks.register("cargoHostBuild") {
    group = "verification"
    description = "Build host Rust library so JVM tests exercise JNI, not a Kotlin substitute."
    inputs.dir("rust/src")
    inputs.files("rust/Cargo.toml", "rust/Cargo.lock")
    outputs.file(file("rust/target/release/${System.mapLibraryName("blauncher_core")}"))
    doLast { runCargo(listOf("cargo", "build", "--release", "--locked", "-j", "2")) }
}

androidComponents {
    onVariants { variant ->
        variant.sources.jniLibs?.addStaticSourceDirectory(
            rustJniLibs.get().asFile.apply { mkdirs() }.absolutePath
        )
    }
}
tasks.named("preBuild") { dependsOn(cargoBuildAndroid) }

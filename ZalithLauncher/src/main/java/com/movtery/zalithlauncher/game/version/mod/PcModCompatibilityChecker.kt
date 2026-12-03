/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.game.version.mod

import com.movtery.zalithlauncher.game.addons.modloader.ModLoader
import com.movtery.zalithlauncher.utils.string.compareVersion
import java.io.File
import java.util.zip.ZipFile

/**
 * Builds a best-effort preflight report for the named PC-focused physics/Create mods.
 * The reference profiles are the current stable upstream releases: VS 2.4.11, Clockwork 0.5.6,
 * and Trackwork 1.2.4. Static metadata checks do not certify Android runtime or renderer support.
 */
object PcModCompatibilityChecker {
    private data class ReferenceProfile(
        val modId: String,
        val displayName: String,
        val referenceVersion: String,
        val minecraftVersion: String,
        val supportedLoaders: Set<ModLoader>,
        val fallbackDependencies: List<ModDependency> = emptyList(),
        val fallbackDependenciesByLoader: Map<ModLoader, List<ModDependency>> = emptyMap()
    )

    private val profiles = listOf(
        ReferenceProfile(
            modId = "valkyrienskies",
            displayName = "Valkyrien Skies",
            referenceVersion = "2.4.11",
            minecraftVersion = "1.20.1",
            supportedLoaders = setOf(ModLoader.FORGE, ModLoader.FABRIC, ModLoader.QUILT),
            fallbackDependenciesByLoader = mapOf(
                ModLoader.FABRIC to listOf(ModDependency("fabric-api", versionRange = "*"))
            )
        ),
        ReferenceProfile(
            modId = "vs_clockwork",
            displayName = "Clockwork",
            referenceVersion = "0.5.6",
            minecraftVersion = "1.20.1",
            supportedLoaders = setOf(ModLoader.FORGE, ModLoader.FABRIC),
            fallbackDependencies = listOf(
                ModDependency("valkyrienskies", versionRange = ">=2.4.6"),
                ModDependency("kelvin", versionRange = ">=0.4.0"),
                ModDependency("create", versionRange = ">=6.0.7"),
                ModDependency("architectury", versionRange = ">=9.1.12")
            )
        ),
        ReferenceProfile(
            modId = "trackwork",
            displayName = "Trackwork",
            referenceVersion = "1.2.4",
            minecraftVersion = "1.20.1",
            supportedLoaders = setOf(ModLoader.FORGE),
            fallbackDependencies = listOf(
                ModDependency("valkyrienskies", versionRange = "[2.4,)"),
                ModDependency("create", versionRange = "[6.0.0,6.1.0)")
            )
        )
    )

    /** Returns null when none of the tracked mods is enabled in the selected game directory. */
    fun createWarningReport(
        mods: List<LocalMod>,
        minecraftVersion: String,
        loader: ModLoader?,
        loaderVersion: String?,
        deviceArchitecture: String,
        rendererName: String
    ): String? {
        val enabledMods = mods.filter { !it.notMod && it.file.isEnabled() }
        val knownMods = enabledMods.mapNotNull { mod ->
            profiles.firstOrNull { it.modId.equals(mod.id, ignoreCase = true) }?.let { it to mod }
        }
        if (knownMods.isEmpty()) return null

        val installedById = enabledMods
            .filter { it.id.isNotBlank() }
            .associateBy { it.id.lowercase() }
        val checks = mutableListOf<String>()

        knownMods.forEach { (profile, mod) ->
            val installedVersion = mod.version?.takeIf { it.isNotBlank() }
            val matchesReference = installedVersion?.normalizedVersion() == profile.referenceVersion

            if (matchesReference) {
                if (minecraftVersion != profile.minecraftVersion) {
                    checks += "${profile.displayName} ${profile.referenceVersion} targets Minecraft ${profile.minecraftVersion}, not $minecraftVersion."
                }
                if (loader !in profile.supportedLoaders) {
                    val loaderText = loader?.displayName?.ifBlank { null } ?: "unknown loader"
                    checks += "${profile.displayName} ${profile.referenceVersion} lists ${profile.supportedLoaders.joinToString { it.displayName }}; selected $loaderText."
                }
            } else {
                checks += "${profile.displayName}: installed version ${installedVersion ?: "unknown"} differs from the checked upstream reference ${profile.referenceVersion}; the reference profile cannot establish its compatibility."
            }

            val dependenciesById = mod.dependencies
                .filter { it.required && !it.side.equals("SERVER", ignoreCase = true) }
                .associateBy { it.modId.lowercase() }
                .toMutableMap()
            if (matchesReference) {
                (profile.fallbackDependencies + profile.fallbackDependenciesByLoader[loader].orEmpty())
                    .forEach { dependenciesById.putIfAbsent(it.modId.lowercase(), it) }
            }
            dependenciesById.values.forEach { dependency ->
                when (val resolution = resolveDependencyVersion(
                    dependencyId = dependency.modId,
                    installedById = installedById,
                    minecraftVersion = minecraftVersion,
                    loader = loader,
                    loaderVersion = loaderVersion
                )) {
                    DependencyResolution.Missing -> {
                        checks += "${profile.displayName} is missing required dependency '${dependency.modId}'."
                    }
                    is DependencyResolution.Unknown -> {
                        checks += "Could not verify ${profile.displayName}'s '${dependency.modId}' dependency: ${resolution.reason}."
                    }
                    is DependencyResolution.Found -> {
                        val requiredRange = dependency.versionRange
                        if (requiredRange.isNullOrBlank()) {
                            // Presence is verifiable, but the mod's metadata provides no range to compare.
                        } else if (resolution.version == null) {
                            checks += "Could not verify ${profile.displayName}'s ${dependency.modId} version requirement '$requiredRange'; the installed version is unavailable."
                        } else {
                            when (matchesVersionRange(resolution.version, requiredRange)) {
                                true -> Unit
                                false -> checks += "${profile.displayName} requires ${dependency.modId} $requiredRange; found ${resolution.version}."
                                null -> checks += "Could not verify ${profile.displayName}'s ${dependency.modId} version requirement '$requiredRange'."
                            }
                        }
                    }
                }
            }

            checks += inspectNativePayload(mod.file, deviceArchitecture)
        }

        val context = buildString {
            append("Detected: ")
            append(knownMods.joinToString { (profile, mod) ->
                "${profile.displayName} ${mod.version ?: "(version unknown)"}"
            })
            append("\nMinecraft: ").append(minecraftVersion)
            append("\nLoader: ").append(loader?.displayName?.ifBlank { "unknown" } ?: "unknown")
            loaderVersion?.takeIf { it.isNotBlank() }?.let { append(" ").append(it) }
            append("\nDevice architecture: ").append(deviceArchitecture)
            append("\nRenderer: ").append(rendererName.ifBlank { "unknown" })
        }

        val findings = if (checks.isEmpty()) {
            "Static metadata checks found no missing declared dependencies or known bundled-native ABI mismatch."
        } else {
            checks.distinct().joinToString(separator = "\n") { "• $it" }
        }

        return buildString {
            append(context)
            append("\n\nPreflight findings:\n").append(findings)
            append("\n\nAndroid renderer compatibility is not declared by these mod profiles. The selected renderer has not been certified by this check; transitive native dependencies and in-game behavior still require a real-device test.")
            append("\nContinue only if you accept the risk of a startup crash or world instability.")
        }
    }

    private sealed interface DependencyResolution {
        data class Found(val version: String?) : DependencyResolution
        data class Unknown(val reason: String) : DependencyResolution
        data object Missing : DependencyResolution
    }

    private fun resolveDependencyVersion(
        dependencyId: String,
        installedById: Map<String, LocalMod>,
        minecraftVersion: String,
        loader: ModLoader?,
        loaderVersion: String?
    ): DependencyResolution {
        when (dependencyId.lowercase()) {
            "minecraft" -> return DependencyResolution.Found(minecraftVersion)
            "forge" -> return if (loader == ModLoader.FORGE) {
                DependencyResolution.Found(loaderVersion)
            } else DependencyResolution.Missing
            "neoforge" -> return if (loader == ModLoader.NEOFORGE) {
                DependencyResolution.Found(loaderVersion)
            } else DependencyResolution.Missing
            "fabricloader" -> return when (loader) {
                ModLoader.FABRIC -> DependencyResolution.Found(loaderVersion)
                ModLoader.QUILT -> DependencyResolution.Unknown("Quilt's Fabric compatibility version is not exposed by the launcher")
                else -> DependencyResolution.Missing
            }
            "quilt_loader" -> return if (loader == ModLoader.QUILT) {
                DependencyResolution.Found(loaderVersion)
            } else DependencyResolution.Missing
            "babric" -> return if (loader == ModLoader.BABRIC) {
                DependencyResolution.Found(loaderVersion)
            } else DependencyResolution.Missing
        }
        val installed = installedById[dependencyId.lowercase()]
            ?: return DependencyResolution.Missing
        return DependencyResolution.Found(installed.version)
    }

    /**
     * Checks the common Fabric predicate and Maven interval forms used in mod manifests.
     * Returns null for unsupported syntax instead of claiming a constraint has passed.
     */
    private fun matchesVersionRange(version: String, rawRange: String): Boolean? {
        val range = rawRange.trim().removeSurrounding("\"")
        if (range.isBlank() || range == "*") return true

        val intervals = parseMavenIntervals(range)
        if (intervals != null) {
            var unknownComparison = false
            val matched = intervals.any { interval ->
                val lowerInclusive = interval.first() == '['
                val upperInclusive = interval.last() == ']'
                val bounds = interval.substring(1, interval.lastIndex).split(',', limit = 2)
                if (bounds.size == 1) {
                    val comparison = compareVersions(version, bounds[0].trim())
                    if (comparison == null) {
                        unknownComparison = true
                        false
                    } else {
                        lowerInclusive && upperInclusive && comparison == 0
                    }
                } else {
                    val lower = bounds[0].trim().takeIf { it.isNotEmpty() }
                    val upper = bounds[1].trim().takeIf { it.isNotEmpty() }
                    val lowerComparison = lower?.let { compareVersions(version, it) }
                    val upperComparison = upper?.let { compareVersions(version, it) }
                    if ((lower != null && lowerComparison == null) || (upper != null && upperComparison == null)) {
                        unknownComparison = true
                        false
                    } else {
                        (lower == null || lowerComparison!! > 0 || (lowerInclusive && lowerComparison == 0)) &&
                                (upper == null || upperComparison!! < 0 || (upperInclusive && upperComparison == 0))
                    }
                }
            }
            return when {
                matched -> true
                unknownComparison -> null
                else -> false
            }
        }
        if (range.startsWith('[') || range.startsWith('(') || '^' in range || '~' in range || "||" in range) return null

        val predicates = COMPARATOR.findAll(range).toList()
        if (predicates.isNotEmpty()) {
            val consumed = predicates.joinToString("") { it.value }.filterNot { it.isWhitespace() }
            if (consumed != range.filterNot { it.isWhitespace() }) return null
            return predicates.all { predicate ->
                val comparator = predicate.groupValues[1]
                val target = predicate.groupValues[2]
                val comparison = compareVersions(version, target) ?: return null
                when (comparator) {
                    ">" -> comparison > 0
                    ">=" -> comparison >= 0
                    "<" -> comparison < 0
                    "<=" -> comparison <= 0
                    "=" -> comparison == 0
                    else -> false
                }
            }
        }

        return compareVersions(version, range)?.let { it == 0 }
    }

    private fun parseMavenIntervals(expression: String): List<String>? {
        val intervals = mutableListOf<String>()
        var index = 0
        while (index < expression.length) {
            while (index < expression.length && expression[index].isWhitespace()) index++
            if (index == expression.length) break

            val start = index
            if (expression[index] != '[' && expression[index] != '(') return null
            index++
            while (index < expression.length && expression[index] != ']' && expression[index] != ')') index++
            if (index == expression.length) return null
            index++
            intervals += expression.substring(start, index)

            while (index < expression.length && expression[index].isWhitespace()) index++
            if (index < expression.length) {
                if (expression[index] != ',') return null
                index++
            }
        }
        return intervals.takeIf { it.isNotEmpty() }
    }

    private fun compareVersions(left: String, right: String): Int? {
        val normalizedLeft = left.normalizedVersion()
        val normalizedRight = right.normalizedVersion()
        val buildSuffix = normalizedLeft.removePrefix("$normalizedRight-")
        if (normalizedLeft.startsWith("$normalizedRight-") && buildSuffix.isNotEmpty() && buildSuffix.all { it.isDigit() }) {
            // Forge/Create release versions often append a numeric build, e.g. 6.0.7-281.
            return 0
        }
        return runCatching { normalizedLeft.compareVersion(normalizedRight) }.getOrNull()
    }

    private fun String.normalizedVersion(): String = trim().removePrefix("v").substringBefore('+')

    private fun inspectNativePayload(file: File, deviceArchitecture: String): List<String> {
        if (!file.isFile) return listOf("Could not inspect native payload: ${file.name} is unavailable.")

        return runCatching {
            ZipFile(file).use { jar ->
                val nativeEntries = mutableListOf<String>()
                val entries = jar.entries()
                while (entries.hasMoreElements()) {
                    val path = entries.nextElement().name
                    val normalized = path.lowercase()
                    if (normalized.endsWith(".so") || normalized.endsWith(".dll") ||
                        normalized.endsWith(".dylib") || normalized.endsWith(".jnilib")
                    ) {
                        nativeEntries += path
                    }
                }

                if (nativeEntries.isEmpty()) {
                    return@use listOf("${file.name}: no native library is bundled inside this JAR; transitive/runtime natives are not inspected.")
                }

                nativeEntries.mapNotNull { path ->
                    val normalized = path.lowercase()
                    when {
                        normalized.endsWith(".dll") || normalized.endsWith(".dylib") || normalized.endsWith(".jnilib") ->
                            "${file.name} bundles a desktop native library: $path."
                        else -> {
                            val bundledArch = nativeArchitecture(normalized)
                            when {
                                bundledArch == null -> "${file.name} bundles a .so with no recognizable Android ABI in its path: $path."
                                bundledArch != deviceArchitecture.lowercase() -> "${file.name} bundles $bundledArch native code but this device is $deviceArchitecture: $path."
                                !normalized.contains("android") && !normalized.contains("arm64-v8a") && !normalized.contains("armeabi-v7a") ->
                                    "${file.name} bundles a non-Android .so for $bundledArch; matching CPU architecture does not guarantee Android ABI compatibility: $path."
                                else -> null
                            }
                        }
                    }
                }
            }
        }.getOrElse { error ->
            listOf("Could not inspect native payload in ${file.name}: ${error.message ?: error.javaClass.simpleName}.")
        }
    }

    private fun nativeArchitecture(path: String): String? = when {
        "x86_64" in path || "amd64" in path -> "x86_64"
        "armeabi-v7a" in path || "armv7" in path || "arm32" in path -> "arm"
        "arm64-v8a" in path || "aarch64" in path || "arm64" in path -> "arm64"
        Regex("(^|[/_-])x86([/_.-]|$)").containsMatchIn(path) -> "x86"
        else -> null
    }

    private val COMPARATOR = Regex("(>=|<=|>|<|=)\\s*([^\\s]+)")
}

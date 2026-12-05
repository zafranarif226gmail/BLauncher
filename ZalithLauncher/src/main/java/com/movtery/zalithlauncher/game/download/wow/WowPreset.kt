package com.movtery.zalithlauncher.game.download.wow

/** Explicit choices, never a silent fallback from a ship pack to Create-only. */
enum class WowPreset(val instanceKey: String, val physicsRequired: Boolean) {
    CREATE_ONLY("create", false),
    FULL_PHYSICS("physics", true);

    val roots: List<WowRoot> get() = when (this) {
        CREATE_ONLY -> WowPolicy.createRoots
        FULL_PHYSICS -> WowPolicy.roots
    }
}

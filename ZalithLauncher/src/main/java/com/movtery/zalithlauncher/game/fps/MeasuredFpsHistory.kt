package com.movtery.zalithlauncher.game.fps

import com.blauncher.core.RustLauncherCore

/** Actual completed sampling windows only; no target-based values or delayed extrema. */
class MeasuredFpsHistory(private val capacity: Int = 15) {
    init { require(capacity in 1..3600) }
    var samples: List<Int> = emptyList()
        private set
    val minimum: Int get() = samples.minOrNull() ?: 0
    val maximum: Int get() = samples.maxOrNull() ?: 0

    fun clear() { samples = emptyList() }
    fun record(fps: Int) {
        samples = RustLauncherCore.appendMeasuredFps(samples.toIntArray(), fps, capacity).toList()
    }
}

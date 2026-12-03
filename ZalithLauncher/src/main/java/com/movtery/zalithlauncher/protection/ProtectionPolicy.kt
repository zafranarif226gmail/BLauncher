package com.movtery.zalithlauncher.protection

/** Advisory thresholds, not a claim to diagnose or repair hardware. */
object ProtectionPolicy {
    const val MIB = 1024L * 1024
    fun storageBlocked(available: Long, incoming: Long, reserveMb: Int): Boolean =
        available - incoming.coerceAtLeast(0) < reserveMb.coerceIn(256, 4096) * MIB

    fun workloadWarning(batteryPercent: Int?, plugged: Boolean, temperatureC: Float?, thermalStatus: Int?): String? = when {
        thermalStatus != null && thermalStatus >= 3 -> "Android reports severe thermal pressure. Let the phone cool before downloading or launching."
        temperatureC != null && temperatureC >= 45f -> "Battery temperature is at least 45°C. Let the phone cool before downloading or launching."
        !plugged && batteryPercent != null && batteryPercent <= 10 -> "Battery is at or below 10%. Charge the phone before downloading or launching."
        else -> null
    }
}

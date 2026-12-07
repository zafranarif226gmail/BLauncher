package com.movtery.zalithlauncher.protection

import com.movtery.zalithlauncher.setting.BLauncherSettings

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import java.io.File
import java.io.IOException

object DeviceProtection {
    @Volatile private var context: Context? = null
    private var sampledAt = 0L
    private var cached: DeviceStatus? = null

    fun initialize(context: Context) { this.context = context.applicationContext }

    @Synchronized
    fun status(): DeviceStatus? {
        val ctx = context ?: return null
        val now = SystemClock.elapsedRealtime()
        cached?.let { if (now - sampledAt < 3000) return it }
        val battery = runCatching { ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) }.getOrNull()
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val rawTemp = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val thermal = if (Build.VERSION.SDK_INT >= 29) runCatching {
            ctx.getSystemService(PowerManager::class.java)?.currentThermalStatus
        }.getOrNull() else null
        return DeviceStatus(
            batteryPercent = if (level >= 0 && scale > 0) (level.toLong() * 100 / scale).toInt().coerceIn(0, 100) else null,
            plugged = (battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0,
            temperatureC = rawTemp?.takeIf { it != Int.MIN_VALUE && it > 0 }?.div(10f),
            thermalStatus = thermal,
            batteryHealth = battery?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
        ).also { cached = it; sampledAt = now }
    }

    /** Check the actual target filesystem, not just the app's internal storage. */
    fun requireSafeWrite(target: File, incoming: Long = 0) {
        if (context == null || !BLauncherSettings.phoneProtection.getValue()) return
        var parent = target.absoluteFile
        while (!parent.exists()) parent = parent.parentFile ?: throw IOException("Storage path is unavailable")
        val reserve = BLauncherSettings.storageReserveMb.getValue()
        if (ProtectionPolicy.storageBlocked(parent.usableSpace, incoming, reserve)) {
            throw ProtectionBlockedException("Storage protection stopped this operation. Keep at least $reserve MiB free on ${parent.path}.")
        }
        requireSafeWorkload()
    }

    fun requireSafeWorkload() {
        if (context == null || !BLauncherSettings.phoneProtection.getValue()) return
        status()?.let {
            ProtectionPolicy.workloadWarning(it.batteryPercent, it.plugged, it.temperatureC, it.thermalStatus)?.let { warning ->
                throw ProtectionBlockedException(warning)
            }
        }
    }
}

data class DeviceStatus(
    val batteryPercent: Int?, val plugged: Boolean, val temperatureC: Float?,
    val thermalStatus: Int?, val batteryHealth: Int?
)

class ProtectionBlockedException(message: String) : IOException(message)

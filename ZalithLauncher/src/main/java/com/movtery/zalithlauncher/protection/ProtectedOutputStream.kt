package com.movtery.zalithlauncher.protection

import java.io.FilterOutputStream
import java.io.OutputStream
import java.io.File

/** Periodically reserve space while expanding archives whose final size is unknown. */
class ProtectedOutputStream(output: OutputStream, private val target: File) : FilterOutputStream(output) {
    companion object {
        fun open(target: File): ProtectedOutputStream {
            // Check before opening/truncating an existing destination, not after it.
            DeviceProtection.requireSafeWrite(target)
            return ProtectedOutputStream(target.outputStream(), target)
        }
    }
    private var remaining = 0L
    override fun write(b: Int) {
        checkBudget(1)
        out.write(b)
    }
    override fun write(b: ByteArray, off: Int, len: Int) {
        checkBudget(len)
        out.write(b, off, len)
    }
    private fun checkBudget(count: Int) {
        remaining -= count
        if (remaining <= 0) {
            DeviceProtection.requireSafeWrite(target, maxOf(1024L * 1024, count.toLong()))
            remaining = 1024L * 1024
        }
    }
}

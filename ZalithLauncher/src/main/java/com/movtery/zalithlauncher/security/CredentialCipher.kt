package com.movtery.zalithlauncher.security

import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Versioned, authenticated encryption; no plaintext fallback. */
object CredentialCipher {
    private val aad = "BLauncher/CurseForge/v1".toByteArray(Charsets.UTF_8)
    fun encrypt(value: String, key: SecretKey): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        cipher.updateAAD(aad)
        return byteArrayOf(1, cipher.iv.size.toByte()) + cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8))
    }
    fun decrypt(bytes: ByteArray, key: SecretKey): String {
        require(bytes.size >= 30 && bytes[0] == 1.toByte() && bytes[1] == 12.toByte()) { "Invalid credential envelope" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, bytes.copyOfRange(2, 14)))
        cipher.updateAAD(aad)
        return cipher.doFinal(bytes.copyOfRange(14, bytes.size)).toString(Charsets.UTF_8)
    }
}

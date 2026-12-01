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

package com.movtery.zalithlauncher.cloud

import android.content.Context
import android.security.KeyPairGeneratorSpec
import android.util.Base64
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.SecureRandom
import java.util.Calendar
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.security.auth.x500.X500Principal

/** Stores Dropbox tokens and pending PKCE state encrypted with an Android Keystore RSA key. */
internal class CloudSessionStore(context: Context) {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )
    private val secureRandom = SecureRandom()

    @Synchronized
    fun readSession(): String? = readEncrypted(SESSION_KEY)

    @Synchronized
    fun writeSession(value: String) = writeEncrypted(SESSION_KEY, value)

    @Synchronized
    fun savePendingAuthRequest(value: String) = writeEncrypted(PENDING_AUTH_KEY, value)

    @Synchronized
    fun readPendingAuthRequest(): String? = readEncrypted(PENDING_AUTH_KEY)

    @Synchronized
    fun consumePendingAuthRequest(): String? {
        val value = readEncrypted(PENDING_AUTH_KEY)
        preferences.edit().remove(PENDING_AUTH_KEY).commit()
        return value
    }

    @Synchronized
    fun clear() {
        preferences.edit().clear().commit()
    }

    private fun writeEncrypted(key: String, value: String) {
        val aesKey = ByteArray(AES_KEY_BYTES).also(secureRandom::nextBytes)
        val aesCipher = Cipher.getInstance(AES_TRANSFORMATION)
        aesCipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(aesKey, "AES"), secureRandom)
        val encrypted = aesCipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val iv = aesCipher.iv
        val wrappedKey = Cipher.getInstance(RSA_TRANSFORMATION).run {
            init(Cipher.ENCRYPT_MODE, getOrCreatePublicKey(), secureRandom)
            doFinal(aesKey)
        }

        val packed = ByteArrayOutputStream().use { bytes ->
            DataOutputStream(bytes).use { output ->
                output.writeByte(FORMAT_VERSION)
                output.writeInt(wrappedKey.size)
                output.write(wrappedKey)
                output.writeInt(iv.size)
                output.write(iv)
                output.write(encrypted)
            }
            bytes.toByteArray()
        }
        check(preferences.edit().putString(key, Base64.encodeToString(packed, Base64.NO_WRAP)).commit()) {
            "Could not persist encrypted Dropbox authentication data"
        }
    }

    private fun readEncrypted(key: String): String? {
        val encoded = preferences.getString(key, null) ?: return null
        return try {
            val packed = Base64.decode(encoded, Base64.NO_WRAP)
            DataInputStream(ByteArrayInputStream(packed)).use { input ->
                check(input.readUnsignedByte() == FORMAT_VERSION) { "Unsupported encrypted-session format" }
                val wrappedLength = input.readInt()
                check(wrappedLength in MIN_WRAPPED_KEY_BYTES..MAX_WRAPPED_KEY_BYTES) { "Invalid encrypted-key size" }
                val wrappedKey = ByteArray(wrappedLength).also(input::readFully)
                val ivLength = input.readInt()
                check(ivLength == GCM_IV_BYTES) { "Invalid encrypted-session IV" }
                val iv = ByteArray(ivLength).also(input::readFully)
                val encryptedLength = input.available()
                check(encryptedLength in MIN_ENCRYPTED_BYTES..MAX_ENCRYPTED_BYTES) { "Invalid encrypted-session payload" }
                val encrypted = ByteArray(encryptedLength).also(input::readFully)

                val keyStore = loadKeyStore()
                val privateKey = keyStore.getKey(KEY_ALIAS, null) as? PrivateKey
                    ?: throw IllegalStateException("Dropbox session key is unavailable")
                val aesKey = Cipher.getInstance(RSA_TRANSFORMATION).run {
                    init(Cipher.DECRYPT_MODE, privateKey)
                    doFinal(wrappedKey)
                }
                check(aesKey.size == AES_KEY_BYTES) { "Invalid encrypted-session key" }
                val cipher = Cipher.getInstance(AES_TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(aesKey, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
                String(cipher.doFinal(encrypted), Charsets.UTF_8)
            }
        } catch (_: Exception) {
            preferences.edit().remove(key).commit()
            null
        }
    }

    private fun getOrCreatePublicKey(): java.security.PublicKey {
        val keyStore = loadKeyStore()
        keyStore.getCertificate(KEY_ALIAS)?.let { return it.publicKey }

        val start = Calendar.getInstance()
        val end = Calendar.getInstance().apply { add(Calendar.YEAR, KEY_VALIDITY_YEARS) }
        val spec = KeyPairGeneratorSpec.Builder(appContext)
            .setAlias(KEY_ALIAS)
            .setSubject(X500Principal("CN=$KEY_ALIAS"))
            .setSerialNumber(BigInteger.ONE)
            .setStartDate(start.time)
            .setEndDate(end.time)
            .build()
        val generator = KeyPairGenerator.getInstance("RSA", ANDROID_KEY_STORE).apply {
            initialize(spec)
        }
        generator.generateKeyPair()
        return loadKeyStore().getCertificate(KEY_ALIAS)?.publicKey
            ?: throw IllegalStateException("Could not create the Dropbox session key")
    }

    private fun loadKeyStore(): KeyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }

    private companion object {
        const val PREFERENCES_NAME = "dropbox_sync_auth"
        const val SESSION_KEY = "session_v1"
        const val PENDING_AUTH_KEY = "pkce_auth_request_v1"
        const val KEY_ALIAS = "blauncher_dropbox_auth_v1"
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val RSA_TRANSFORMATION = "RSA/ECB/PKCS1Padding"
        const val AES_TRANSFORMATION = "AES/GCM/NoPadding"
        const val FORMAT_VERSION = 1
        const val AES_KEY_BYTES = 16
        const val GCM_IV_BYTES = 12
        const val GCM_TAG_BITS = 128
        const val MIN_WRAPPED_KEY_BYTES = 128
        const val MAX_WRAPPED_KEY_BYTES = 512
        const val MIN_ENCRYPTED_BYTES = 16
        const val MAX_ENCRYPTED_BYTES = 64 * 1024
        const val KEY_VALIDITY_YEARS = 30
    }
}

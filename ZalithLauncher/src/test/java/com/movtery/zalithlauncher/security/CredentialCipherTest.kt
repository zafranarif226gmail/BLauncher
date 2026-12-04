package com.movtery.zalithlauncher.security

import org.junit.Assert.*
import org.junit.Test
import javax.crypto.KeyGenerator

class CredentialCipherTest {
    private fun key() = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    @Test fun authenticatedRoundTripDoesNotWritePlaintext() {
        val key = key()
        val value = "test-key-not-a-real-credential"
        val encrypted = CredentialCipher.encrypt(value, key)
        assertFalse(encrypted.toString(Charsets.UTF_8).contains(value))
        assertEquals(value, CredentialCipher.decrypt(encrypted, key))
        assertFalse(encrypted.contentEquals(CredentialCipher.encrypt(value, key)))
    }
    @Test fun tamperingIsRejected() {
        val key = key()
        val encrypted = CredentialCipher.encrypt("test", key)
        encrypted[encrypted.lastIndex] = (encrypted.last().toInt() xor 1).toByte()
        try { CredentialCipher.decrypt(encrypted, key); fail("Tampered credential accepted") }
        catch (_: javax.crypto.AEADBadTagException) { }
    }
    @Test fun differentKeyCannotDecrypt() {
        val encrypted = CredentialCipher.encrypt("test", key())
        try { CredentialCipher.decrypt(encrypted, key()); fail("Wrong key accepted") }
        catch (_: javax.crypto.AEADBadTagException) { }
    }
    @Test fun malformedEnvelopeIsRejected() {
        try { CredentialCipher.decrypt(byteArrayOf(0, 0), key()); fail("Bad format accepted") }
        catch (_: IllegalArgumentException) { }
    }
}

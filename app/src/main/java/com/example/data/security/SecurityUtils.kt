package com.example.data.security

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object PasswordHasher {
    private const val ITERATIONS = 10000
    private const val KEY_LENGTH = 256
    private const val SALT_BYTES = 16
    private val random = SecureRandom()

    fun hashPassword(password: String): String {
        val salt = ByteArray(SALT_BYTES)
        random.nextBytes(salt)
        val hash = pbkdf2(password.toCharArray(), salt)
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hashB64 = Base64.encodeToString(hash, Base64.NO_WRAP)
        return "pbkdf2$$ITERATIONS$$saltB64$$hashB64"
    }

    fun verifyPassword(password: String, storedHash: String): Boolean {
        val parts = storedHash.split("$")
        if (parts.size != 4 || parts[0] != "pbkdf2") return false
        val iterations = parts[1].toIntOrNull() ?: return false
        val salt = runCatching { Base64.decode(parts[2], Base64.NO_WRAP) }.getOrNull() ?: return false
        val expected = runCatching { Base64.decode(parts[3], Base64.NO_WRAP) }.getOrNull() ?: return false
        val actual = pbkdf2(password.toCharArray(), salt, iterations)
        return MessageDigest.isEqual(expected, actual)
    }

    private fun pbkdf2(
        password: CharArray,
        salt: ByteArray,
        iterations: Int = ITERATIONS
    ): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, KEY_LENGTH)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return factory.generateSecret(spec).encoded
    }
}

class QrTokenManager(context: Context) {
    private val prefs = context.getSharedPreferences("reunion_qr_keystore", Context.MODE_PRIVATE)
    private val random = SecureRandom()

    private fun getOrCreateHmacKey(): ByteArray {
        val existing = prefs.getString(KEY_PREF, null)
        if (!existing.isNullOrBlank()) {
            return Base64.decode(existing, Base64.NO_WRAP)
        }
        val key = ByteArray(32)
        random.nextBytes(key)
        prefs.edit().putString(KEY_PREF, Base64.encodeToString(key, Base64.NO_WRAP)).apply()
        return key
    }

    fun generateParticipantToken(
        prefix: String,
        eventId: String,
        participantId: String
    ): String {
        val cleanPrefix = prefix.trim().ifBlank { "REU1" }.uppercase()
        val nonce = ByteArray(10)
        random.nextBytes(nonce)
        val nonceHex = nonce.joinToString("") { "%02x".format(it) }
        val signatureHex = computeSignature("$cleanPrefix|$eventId|$nonceHex|$participantId")
        return "$cleanPrefix|${eventId.take(8)}|$nonceHex|$signatureHex"
    }

    fun generateEventToken(eventId: String): String {
        val nonce = ByteArray(8)
        random.nextBytes(nonce)
        val nonceHex = nonce.joinToString("") { "%02x".format(it) }
        val sig = computeSignature("EVT|$eventId|$nonceHex")
        return "EVT|${eventId.take(8)}|$nonceHex|$sig"
    }

    fun verifyParticipantToken(
        token: String,
        expectedEventId: String,
        participantId: String
    ): Boolean {
        val parts = token.trim().split("|")
        if (parts.size != 4) return false
        val prefix = parts[0]
        val eventTag = parts[1]
        val nonceHex = parts[2]
        val providedSig = parts[3]
        if (eventTag != expectedEventId.take(8)) return false
        val expectedSig = computeSignature("$prefix|$expectedEventId|$nonceHex|$participantId")
        return MessageDigest.isEqual(
            expectedSig.toByteArray(Charsets.UTF_8),
            providedSig.toByteArray(Charsets.UTF_8)
        )
    }

    private fun computeSignature(payload: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(getOrCreateHmacKey(), "HmacSHA256"))
        val digest = mac.doFinal(payload.toByteArray(Charsets.UTF_8))
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val KEY_PREF = "qr_hmac_secret_v1"
    }
}

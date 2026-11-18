package com.cardsmanager.app.security

import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object ExportCrypto {
    private const val MAGIC = "CMZ1"
    private const val VERSION = 1
    private const val SALT_SIZE = 16
    private const val IV_SIZE = 12
    private const val TAG_BITS = 128

    fun isEncrypted(blob: ByteArray): Boolean =
        blob.size >= MAGIC.length &&
            (0 until MAGIC.length).all { index ->
                blob[index] == MAGIC[index].code.toByte()
            }

    fun encrypt(zipBytes: ByteArray, password: CharArray, iterations: Int = 200_000): ByteArray {
        val salt = ByteArray(SALT_SIZE).also { SecureRandom().nextBytes(it) }
        return try {
            val key = deriveKey(password, salt, iterations)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"))
            val ciphertext = cipher.doFinal(zipBytes)
            val header = ByteBuffer.allocate(MAGIC.length + 1 + 4 + SALT_SIZE)
                .put(MAGIC.toByteArray(Charsets.US_ASCII))
                .put(VERSION.toByte())
                .putInt(iterations)
                .put(salt)
                .array()
            header + cipher.iv + ciphertext
        } finally {
            password.fill('\u0000')
        }
    }

    fun decrypt(blob: ByteArray, password: CharArray): ByteArray? {
        return try {
            if (blob.size < MAGIC.length + 1 + 4 + SALT_SIZE + IV_SIZE + 16) return null
            val magic = String(blob, 0, MAGIC.length, Charsets.US_ASCII)
            if (magic != MAGIC) return null
            if (blob[MAGIC.length].toInt() != VERSION) return null
            val headerStart = MAGIC.length + 1
            val iterations = ByteBuffer.wrap(blob, headerStart, 4).int
            if (iterations < 10_000) return null
            val saltStart = headerStart + 4
            val salt = blob.copyOfRange(saltStart, saltStart + SALT_SIZE)
            val ivStart = saltStart + SALT_SIZE
            val iv = blob.copyOfRange(ivStart, ivStart + IV_SIZE)
            val ciphertext = blob.copyOfRange(ivStart + IV_SIZE, blob.size)
            val key = deriveKey(password, salt, iterations)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
            cipher.doFinal(ciphertext)
        } catch (_: Throwable) {
            null
        } finally {
            password.fill('\u0000')
        }
    }

    private fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec)
                .encoded
        } finally {
            spec.clearPassword()
        }
    }
}

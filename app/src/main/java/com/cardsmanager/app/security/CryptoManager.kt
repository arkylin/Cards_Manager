package com.cardsmanager.app.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

enum class LockType { NONE, PIN, PASSWORD, PATTERN }

enum class BootstrapResult { UNLOCKED, LOCKED, KEY_LOST }

class CryptoManager(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val random = SecureRandom()

    @Volatile
    private var dataKey: ByteArray? = null

    fun isUnlocked(): Boolean = dataKey != null

    fun lock() {
        dataKey?.fill(0)
        dataKey = null
    }

    fun lockType(): LockType {
        val stored = prefs.getString(KEY_LOCK_TYPE, null) ?: return LockType.NONE
        return LockType.entries.firstOrNull { it.name == stored } ?: LockType.NONE
    }

    fun hasUserLock(): Boolean =
        lockType() != LockType.NONE && prefs.contains(KEY_WRAPPED_PASS)

    fun pinLength(): Int = prefs.getInt(KEY_PIN_LENGTH, DEFAULT_PIN_LENGTH)

    fun isBiometricEnabled(): Boolean = prefs.getBoolean(KEY_BIO_ENABLED, false)

    fun hasBiometricWrap(): Boolean = prefs.contains(KEY_WRAPPED_BIO)

    fun bootstrap(): BootstrapResult {
        if (hasUserLock()) return BootstrapResult.LOCKED

        val stored = prefs.getString(KEY_WRAPPED_DEFAULT, null)
        if (stored != null) {
            val key = existingKeystoreKey() ?: return BootstrapResult.KEY_LOST
            val dek = decryptWithKey(key, unbase64(stored))
            if (dek == null || dek.size != DEK_SIZE) {
                dek?.fill(0)
                return BootstrapResult.KEY_LOST
            }
            dataKey = dek
            return BootstrapResult.UNLOCKED
        }

        if (hasEncryptedStorage()) return BootstrapResult.KEY_LOST

        val dek = ByteArray(DEK_SIZE).also(random::nextBytes)
        if (!wrapWithKeystore(dek)) {
            dek.fill(0)
            return BootstrapResult.KEY_LOST
        }
        dataKey = dek
        return BootstrapResult.UNLOCKED
    }

    fun unlockWithSecret(secret: CharArray): Boolean {
        val salt = prefs.getString(KEY_KDF_SALT, null) ?: return false
        val wrapped = prefs.getString(KEY_WRAPPED_PASS, null) ?: return false
        val iterations = prefs.getInt(KEY_KDF_ITERATIONS, DEFAULT_ITERATIONS)
        return try {
            val kek = deriveKek(secret, unbase64(salt), iterations)
            val dek = decryptWithKey(SecretKeySpec(kek, AES), unbase64(wrapped))
            kek.fill(0)
            if (dek == null || dek.size != DEK_SIZE) {
                dek?.fill(0)
                false
            } else {
                replaceDataKey(dek)
                true
            }
        } finally {
            secret.fill('\u0000')
        }
    }

    fun setupLock(type: LockType, secret: CharArray): Boolean {
        if (type == LockType.NONE) return false
        if (!isValidSecret(type, secret)) return false
        val dek = dataKey?.copyOf() ?: return false
        return try {
            writePassWrap(type, secret, dek)
        } finally {
            secret.fill('\u0000')
            dek.fill(0)
        }
    }

    fun changeSecret(type: LockType, secret: CharArray): Boolean = setupLock(type, secret)

    fun disableLock(): Boolean {
        val dek = dataKey?.copyOf() ?: return false
        return try {
            if (!wrapWithKeystore(dek)) return false
            deleteBiometricKey()
            prefs.edit()
                .remove(KEY_LOCK_TYPE)
                .remove(KEY_PIN_LENGTH)
                .remove(KEY_KDF_SALT)
                .remove(KEY_KDF_ITERATIONS)
                .remove(KEY_WRAPPED_PASS)
                .commit()
        } finally {
            dek.fill(0)
        }
    }

    fun encrypt(plaintext: ByteArray): ByteArray? {
        val copy = dataKey?.copyOf() ?: return null
        return try {
            encryptWithKey(SecretKeySpec(copy, AES), plaintext)
        } catch (_: Throwable) {
            null
        } finally {
            copy.fill(0)
        }
    }

    fun decrypt(blob: ByteArray): ByteArray? {
        val copy = dataKey?.copyOf() ?: return null
        return try {
            decryptWithKey(SecretKeySpec(copy, AES), blob)
        } finally {
            copy.fill(0)
        }
    }

    fun encryptFile(file: File, plaintext: ByteArray): Boolean = try {
        val encrypted = encrypt(plaintext) ?: return false
        file.writeBytes(encrypted)
        true
    } catch (_: Throwable) {
        false
    }

    fun decryptFile(file: File): ByteArray? = try {
        decrypt(file.readBytes())
    } catch (_: Throwable) {
        null
    }

    fun prepareBiometricEncryptCipher(): Cipher? = try {
        val key = createBiometricKey() ?: return null
        Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key) }
    } catch (_: Throwable) {
        null
    }

    fun completeBiometricSetup(cipher: Cipher): Boolean {
        val dek = dataKey?.copyOf() ?: return false
        return try {
            val ciphertext = cipher.doFinal(dek)
            val blob = byteArrayOf(VERSION.toByte()) + cipher.iv + ciphertext
            prefs.edit()
                .putString(KEY_WRAPPED_BIO, base64(blob))
                .putBoolean(KEY_BIO_ENABLED, true)
                .commit()
        } catch (_: Throwable) {
            false
        } finally {
            dek.fill(0)
        }
    }

    fun prepareBiometricDecryptCipher(): Cipher? {
        val blob = prefs.getString(KEY_WRAPPED_BIO, null)?.let(::unbase64) ?: return null
        val iv = extractIv(blob) ?: return null
        return try {
            val key = existingBiometricKey() ?: return null
            Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun completeBiometricUnlock(cipher: Cipher): Boolean {
        val blob = prefs.getString(KEY_WRAPPED_BIO, null)?.let(::unbase64) ?: return false
        if (blob.size <= HEADER_SIZE || blob[0] != VERSION.toByte()) return false
        val ciphertext = blob.copyOfRange(HEADER_SIZE, blob.size)
        return try {
            val dek = cipher.doFinal(ciphertext)
            if (dek.size != DEK_SIZE) {
                dek.fill(0)
                false
            } else {
                replaceDataKey(dek)
                true
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun resetAll() {
        lock()
        try {
            val store = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            store.deleteEntry(ALIAS_DEFAULT)
            store.deleteEntry(ALIAS_BIOMETRIC)
        } catch (_: Throwable) {
            // Locked-out recovery: clearing prefs is sufficient to start over.
        }
        prefs.edit().clear().commit()
    }
    fun disableBiometric(): Boolean {
        deleteBiometricKey()
        return true
    }

    private fun writePassWrap(type: LockType, secret: CharArray, dek: ByteArray): Boolean {
        val salt = ByteArray(SALT_SIZE).also(random::nextBytes)
        val kek = deriveKek(secret, salt, DEFAULT_ITERATIONS)
        val wrapped = try {
            encryptWithKey(SecretKeySpec(kek, AES), dek)
        } catch (_: Throwable) {
            null
        } finally {
            kek.fill(0)
        } ?: return false
        val committed = prefs.edit()
            .putString(KEY_LOCK_TYPE, type.name)
            .putInt(KEY_PIN_LENGTH, if (type == LockType.PIN) secret.size else 0)
            .putString(KEY_KDF_SALT, base64(salt))
            .putInt(KEY_KDF_ITERATIONS, DEFAULT_ITERATIONS)
            .putString(KEY_WRAPPED_PASS, base64(wrapped))
            .remove(KEY_WRAPPED_DEFAULT)
            .commit()
        return committed
    }

    private fun replaceDataKey(dek: ByteArray) {
        dataKey?.fill(0)
        dataKey = dek
    }

    private fun isValidSecret(type: LockType, secret: CharArray): Boolean = when (type) {
        LockType.NONE -> false
        LockType.PIN -> secret.size in MIN_PIN..MAX_PIN && secret.all { it.isDigit() }
        LockType.PASSWORD -> secret.size >= MIN_PASSWORD
        LockType.PATTERN -> secret.size >= MIN_PATTERN
    }

    private fun hasEncryptedStorage(): Boolean {
        val filesDir = appContext.filesDir
        if (File(filesDir, "cards.enc").exists()) return true
        val images = File(filesDir, "images")
        return images.listFiles()?.any { it.name.endsWith(".enc") } == true
    }

    private fun wrapWithKeystore(dek: ByteArray): Boolean = try {
        val key = createKeystoreKey()
        val blob = encryptWithKey(key, dek)
        prefs.edit().putString(KEY_WRAPPED_DEFAULT, base64(blob)).commit()
    } catch (_: Throwable) {
        false
    }

    private fun existingKeystoreKey(): SecretKey? = try {
        val store = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (store.getEntry(ALIAS_DEFAULT, null) as? KeyStore.SecretKeyEntry)?.secretKey
    } catch (_: Throwable) {
        null
    }

    private fun createKeystoreKey(): SecretKey {
        existingKeystoreKey()?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                ALIAS_DEFAULT,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setUserAuthenticationRequired(false)
                .build()
        )
        return generator.generateKey()
    }

    private fun existingBiometricKey(): SecretKey? = try {
        val store = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (store.getEntry(ALIAS_BIOMETRIC, null) as? KeyStore.SecretKeyEntry)?.secretKey
    } catch (_: Throwable) {
        null
    }

    private fun createBiometricKey(): SecretKey? {
        existingBiometricKey()?.let { return it }
        return try {
            val builder = KeyGenParameterSpec.Builder(
                ALIAS_BIOMETRIC,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setUserAuthenticationRequired(true)
                .setInvalidatedByBiometricEnrollment(true)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setUserAuthenticationParameters(
                    0,
                    KeyProperties.AUTH_BIOMETRIC_STRONG
                )
            } else {
                @Suppress("DEPRECATION")
                builder.setUserAuthenticationValidityDurationSeconds(-1)
            }
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            generator.init(builder.build())
            generator.generateKey()
        } catch (_: Throwable) {
            null
        }
    }

    private fun deleteBiometricKey() {
        try {
            val store = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            store.deleteEntry(ALIAS_BIOMETRIC)
        } catch (_: Throwable) {
            // Ignore: removing the wrap below is what disables biometric unlock.
        }
        prefs.edit()
            .remove(KEY_WRAPPED_BIO)
            .remove(KEY_BIO_ENABLED)
            .commit()
    }

    private fun deriveKek(secret: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(secret, salt, iterations, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec)
                .encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun encryptWithKey(key: SecretKey, plaintext: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val ciphertext = cipher.doFinal(plaintext)
        return byteArrayOf(VERSION.toByte()) + cipher.iv + ciphertext
    }

    private fun decryptWithKey(key: SecretKey, blob: ByteArray): ByteArray? {
        val iv = extractIv(blob) ?: return null
        val ciphertext = blob.copyOfRange(HEADER_SIZE, blob.size)
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
            cipher.doFinal(ciphertext)
        } catch (_: Throwable) {
            null
        }
    }

    private fun extractIv(blob: ByteArray): ByteArray? {
        if (blob.size < HEADER_SIZE + TAG_BYTES) return null
        if (blob[0] != VERSION.toByte()) return null
        return blob.copyOfRange(1, 1 + IV_SIZE)
    }

    private fun base64(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun unbase64(text: String): ByteArray = Base64.decode(text, Base64.NO_WRAP)

    companion object {
        private const val PREFS = "wallet_security"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val ALIAS_DEFAULT = "wallet.default.v1"
        private const val ALIAS_BIOMETRIC = "wallet.biometric.v1"
        private const val AES = "AES"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val VERSION = 1
        private const val IV_SIZE = 12
        private const val TAG_BITS = 128
        private const val TAG_BYTES = 16
        private const val HEADER_SIZE = 1 + IV_SIZE
        private const val DEK_SIZE = 32
        private const val SALT_SIZE = 16
        private const val DEFAULT_ITERATIONS = 150_000
        private const val DEFAULT_PIN_LENGTH = 6
        private const val MIN_PIN = 4
        private const val MAX_PIN = 8
        private const val MIN_PASSWORD = 6
        private const val MIN_PATTERN = 4
        private const val KEY_LOCK_TYPE = "lock_type"
        private const val KEY_PIN_LENGTH = "pin_length"
        private const val KEY_KDF_SALT = "kdf_salt"
        private const val KEY_KDF_ITERATIONS = "kdf_iterations"
        private const val KEY_WRAPPED_PASS = "wrapped_dek_pass"
        private const val KEY_WRAPPED_DEFAULT = "wrapped_dek_default"
        private const val KEY_WRAPPED_BIO = "wrapped_dek_bio"
        private const val KEY_BIO_ENABLED = "biometric_enabled"
    }
}

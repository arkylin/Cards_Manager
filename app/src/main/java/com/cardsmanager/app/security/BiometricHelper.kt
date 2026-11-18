package com.cardsmanager.app.security

import android.app.Activity
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import androidx.core.content.ContextCompat
import javax.crypto.Cipher

class BiometricHelper(
    private val activity: Activity,
    private val crypto: CryptoManager
) {
    fun canAuthenticate(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val manager = activity.getSystemService(BiometricManager::class.java) ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
                BiometricManager.BIOMETRIC_SUCCESS
        } else {
            manager.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS
        }
    }

    fun unlock(onResult: (Boolean) -> Unit) {
        val cipher = crypto.prepareBiometricDecryptCipher()
        if (cipher == null) {
            onResult(false)
            return
        }
        prompt(cipher, "指纹解锁", "使用密码") { authenticated ->
            onResult(authenticated && crypto.completeBiometricUnlock(cipher))
        }
    }

    fun enable(onResult: (Boolean) -> Unit) {
        val cipher = crypto.prepareBiometricEncryptCipher()
        if (cipher == null) {
            onResult(false)
            return
        }
        prompt(cipher, "启用指纹解锁", "取消") { authenticated ->
            onResult(authenticated && crypto.completeBiometricSetup(cipher))
        }
    }

    private fun prompt(
        cipher: Cipher,
        title: String,
        negative: String,
        onResult: (Boolean) -> Unit
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            onResult(false)
            return
        }
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt.Builder(activity)
            .setTitle(title)
            .setSubtitle("卡包本地加密数据")
            .setNegativeButton(negative, executor) { _, _ -> onResult(false) }
            .build()
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onResult(true)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                onResult(false)
            }

            override fun onAuthenticationFailed() {
                // Keep the prompt open; the user may retry the fingerprint.
            }
        }
        try {
            prompt.authenticate(
                BiometricPrompt.CryptoObject(cipher),
                android.os.CancellationSignal(),
                executor,
                callback
            )
        } catch (_: Throwable) {
            onResult(false)
        }
    }
}

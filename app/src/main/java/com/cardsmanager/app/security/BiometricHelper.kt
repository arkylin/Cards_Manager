package com.cardsmanager.app.security

import android.app.Activity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.util.concurrent.atomic.AtomicBoolean
import javax.crypto.Cipher

class BiometricHelper(
    private val activity: Activity,
    private val crypto: CryptoManager
) {
    fun canAuthenticate(): Boolean {
        val host = activity as? FragmentActivity ?: return false
        return BiometricManager.from(host)
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }

    fun unlock(onResult: (Boolean) -> Unit) {
        val cipher = crypto.prepareBiometricDecryptCipher()
        if (cipher == null) {
            onResult(false)
            return
        }
        authenticate(cipher, "指纹解锁", "使用应用凭据") { authenticated ->
            onResult(authenticated && crypto.completeBiometricUnlock(cipher))
        }
    }

    fun enable(onResult: (Boolean) -> Unit) {
        val cipher = crypto.prepareBiometricEncryptCipher()
        if (cipher == null) {
            onResult(false)
            return
        }
        authenticate(cipher, "启用指纹解锁", "取消") { authenticated ->
            onResult(authenticated && crypto.completeBiometricSetup(cipher))
        }
    }

    private fun authenticate(
        cipher: Cipher,
        title: String,
        negative: String,
        onResult: (Boolean) -> Unit
    ) {
        val host = activity as? FragmentActivity
        if (host == null) {
            onResult(false)
            return
        }
        val delivered = AtomicBoolean(false)
        val finish: (Boolean) -> Unit = { authenticated ->
            if (delivered.compareAndSet(false, true)) onResult(authenticated)
        }
        val executor = ContextCompat.getMainExecutor(host)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                finish(true)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                finish(false)
            }

            override fun onAuthenticationFailed() {
                // Keep the prompt open so the user can retry the fingerprint.
            }
        }
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle("卡包本地加密数据")
            .setNegativeButtonText(negative)
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .setConfirmationRequired(false)
            .build()
        try {
            BiometricPrompt(host, executor, callback)
                .authenticate(info, BiometricPrompt.CryptoObject(cipher))
        } catch (_: Throwable) {
            finish(false)
        }
    }
}

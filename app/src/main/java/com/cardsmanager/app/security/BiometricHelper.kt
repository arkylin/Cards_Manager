package com.cardsmanager.app.security

import android.app.Activity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.cardsmanager.app.settings.LauncherIconController
import com.cardsmanager.app.settings.logoRes
import java.util.concurrent.atomic.AtomicBoolean
import javax.crypto.Cipher

/**
 * 一次指纹交互的结果。以前这里只有一个 Boolean：系统报的锁定、硬件不可用、密钥作废
 * 全被压成 false，界面只剩一句“指纹解锁未完成”，看不出是哪一环坏了。
 */
data class BiometricOutcome(
    val ok: Boolean,
    val message: String? = null,
    /** 指纹状态已被清掉（密钥作废或包裹解不开），调用方要把开关和锁屏状态刷回去 */
    val reset: Boolean = false
) {
    companion object {
        val Success = BiometricOutcome(ok = true)

        /** 用户自己按了取消或返回：不提示，也不算失败 */
        val Cancelled = BiometricOutcome(ok = false)
    }
}

class BiometricHelper(
    private val activity: Activity,
    private val crypto: CryptoManager
) {
    fun canAuthenticate(): Boolean = authenticateStatus() == BiometricManager.BIOMETRIC_SUCCESS

    /** 用不了指纹时给出人话原因；能用时给 null。 */
    fun availabilityHint(): String? = when (authenticateStatus()) {
        BiometricManager.BIOMETRIC_SUCCESS -> null
        BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "系统里还没有录入指纹"
        BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> "这台设备没有指纹硬件"
        BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> "指纹硬件暂时不可用"
        BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> "系统需要更新安全组件后才能用指纹"
        BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED -> "系统不支持这套指纹参数"
        BiometricManager.BIOMETRIC_STATUS_UNKNOWN -> "指纹状态未知"
        else -> "当前无法使用指纹"
    }

    fun unlock(onResult: (BiometricOutcome) -> Unit) {
        val prepared = crypto.prepareBiometricDecryptCipher()
        val cipher = prepared.cipher
        if (cipher == null) {
            onResult(failureFor(prepared.state))
            return
        }
        authenticate(cipher, "指纹解锁", "使用应用凭据") { outcome ->
            if (!outcome.ok) {
                onResult(outcome)
                return@authenticate
            }
            if (crypto.completeBiometricUnlock(cipher)) {
                onResult(BiometricOutcome.Success)
            } else {
                onResult(
                    BiometricOutcome(false, "指纹数据已失效，请在设置里重新开启指纹解锁", reset = true)
                )
            }
        }
    }

    fun enable(onResult: (BiometricOutcome) -> Unit) {
        availabilityHint()?.let { hint ->
            onResult(BiometricOutcome(false, hint))
            return
        }
        val prepared = crypto.prepareBiometricEncryptCipher()
        val cipher = prepared.cipher
        if (cipher == null) {
            onResult(failureFor(prepared.state))
            return
        }
        authenticate(cipher, "启用指纹解锁", "取消") { outcome ->
            if (!outcome.ok) {
                onResult(outcome)
                return@authenticate
            }
            if (crypto.completeBiometricSetup(cipher)) {
                onResult(BiometricOutcome.Success)
            } else {
                onResult(BiometricOutcome(false, "指纹启用失败，请重试"))
            }
        }
    }

    private fun authenticateStatus(): Int {
        val host = activity as? FragmentActivity ?: return BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE
        return BiometricManager.from(host)
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
    }

    private fun failureFor(state: BiometricKeyState): BiometricOutcome = when (state) {
        BiometricKeyState.NOT_ENABLED ->
            BiometricOutcome(false, "指纹解锁未开启，请先用凭据解锁")
        BiometricKeyState.KEY_INVALIDATED ->
            BiometricOutcome(false, "指纹信息已变更，指纹密钥已失效，请重新开启指纹解锁", reset = true)
        BiometricKeyState.KEY_MISSING ->
            BiometricOutcome(false, "指纹密钥已丢失，请重新开启指纹解锁", reset = true)
        BiometricKeyState.CIPHER_FAILED ->
            BiometricOutcome(false, "指纹密钥不可用，请重新开启指纹解锁", reset = true)
        BiometricKeyState.READY ->
            BiometricOutcome(false, "指纹不可用")
    }

    private fun authenticate(
        cipher: Cipher,
        title: String,
        negative: String,
        onResult: (BiometricOutcome) -> Unit
    ) {
        val host = activity as? FragmentActivity
        if (host == null) {
            onResult(BiometricOutcome(false, "当前界面打不开指纹弹窗"))
            return
        }
        val delivered = AtomicBoolean(false)
        val finish: (BiometricOutcome) -> Unit = { outcome ->
            if (delivered.compareAndSet(false, true)) onResult(outcome)
        }
        val executor = ContextCompat.getMainExecutor(host)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                finish(BiometricOutcome.Success)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                finish(outcomeForError(errorCode, errString))
            }

            override fun onAuthenticationFailed() {
                // Keep the prompt open so the user can retry the fingerprint.
            }
        }
        val prompt = BiometricPrompt(host, executor, callback)
        // 系统指纹弹窗里的小图标默认读 manifest 的应用级图标（中性配色，安装后不可改）。
        // 这里按当前风格显式传一份 logo，弹窗图标才和桌面图标一致。logo 只有 API 35 以上
        // 才会真的交给系统，个别机型读不出来时退回不带 logo 的弹窗，
        // 不能因为一个图标把整次认证挡在门外。
        val attempts = listOf(
            promptInfo(host, title, negative, withLogo = true),
            promptInfo(host, title, negative, withLogo = false)
        )
        attempts.forEachIndexed { index, info ->
            val started = runCatching {
                prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher))
            }.isSuccess
            if (started) return
            if (index == attempts.lastIndex) {
                finish(BiometricOutcome(false, "系统指纹弹窗打不开，请用凭据解锁"))
            }
        }
    }

    private fun promptInfo(
        host: FragmentActivity,
        title: String,
        negative: String,
        withLogo: Boolean
    ): BiometricPrompt.PromptInfo {
        val builder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle("卡包本地加密数据")
            .setNegativeButtonText(negative)
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .setConfirmationRequired(false)
        if (withLogo) {
            builder.setLogoRes(LauncherIconController.stored(host).logoRes)
            builder.setLogoDescription("卡包")
        }
        return builder.build()
    }

    private fun outcomeForError(errorCode: Int, errString: CharSequence): BiometricOutcome =
        when (errorCode) {
            BiometricPrompt.ERROR_USER_CANCELED,
            BiometricPrompt.ERROR_NEGATIVE_BUTTON,
            BiometricPrompt.ERROR_CANCELED -> BiometricOutcome.Cancelled

            BiometricPrompt.ERROR_LOCKOUT ->
                BiometricOutcome(false, "指纹尝试次数过多，请输入凭据或稍后再试")
            BiometricPrompt.ERROR_LOCKOUT_PERMANENT ->
                BiometricOutcome(false, "指纹已被系统锁定，请输入凭据后重新录入指纹")
            BiometricPrompt.ERROR_HW_NOT_PRESENT ->
                BiometricOutcome(false, "这台设备没有指纹硬件")
            BiometricPrompt.ERROR_HW_UNAVAILABLE ->
                BiometricOutcome(false, "指纹硬件暂时不可用")
            BiometricPrompt.ERROR_NO_SPACE ->
                BiometricOutcome(false, "指纹服务空间不足，重启后再试")
            BiometricPrompt.ERROR_TIMEOUT ->
                BiometricOutcome(false, "指纹认证超时，请重试")
            BiometricPrompt.ERROR_UNABLE_TO_PROCESS ->
                BiometricOutcome(false, "指纹认证失败，请重试")
            BiometricPrompt.ERROR_SECURITY_UPDATE_REQUIRED ->
                BiometricOutcome(false, "系统需要更新安全组件后才能用指纹")
            else -> BiometricOutcome(
                false,
                errString.toString().ifBlank { "指纹认证失败（$errorCode）" }
            )
        }
}

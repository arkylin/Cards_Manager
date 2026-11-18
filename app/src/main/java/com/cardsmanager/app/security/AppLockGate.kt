package com.cardsmanager.app.security

object AppLockGate {
    val biometricAutoPrompt = BiometricAutoPromptGate()

    @Volatile
    var lastStoppedAt: Long = 0L

    @Volatile
    var suppressAutoLockUntil: Long = 0L
}

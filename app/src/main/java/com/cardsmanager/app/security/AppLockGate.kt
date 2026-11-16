package com.cardsmanager.app.security

object AppLockGate {
    @Volatile
    var lastStoppedAt: Long = 0L

    @Volatile
    var suppressAutoLockUntil: Long = 0L
}

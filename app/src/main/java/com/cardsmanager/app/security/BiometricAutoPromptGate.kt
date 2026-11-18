package com.cardsmanager.app.security

/**
 * Once-per-lock-session gate for the automatic biometric prompt.
 *
 * Call [shouldPrompt] with the current session id, then [markPrompted] before showing the
 * prompt. Cancelled or failed attempts therefore stay silent until the next lock session, while
 * an explicit user retry can still call the biometric helper directly.
 */
class BiometricAutoPromptGate {
    private var session: Int? = null
    private var prompted = false
    private var succeeded = false

    @Synchronized
    fun shouldPrompt(sessionId: Int): Boolean {
        if (sessionId != session) resetTo(sessionId)
        return !prompted
    }

    @Synchronized
    fun markPrompted(sessionId: Int) {
        if (sessionId != session) resetTo(sessionId)
        prompted = true
    }

    @Synchronized
    fun markSucceeded(sessionId: Int) {
        if (sessionId != session) return
        prompted = true
        succeeded = true
    }

    @Synchronized
    fun hasSucceeded(sessionId: Int): Boolean = sessionId == session && succeeded

    @Synchronized
    fun reset() {
        session = null
        prompted = false
        succeeded = false
    }

    private fun resetTo(sessionId: Int) {
        session = sessionId
        prompted = false
        succeeded = false
    }
}

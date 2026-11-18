package com.cardsmanager.app.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BiometricAutoPromptGateTest {

    @Test
    fun firstPromptIsAllowedForANewSession() {
        val gate = BiometricAutoPromptGate()
        assertTrue(gate.shouldPrompt(1))
        gate.markPrompted(1)
        assertFalse(gate.shouldPrompt(1))
    }

    @Test
    fun cancelledAttemptDoesNotPromptAgainInTheSameSession() {
        val gate = BiometricAutoPromptGate()
        assertTrue(gate.shouldPrompt(4))
        gate.markPrompted(4)
        // Recomposition or a resumed activity repeats the same check.
        repeat(3) { assertFalse(gate.shouldPrompt(4)) }
        assertFalse(gate.hasSucceeded(4))
    }

    @Test
    fun failedAttemptDoesNotPromptAgainInTheSameSession() {
        val gate = BiometricAutoPromptGate()
        assertTrue(gate.shouldPrompt(9))
        gate.markPrompted(9)
        assertFalse(gate.shouldPrompt(9))
    }

    @Test
    fun newLockSessionPromptsOnceAgain() {
        val gate = BiometricAutoPromptGate()
        assertTrue(gate.shouldPrompt(1))
        gate.markPrompted(1)
        assertTrue(gate.shouldPrompt(2))
        gate.markPrompted(2)
        assertFalse(gate.shouldPrompt(2))
    }

    @Test
    fun staleSuccessIsIgnored() {
        val gate = BiometricAutoPromptGate()
        assertTrue(gate.shouldPrompt(2))
        gate.markSucceeded(1)
        assertFalse(gate.hasSucceeded(1))
        assertFalse(gate.hasSucceeded(2))
        gate.markSucceeded(2)
        assertTrue(gate.hasSucceeded(2))
        assertFalse(gate.shouldPrompt(2))
    }

    @Test
    fun successSuppressesThePromptForThatSession() {
        val gate = BiometricAutoPromptGate()
        assertTrue(gate.shouldPrompt(5))
        gate.markSucceeded(5)
        assertFalse(gate.shouldPrompt(5))
    }

    @Test
    fun resetAllowsPromptingTheSameSessionAgain() {
        val gate = BiometricAutoPromptGate()
        assertTrue(gate.shouldPrompt(3))
        gate.markPrompted(3)
        assertFalse(gate.shouldPrompt(3))
        gate.reset()
        assertTrue(gate.shouldPrompt(3))
        assertFalse(gate.hasSucceeded(3))
    }
}

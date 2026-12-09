package com.energyeffect.server.routes

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Лимит попыток входа: счётчик и окно времени. */
class LoginThrottleTest {

    @Test
    fun `пять неудач блокируют вход`() {
        val key = "test-five-failures"
        repeat(4) { LoginThrottle.recordFailure(key, now = 0) }
        assertFalse(LoginThrottle.isBlocked(key, now = 0))
        LoginThrottle.recordFailure(key, now = 0)
        assertTrue(LoginThrottle.isBlocked(key, now = 0))
    }

    @Test
    fun `после пяти минут блокировка снимается`() {
        val key = "test-window-expiry"
        repeat(5) { LoginThrottle.recordFailure(key, now = 0) }
        assertTrue(LoginThrottle.isBlocked(key, now = 0))
        assertFalse(LoginThrottle.isBlocked(key, now = 5 * 60 * 1000L + 1))
    }

    @Test
    fun `успешный вход сбрасывает счётчик`() {
        val key = "test-clear"
        repeat(5) { LoginThrottle.recordFailure(key, now = 0) }
        LoginThrottle.clear(key)
        assertFalse(LoginThrottle.isBlocked(key, now = 0))
    }
}

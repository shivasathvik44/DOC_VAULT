package com.vault

import com.vault.core.auth.*
import java.io.Closeable
import org.junit.Assert.*
import org.junit.Test

class SessionCoordinatorTest {
    private var now = 0L

    private fun authority() = SessionCoordinator { now }.also { it.foreground() }

    private fun unlock(c: SessionCoordinator): SessionPermit {
        c.complete(c.begin()!!, true)
        return c.current()
    }

    private fun rejected(block: () -> Unit) {
        try {
            block()
            fail("Authorization required")
        } catch (_: AuthorizationExpired) {}
    }

    @Test
    fun cancelledNativeRequestMustFinishBeforeNewPromptCanStart() {
        val c = authority()
        val old = c.begin()!!
        assertTrue(c.reservePrompt(old))
        c.lock()
        val next = c.begin()!!
        assertFalse(c.reservePrompt(next))
        c.finishPrompt(old)
        assertTrue(c.reservePrompt(next))
        c.complete(old, true)
        rejected { c.current() }
        c.complete(next, true)
        assertTrue(c.current().isAuthorized())
    }

    @Test
    fun coldProcessNeverRestoresAuthorization() {
        rejected { authority().current() }
    }

    @Test
    fun successCreatesOnlyCurrentPermit() {
        val c = authority()
        assertTrue(unlock(c).isAuthorized())
        c.lock()
        rejected { c.current() }
    }

    @Test
    fun duplicatePromptIsRejected() {
        val c = authority()
        assertNotNull(c.begin())
        assertNull(c.begin())
    }

    @Test
    fun lateSuccessAfterCancelCannotUnlock() {
        val c = authority()
        val id = c.begin()!!
        c.lock()
        c.complete(id, true)
        rejected { c.current() }
    }

    @Test
    fun staleSuccessCannotUnlockNewRequest() {
        val c = authority()
        val first = c.begin()!!
        c.complete(first, false)
        c.begin()
        c.complete(first, true)
        rejected { c.current() }
    }

    @Test
    fun failureRemainsLocked() {
        val c = authority()
        c.complete(c.begin()!!, false)
        rejected { c.current() }
    }

    @Test
    fun defaultBackgroundImmediatelyRevokesResources() {
        val c = authority()
        val p = unlock(c)
        var closed = false
        p.track(Closeable { closed = true })
        c.background()
        assertTrue(closed)
        rejected { p.check() }
        c.foreground()
        rejected { c.current() }
    }

    @Test
    fun graceHidesAccessAndClosesResourcesWithoutReusingThem() {
        val c = authority()
        c.timeout = LockTimeout.Seconds30
        val p = unlock(c)
        var closed = false
        p.track(Closeable { closed = true })
        c.background()
        rejected { p.check() }
        assertTrue(closed)
        now = 29_999
        c.foreground()
        assertSame(p, c.current())
    }

    @Test
    fun elapsedGraceLocksEvenWithoutTimerDelivery() {
        val c = authority()
        c.timeout = LockTimeout.Minute
        val p = unlock(c)
        c.background()
        now = 60_000
        c.foreground()
        rejected { p.check() }
        rejected { c.current() }
    }

    @Test
    fun timerRevokesStoppedSession() {
        val c = authority()
        c.timeout = LockTimeout.Minutes5
        val p = unlock(c)
        c.background()
        now = 300_001
        c.expireBackground()
        rejected { p.check() }
    }

    @Test
    fun callbacksWaitForForegroundAndExpire() {
        val c = authority()
        val id = c.begin()!!
        c.background()
        c.complete(id, true)
        rejected { c.current() }
        now = 120_001
        c.foreground()
        rejected { c.current() }
    }

    @Test
    fun validCredentialResultCanCompleteOnResume() {
        val c = authority()
        val id = c.begin()!!
        c.background()
        c.complete(id, true)
        c.foreground()
        assertTrue(c.current().isAuthorized())
    }

    @Test
    fun manualLockRevokesEvenWithinGrace() {
        val c = authority()
        c.timeout = LockTimeout.Minutes5
        val p = unlock(c)
        c.background()
        c.lock()
        c.foreground()
        rejected { p.check() }
    }

    @Test
    fun previousEpochCannotDeliverAfterReauthentication() {
        val c = authority()
        val p = unlock(c)
        c.lock()
        unlock(c)
        rejected { p.deliver { fail("Stale delivery") } }
    }

    @Test
    fun missingSetupIsFailClosed() {
        val c = authority()
        c.setupRequired(true)
        assertEquals(AuthPhase.SetupRequired, c.state.value.phase)
        rejected { c.current() }
    }
}

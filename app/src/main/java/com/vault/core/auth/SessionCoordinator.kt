package com.vault.core.auth

import java.io.Closeable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class AuthorizationExpired :
    java.util.concurrent.CancellationException("Vault authorization is required")

enum class LockTimeout(val millis: Long, val label: String) {
    Immediately(0, "Immediately"),
    Seconds30(30_000, "After 30 seconds"),
    Minute(60_000, "After 1 minute"),
    Minutes5(300_000, "After 5 minutes"),
}

enum class AuthPhase {
    Locked,
    SetupRequired,
    Authenticating,
    Unlocked,
    Revoking,
    Unavailable,
}

data class AuthState(
    val phase: AuthPhase = AuthPhase.Locked,
    val generation: Long = 0,
    val foreground: Boolean = false,
    val message: String? = null,
)

/** Process-only capability; no serialization, paths, keys or credentials. */
class SessionPermit internal constructor(val generation: Long, val authenticatedAt: Long) {
    private val valid = AtomicBoolean(true)
    @Volatile private var foreground = true
    private val resources = ConcurrentHashMap.newKeySet<Closeable>()

    @Synchronized
    fun <T> deliver(block: () -> T): T {
        check()
        return block()
    }

    fun check() {
        if (!valid.get() || !foreground) throw AuthorizationExpired()
    }

    fun isAuthorized(): Boolean = valid.get() && foreground

    fun isValid(): Boolean = valid.get()

    fun track(resource: Closeable) {
        check()
        resources.add(resource)
        if (!isAuthorized()) {
            resources.remove(resource)
            resource.close()
            throw AuthorizationExpired()
        }
    }

    fun forget(resource: Closeable) {
        resources.remove(resource)
    }

    internal fun resume() {
        if (valid.get()) foreground = true
    }

    internal fun pause() {
        synchronized(this) { foreground = false }
        closeResources()
    }

    internal fun revoke() {
        synchronized(this) {
            valid.set(false)
            foreground = false
        }
        closeResources()
    }

    private fun closeResources() {
        resources.toList().forEach { resource ->
            resources.remove(resource)
            runCatching { resource.close() }
        }
    }
}

/** All transitions are synchronized; the authority and request IDs never survive process death. */
class SessionCoordinator(private val elapsed: () -> Long) {
    private val mutable = MutableStateFlow(AuthState())
    val state = mutable.asStateFlow()
    private var counter = 0L
    private var request: Long? = null
    private var nativePrompt: Long? = null
    private var requestedAt = 0L
    private var pendingSuccess = false
    private var permit: SessionPermit? = null
    private var backgroundAt: Long? = null
    @Volatile var timeout = LockTimeout.Immediately
    var onRevoke: (() -> Unit)? = null

    @Synchronized
    fun current(): SessionPermit = permit?.also { it.check() } ?: throw AuthorizationExpired()

    @Synchronized fun outstandingPrompt(): Long? = nativePrompt

    @Synchronized
    fun reservePrompt(id: Long): Boolean {
        if (request != id || nativePrompt != null) return false
        nativePrompt = id
        return true
    }

    @Synchronized
    fun finishPrompt(id: Long) {
        if (nativePrompt == id) nativePrompt = null
    }

    @Synchronized fun activeRequest(): Long? = request

    @Synchronized
    fun setupRequired(required: Boolean) {
        if (required)
            lock("Set up a secure screen lock in Android settings.", AuthPhase.SetupRequired)
        else if (mutable.value.phase == AuthPhase.SetupRequired)
            mutable.value = mutable.value.copy(phase = AuthPhase.Locked, message = null)
    }

    @Synchronized
    fun begin(): Long? {
        if (
            !mutable.value.foreground ||
                request != null ||
                mutable.value.phase == AuthPhase.SetupRequired
        )
            return null
        if (permit != null) lock()
        request = ++counter
        requestedAt = elapsed()
        pendingSuccess = false
        mutable.value = mutable.value.copy(phase = AuthPhase.Authenticating, message = null)
        return request
    }

    @Synchronized
    fun complete(id: Long, success: Boolean, message: String? = null) {
        if (request != id || elapsed() - requestedAt > 120_000) return
        if (!success) {
            request = null
            pendingSuccess = false
            mutable.value = mutable.value.copy(phase = AuthPhase.Locked, message = message)
            return
        }
        if (!mutable.value.foreground) {
            pendingSuccess = true
            return
        }
        request = null
        pendingSuccess = false
        permit = SessionPermit(++counter, elapsed())
        backgroundAt = null
        mutable.value = AuthState(AuthPhase.Unlocked, counter, true)
    }

    @Synchronized
    fun foreground() {
        val bg = backgroundAt
        if (bg != null && elapsed() - bg >= timeout.millis) lock()
        mutable.value = mutable.value.copy(foreground = true)
        permit?.resume()
        if (request != null && elapsed() - requestedAt > 120_000)
            lock("Authentication expired. Try again.")
        else if (pendingSuccess) complete(request!!, true)
        backgroundAt = null
    }

    @Synchronized
    fun obscure() {
        mutable.value = mutable.value.copy(foreground = false)
        permit?.pause()
    }

    @Synchronized
    fun background() {
        obscure()
        if (request != null)
            return // Only the current OS prompt may finish; success waits for foreground.
        if (permit != null) {
            if (backgroundAt == null) backgroundAt = elapsed()
            if (timeout == LockTimeout.Immediately) lock()
        }
    }

    @Synchronized
    fun expireBackground() {
        if (backgroundAt?.let { elapsed() - it >= timeout.millis } == true) lock()
        if (request != null && elapsed() - requestedAt > 120_000)
            lock("Authentication expired. Try again.")
    }

    @Synchronized
    fun lock(message: String? = null, phase: AuthPhase = AuthPhase.Locked) {
        request = null
        pendingSuccess = false
        backgroundAt = null
        mutable.value =
            mutable.value.copy(phase = AuthPhase.Revoking, generation = ++counter, message = null)
        permit?.revoke()
        permit = null
        onRevoke?.invoke()
        mutable.value = mutable.value.copy(phase = phase, message = message)
    }
}

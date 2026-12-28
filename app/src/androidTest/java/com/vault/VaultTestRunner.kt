package com.vault

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.result.ActivityResultLauncher
import androidx.test.runner.AndroidJUnitRunner
import com.vault.core.auth.*

/**
 * Only the test APK contains the double. The separately registered standard runner uses the
 * production Application.
 */
class VaultTestRunner : AndroidJUnitRunner() {
    override fun newApplication(cl: ClassLoader, className: String, context: Context): Application {
        return super.newApplication(cl, TestVaultApplication::class.java.name, context)
    }
}

object TestAuthorization {
    fun permit(): SessionPermit {
        val authority = SessionCoordinator(android.os.SystemClock::elapsedRealtime)
        authority.foreground()
        authority.complete(authority.begin()!!, true)
        return authority.current()
    }
}

class TestVaultApplication : VaultApplication() {
    override fun createAuthenticator(
        host: MainActivity,
        launcher: ActivityResultLauncher<Intent>,
    ): DeviceAuthenticator =
        object : DeviceAuthenticator {
            override val strongAvailable = true
            override val credentialAvailable = true

            override fun authenticate(request: Long, credentialOnly: Boolean) {
                sessions.complete(request, true)
            }

            override fun cancel() {}
        }

    override fun onAuthenticationHostReady(host: MainActivity) {
        if (sessions.state.value.phase != AuthPhase.Unlocked) host.authenticate(false)
    }
}

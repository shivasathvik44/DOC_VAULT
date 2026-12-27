package com.vault

import android.app.Activity
import android.app.KeyguardManager
import android.content.*
import android.os.*
import android.provider.Settings
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.vault.core.auth.*
import com.vault.core.model.OTHER_COLLECTION_ID
import com.vault.feature.document.viewer.PdfMemoryPressure
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    val vault
        get() = application as VaultApplication

    lateinit var authenticator: DeviceAuthenticator
        private set

    private val handler = Handler(Looper.getMainLooper())
    private val expire = Runnable { vault.sessions.expireBackground() }
    private var credentialTicket: Long? = null
    private var topResumed = false
    private val credentials =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            credentialTicket?.let {
                vault.sessions.finishPrompt(it)
                vault.sessions.complete(
                    it,
                    result.resultCode == Activity.RESULT_OK,
                    if (result.resultCode == Activity.RESULT_OK) null
                    else "Authentication cancelled.",
                )
            }
            credentialTicket = null
        }

    data class PickerSelection(
        val uris: List<android.net.Uri>,
        val parent: String,
        val multiple: Boolean,
        val expiresAt: Long,
    )

    val selection = mutableStateOf<PickerSelection?>(null)
    private var picking: PickerSelection? = null
    private val singlePicker =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            acceptSelection(listOfNotNull(uri))
        }
    private val multiplePicker =
        registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
            acceptSelection(it)
        }

    private fun acceptSelection(uris: List<android.net.Uri>) {
        val ticket = picking
        picking = null
        if (ticket != null && uris.isNotEmpty() && SystemClock.elapsedRealtime() < ticket.expiresAt)
            selection.value = ticket.copy(uris = uris)
    }

    fun selectPdf(multiple: Boolean, parent: String = OTHER_COLLECTION_ID) {
        if (runCatching { vault.sessions.current() }.isFailure) return
        selection.value = null
        picking =
            PickerSelection(emptyList(), parent, multiple, SystemClock.elapsedRealtime() + 300_000)
        if (multiple) multiplePicker.launch(arrayOf("application/pdf"))
        else singlePicker.launch(arrayOf("application/pdf"))
    }

    fun consumeSelection(): PickerSelection? {
        if (runCatching { vault.sessions.current() }.isFailure) return null
        val result = selection.value
        selection.value = null
        return result?.takeIf { SystemClock.elapsedRealtime() < it.expiresAt }
    }

    private val screenOff =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                lockVault()
            }
        }
    private var pendingTimeout: LockTimeout? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false)
        enableEdgeToEdge()
        credentialTicket = vault.sessions.outstandingPrompt()
        authenticator = vault.createAuthenticator(this, credentials)
        ContextCompat.registerReceiver(
            this,
            screenOff,
            IntentFilter(Intent.ACTION_SCREEN_OFF),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        lifecycleScope.launch {
            vault.sessions.state.collect { state ->
                if (state.phase == AuthPhase.Unlocked && state.foreground) {
                    vault.securityPreferences.edit { putBoolean("setup", true) }
                    pendingTimeout?.let { vault.setTimeout(it) }
                    pendingTimeout = null
                } else if (
                    state.phase == AuthPhase.Locked || state.phase == AuthPhase.SetupRequired
                ) {
                    pendingTimeout = null
                }
            }
        }
        setContent { AuthGate(this, vault) }
    }

    fun refreshAuthenticationSupport() {
        vault.sessions.setupRequired(
            !authenticator.credentialAvailable && !authenticator.strongAvailable
        )
    }

    fun authenticate(credentialOnly: Boolean) {
        refreshAuthenticationSupport()
        if (vault.sessions.state.value.phase == AuthPhase.SetupRequired) return
        val ticket = vault.sessions.begin() ?: return
        authenticator.authenticate(ticket, credentialOnly)
        if (vault.sessions.outstandingPrompt() == ticket) credentialTicket = ticket
        handler.removeCallbacks(expire)
        handler.postDelayed(expire, 120_001)
        vault.scheduleExpiration(120_001)
    }

    fun cancelAuthentication() {
        pendingTimeout = null
        vault.sessions.lock("Authentication cancelled.")
        authenticator.cancel()
    }

    fun lockVault() {
        picking = null
        selection.value = null
        pendingTimeout = null
        vault.sessions.lock()
        authenticator.cancel()
    }

    fun changeTimeout(value: LockTimeout) {
        val changed =
            try {
                vault.setTimeout(value)
            } catch (_: AuthorizationExpired) {
                return
            }
        if (!changed) {
            pendingTimeout = value
            vault.sessions.lock("Authenticate again to change automatic locking.")
            authenticate(false)
        }
    }

    fun openSecuritySettings() {
        startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
    }

    override fun onResume() {
        super.onResume()
        val power = getSystemService(PowerManager::class.java)
        val keyguard = getSystemService(KeyguardManager::class.java)
        if (!power.isInteractive || keyguard.isKeyguardLocked) {
            vault.sessions.lock()
            vault.sessions.obscure()
        } else vault.foreground()
        refreshAuthenticationSupport()
        if (vault.sessions.state.value.phase == AuthPhase.Unlocked) {
            pendingTimeout?.let { vault.setTimeout(it) }
            pendingTimeout = null
        }
        vault.onAuthenticationHostReady(this)
    }

    @androidx.annotation.RequiresApi(29)
    override fun onTopResumedActivityChanged(isTopResumedActivity: Boolean) {
        super.onTopResumedActivityChanged(isTopResumedActivity)
        topResumed = isTopResumedActivity
        if (!::authenticator.isInitialized) return
        if (!isTopResumedActivity) {
            vault.capturePrivateUiState()
            vault.sessions.obscure()
            PdfMemoryPressure.clear()
            handler.post { if (!topResumed && !isChangingConfigurations) vault.background() }
        } else if (
            lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED) &&
                getSystemService(PowerManager::class.java).isInteractive &&
                !getSystemService(KeyguardManager::class.java).isKeyguardLocked
        ) {
            vault.foreground()
            refreshAuthenticationSupport()
            vault.onAuthenticationHostReady(this)
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (::authenticator.isInitialized && !isChangingConfigurations) {
            vault.capturePrivateUiState()
            vault.background()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (
            hasFocus &&
                ::authenticator.isInitialized &&
                lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED) &&
                getSystemService(PowerManager::class.java).isInteractive &&
                !getSystemService(KeyguardManager::class.java).isKeyguardLocked
        ) {
            vault.foreground()
            refreshAuthenticationSupport()
        }
    }

    override fun onPause() {
        vault.capturePrivateUiState()
        vault.sessions.obscure()
        PdfMemoryPressure.clear()
        super.onPause()
    }

    override fun onStop() {
        if (!isChangingConfigurations) {
            vault.background()
            handler.removeCallbacks(expire)
            handler.postDelayed(
                expire,
                if (vault.sessions.activeRequest() != null) 120_001
                else vault.sessions.timeout.millis + 1,
            )
        }
        super.onStop()
    }

    override fun onDestroy() {
        handler.removeCallbacks(expire)
        unregisterReceiver(screenOff)
        super.onDestroy()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (
            event.flags and
                (MotionEvent.FLAG_WINDOW_IS_OBSCURED or
                    MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED) != 0
        )
            return false
        return super.dispatchTouchEvent(event)
    }
}

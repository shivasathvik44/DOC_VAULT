package com.vault.core.auth

import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import androidx.activity.result.ActivityResultLauncher
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.*
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

interface DeviceAuthenticator {
    val strongAvailable: Boolean
    val credentialAvailable: Boolean

    fun authenticate(request: Long, credentialOnly: Boolean)

    fun cancel()
}

/** Android owns all credential input and verification. No CryptoObject/key-policy migration. */
class AndroidAuthenticator(
    private val activity: FragmentActivity,
    private val coordinator: SessionCoordinator,
    private val credentialLauncher: ActivityResultLauncher<Intent>,
) : DeviceAuthenticator {
    private val keyguard = activity.getSystemService(KeyguardManager::class.java)
    override val credentialAvailable
        get() = keyguard.isDeviceSecure

    override val strongAvailable
        get() =
            BiometricManager.from(activity).canAuthenticate(BIOMETRIC_STRONG) ==
                BiometricManager.BIOMETRIC_SUCCESS

    private var prompt: BiometricPrompt? = coordinator.outstandingPrompt()?.let { makePrompt(it) }

    private fun makePrompt(request: Long) =
        BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(
                    result: BiometricPrompt.AuthenticationResult
                ) {
                    coordinator.finishPrompt(request)
                    coordinator.complete(request, true)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    coordinator.finishPrompt(request)
                    coordinator.complete(
                        request,
                        false,
                        when (errorCode) {
                            BiometricPrompt.ERROR_LOCKOUT,
                            BiometricPrompt.ERROR_LOCKOUT_PERMANENT ->
                                "Biometrics are locked. Use your device screen lock."
                            BiometricPrompt.ERROR_SECURITY_UPDATE_REQUIRED ->
                                "Android requires a security update. Use your device screen lock."
                            BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                            BiometricPrompt.ERROR_USER_CANCELED,
                            BiometricPrompt.ERROR_CANCELED -> "Authentication cancelled."
                            else -> "Authentication is unavailable. Try your device screen lock."
                        },
                    )
                }
            },
        )

    override fun authenticate(request: Long, credentialOnly: Boolean) {
        if (!coordinator.reservePrompt(request)) {
            coordinator.complete(
                request,
                false,
                "The previous Android prompt is still closing. Try again.",
            )
            return
        }
        try {
            if (Build.VERSION.SDK_INT < 30 && (credentialOnly || !strongAvailable)) {
                @Suppress("DEPRECATION")
                val intent =
                    if (credentialAvailable)
                        keyguard.createConfirmDeviceCredentialIntent(
                            "Unlock Vault",
                            "Confirm your Android screen lock",
                        )
                    else null
                if (intent == null) {
                    coordinator.finishPrompt(request)
                    coordinator.complete(
                        request,
                        false,
                        "Configure a secure Android screen lock first.",
                    )
                } else credentialLauncher.launch(intent)
                return
            }
            val allowed =
                if (Build.VERSION.SDK_INT >= 30) {
                    if (credentialOnly || !strongAvailable) DEVICE_CREDENTIAL
                    else BIOMETRIC_STRONG or DEVICE_CREDENTIAL
                } else BIOMETRIC_STRONG
            val builder =
                BiometricPrompt.PromptInfo.Builder()
                    .setTitle("Unlock Vault")
                    .setSubtitle("Access your on-device documents")
                    .setAllowedAuthenticators(allowed)
            if (allowed and DEVICE_CREDENTIAL == 0) builder.setNegativeButtonText("Cancel")
            prompt = makePrompt(request)
            prompt!!.authenticate(builder.build())
        } catch (_: Exception) {
            coordinator.finishPrompt(request)
            coordinator.complete(
                request,
                false,
                "Android authentication could not start. Try again.",
            )
        }
    }

    override fun cancel() {
        prompt?.cancelAuthentication()
    }
}

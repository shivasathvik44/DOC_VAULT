package com.vault.core.auth

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.lifecycle.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.vault.MainActivity
import com.vault.VaultApplication
import com.vault.core.designsystem.components.*
import com.vault.core.designsystem.theme.VaultTheme
import com.vault.core.model.AppPreferences
import com.vault.core.model.ThemePreference
import com.vault.core.navigation.VaultApp
import com.vault.core.navigation.VaultViewModel

val LocalSecurityHost = staticCompositionLocalOf<MainActivity?> { null }

@Composable
fun AuthGate(host: MainActivity, app: VaultApplication) {
    val auth by app.sessions.state.collectAsStateWithLifecycle()
    val hint =
        runCatching {
                ThemePreference.valueOf(app.securityPreferences.getString("theme", "System")!!)
            }
            .getOrDefault(ThemePreference.System)
    // Deliberately no AnimatedContent around the security boundary: outgoing private UI is removed.
    if (auth.phase == AuthPhase.Unlocked && auth.foreground) {
        key(auth.generation) {
            val owner = runCatching { app.privateUi() }.getOrNull()
            if (owner != null) {
                val registry = remember { SaveableStateRegistry(owner.saved) { true } }
                DisposableEffect(owner, registry) {
                    owner.registry = registry
                    onDispose { if (owner.registry === registry) owner.registry = null }
                }
                CompositionLocalProvider(
                    LocalViewModelStoreOwner provides owner,
                    LocalSaveableStateRegistry provides registry,
                    LocalSecurityHost provides host,
                ) {
                    val model = remember {
                        ViewModelProvider(
                            owner,
                            object : ViewModelProvider.Factory {
                                @Suppress("UNCHECKED_CAST")
                                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                                    VaultViewModel(application = app) as T
                            },
                        )[VaultViewModel::class.java]
                    }
                    SideEffect { owner.rootModel = model }
                    VaultApp(model, initialTheme = hint)
                }
            }
        }
    } else
        VaultTheme(AppPreferences(theme = hint)) {
            val dark = com.vault.core.designsystem.theme.LocalVaultDark.current
            val view = androidx.compose.ui.platform.LocalView.current
            SideEffect {
                val bars = androidx.core.view.WindowCompat.getInsetsController(host.window, view)
                bars.isAppearanceLightStatusBars = !dark
                bars.isAppearanceLightNavigationBars = !dark
            }
            VaultLockScreen(
                phase = auth.phase,
                message = auth.message,
                firstLaunch = !app.securityPreferences.getBoolean("setup", false),
                credentialAvailable = host.authenticator.credentialAvailable,
                onUnlock = { host.authenticate(false) },
                onCredential = { host.authenticate(true) },
                onCancel = { host.cancelAuthentication() },
                onSetup = { host.openSecuritySettings() },
                onRefresh = { host.refreshAuthenticationSupport() },
            )
        }
}

/** Dialog windows dispatch separately from Activity; protect their Compose view as well. */
@Composable
fun ProtectDialogTouches() {
    val view = androidx.compose.ui.platform.LocalView.current
    DisposableEffect(view) {
        val previous = view.filterTouchesWhenObscured
        view.filterTouchesWhenObscured = true
        onDispose { view.filterTouchesWhenObscured = previous }
    }
}

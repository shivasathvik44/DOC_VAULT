package com.vault.core.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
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
                    VaultApp(model)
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
            Surface(
                Modifier.fillMaxSize().testTag("auth-gate"),
                color = MaterialTheme.colorScheme.background,
            ) {
                Column(
                    Modifier.fillMaxSize()
                        .safeDrawingPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(28.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Vault.", style = MaterialTheme.typography.displaySmall)
                        Text(
                            "On device",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(Modifier.height(70.dp))
                    VaultSymbol(
                        Symbol.Shield,
                        Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    val setup = auth.phase == AuthPhase.SetupRequired
                    Text(
                        if (setup) "A secure start" else "Your vault is locked",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        if (setup)
                            "Configure your Android screen lock, then authenticate to open Vault."
                        else if (!app.securityPreferences.getBoolean("setup", false))
                            "Welcome to Vault. Use Android authentication to access your personal documents."
                        else "Use Android authentication to access your personal documents.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "Your documents stay on this device. Keep your originals: portable recovery is not available.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    auth.message?.let {
                        Text(
                            it,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    if (auth.phase == AuthPhase.Authenticating) {
                        Text(
                            "Waiting for Android authentication…",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        OutlinedButton(
                            { host.cancelAuthentication() },
                            Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Text("Cancel")
                        }
                    } else {
                        Button(
                            {
                                if (setup) host.openSecuritySettings() else host.authenticate(false)
                            },
                            Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        ) {
                            Text(if (setup) "Open Android security settings" else "Unlock Vault")
                        }
                        if (!setup && host.authenticator.credentialAvailable)
                            OutlinedButton(
                                { host.authenticate(true) },
                                Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) {
                                Text("Use device screen lock")
                            }
                        if (setup)
                            TextButton({ host.refreshAuthenticationSupport() }) {
                                Text("Check again")
                            }
                    }
                    Text(
                        "Application authentication protects access in Vault. Existing encryption keys do not require user authentication. Use synthetic PDFs during development.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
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

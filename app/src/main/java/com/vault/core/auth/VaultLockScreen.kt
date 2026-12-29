package com.vault.core.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.vault.core.designsystem.components.*

/** Rendering only; the process authority and structural gate remain in AuthGate. */
@Composable
fun VaultLockScreen(
    phase: AuthPhase,
    message: String?,
    firstLaunch: Boolean,
    credentialAvailable: Boolean,
    onUnlock: () -> Unit,
    onCredential: () -> Unit,
    onCancel: () -> Unit,
    onSetup: () -> Unit,
    onRefresh: () -> Unit,
) {
    Surface(
        Modifier.fillMaxSize().testTag("auth-gate"),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            Modifier.fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(com.vault.core.designsystem.tokens.VaultSpacing.screen),
            verticalArrangement = Arrangement.spacedBy(16.dp),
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
            Spacer(Modifier.height(44.dp))
            VaultSymbol(
                Symbol.Shield,
                Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            val setup = phase == AuthPhase.SetupRequired
            Text(
                if (setup) "A secure start" else "Your vault is locked",
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                if (setup) "Configure your Android screen lock, then authenticate to open Vault."
                else if (firstLaunch)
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
            message?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (phase == AuthPhase.Authenticating) {
                Text(
                    "Waiting for Android authentication…",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedButton(onCancel, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("Cancel")
                }
            } else {
                Button(
                    { if (setup) onSetup() else onUnlock() },
                    Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Text(if (setup) "Open Android security settings" else "Unlock Vault")
                }
                if (!setup && credentialAvailable)
                    OutlinedButton(onCredential, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text("Use device screen lock")
                    }
                if (setup) TextButton(onRefresh) { Text("Check again") }
            }
            Text(
                "Application authentication protects access in Vault. Existing encryption keys do not require user authentication. Use synthetic PDFs during development.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

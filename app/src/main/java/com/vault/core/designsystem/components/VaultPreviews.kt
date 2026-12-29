package com.vault.core.designsystem.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.vault.core.designsystem.theme.VaultTheme
import com.vault.core.model.*
import com.vault.data.mock.SampleData
import com.vault.feature.library.LibraryScreen
import com.vault.feature.settings.SettingsScreen
import com.vault.feature.wallet.WalletScreen

@Preview(name = "Wallet • Light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun WalletLightPreview() = WalletPreview(ThemePreference.Light)

@Preview(name = "Wallet • Dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun WalletDarkPreview() = WalletPreview(ThemePreference.Dark)

@Preview(
    name = "Wallet • Large text",
    showBackground = true,
    widthDp = 320,
    heightDp = 740,
    fontScale = 1.6f,
)
@Composable
private fun WalletLargeTextPreview() = WalletPreview(ThemePreference.Light)

@Composable
private fun WalletPreview(theme: ThemePreference) {
    VaultTheme(AppPreferences(theme = theme)) {
        FloatingNavigationHost(
            selected = "wallet",
            showNavigation = true,
            showAdd = true,
            quickActionsOpen = false,
            onNavigate = {},
            onAdd = {},
            snackbarHost = {},
        ) { padding ->
            WalletScreen(SampleData.snapshot().warmIndex(), padding, {}, {}, {}, {}, { _, _ -> })
        }
    }
}

@Preview(name = "Library • Dark", widthDp = 393, heightDp = 852)
@Preview(name = "Library • Tablet", widthDp = 800, heightDp = 1000)
@Composable
private fun LibraryPreview() {
    VaultTheme(AppPreferences(theme = ThemePreference.Dark)) {
        Surface {
            LibraryScreen(
                SampleData.snapshot().warmIndex(),
                null,
                PaddingValues(18.dp),
                {},
                {},
                {},
                {},
                {},
                {},
            )
        }
    }
}

@Preview(name = "Nested collection • Light", widthDp = 393, heightDp = 852)
@Composable
private fun NestedPreview() {
    VaultTheme(AppPreferences(theme = ThemePreference.Light)) {
        Surface {
            LibraryScreen(
                SampleData.snapshot().warmIndex(),
                "btech",
                PaddingValues(18.dp),
                {},
                {},
                {},
                {},
                {},
                {},
            )
        }
    }
}

@Preview(name = "Settings • Light", widthDp = 393, heightDp = 1000)
@Composable
private fun SettingsPreview() {
    VaultTheme(AppPreferences(theme = ThemePreference.Light)) {
        Surface {
            SettingsScreen(SampleData.snapshot().warmIndex(), PaddingValues(18.dp), {}, {}, {})
        }
    }
}

@Preview(name = "Expanded document card", widthDp = 393)
@Composable
private fun ExpandedCardPreview() {
    VaultTheme(AppPreferences(theme = ThemePreference.Dark)) {
        Surface {
            WalletDocumentCard(
                SampleData.snapshot().documents.first(),
                "Identity",
                true,
                {},
                {},
                {},
                Modifier.padding(20.dp),
            )
        }
    }
}

@Preview(name = "Floating navigation", widthDp = 360)
@Composable
private fun NavigationPreview() {
    VaultTheme(AppPreferences(theme = ThemePreference.Light)) {
        Surface {
            Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FloatingNavigationIsland("wallet", {}, Modifier.weight(1f))
                FloatingAddButton(false, {})
            }
        }
    }
}

@Preview(name = "Wallet skeleton", widthDp = 390, heightDp = 844)
@Composable
private fun WalletSkeletonPreview() {
    VaultTheme(AppPreferences(theme = ThemePreference.Light)) {
        Surface { WalletSkeleton(PaddingValues(18.dp)) }
    }
}

@Preview(name = "Compact header", widthDp = 390)
@Composable
private fun CompactHeaderPreview() {
    VaultTheme(AppPreferences(theme = ThemePreference.Light)) {
        Surface { VaultHeader(Modifier.padding(20.dp), onSearchExpanded = {}) }
    }
}

@Preview(name = "Lock screen • Dark", widthDp = 390, heightDp = 844)
@Composable
private fun LockScreenPreview() {
    VaultTheme(AppPreferences(theme = ThemePreference.Dark)) {
        com.vault.core.auth.VaultLockScreen(
            com.vault.core.auth.AuthPhase.Locked,
            null,
            false,
            true,
            {},
            {},
            {},
            {},
            {},
        )
    }
}

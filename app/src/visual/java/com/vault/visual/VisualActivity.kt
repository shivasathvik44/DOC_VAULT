package com.vault.visual

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.Density
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.vault.core.auth.AuthPhase
import com.vault.core.auth.VaultLockScreen
import com.vault.core.designsystem.components.*
import com.vault.core.designsystem.theme.VaultTheme
import com.vault.core.model.*
import com.vault.core.navigation.VaultApp
import com.vault.core.navigation.VaultViewModel
import com.vault.data.mock.InMemoryVaultRepository
import com.vault.data.mock.SampleData

/** No VaultApplication, Room, keys, URI imports or real-data repository is instantiated. */
class VisualApplication : Application()

/** Capture-only application, built as com.vault.visual. Never included in either normal APK. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
class VisualActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val theme =
            if (intent.getBooleanExtra("dark", false)) ThemePreference.Dark
            else ThemePreference.Light
        androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = theme != ThemePreference.Dark
            isAppearanceLightNavigationBars = theme != ThemePreference.Dark
        }
        val base = SampleData.snapshot()
        val recentIds = listOf("pan", "inter-marks", "voter")
        val fixture =
            base.copy(
                collections =
                    base.collections.map {
                        if (it.id == "travel") it.copy(color = CardColor.Rose) else it
                    },
                documents =
                    base.documents.map { doc ->
                        when {
                            doc.id == "itinerary" ->
                                doc.copy(title = "Passport", cardColor = CardColor.Rose)
                            doc.id in recentIds ->
                                doc.copy(
                                    createdAt =
                                        1_900_000_000_000L - recentIds.indexOf(doc.id) * 60_000L
                                )
                            else -> doc
                        }
                    },
                preferences =
                    base.preferences.copy(theme = theme, animation = AnimationPreference.System),
            )
        val repo = InMemoryVaultRepository(fixture)
        val model =
            ViewModelProvider(
                this,
                object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                        VaultViewModel(repo) as T
                },
            )[VaultViewModel::class.java]
        val scene = intent.getStringExtra("scene") ?: "app"
        val fontScale = intent.getFloatExtra("fontScale", 1f)
        setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                Box(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }) {
                    if (scene == "app") VaultApp(model)
                    else
                        VaultTheme(fixture.preferences) {
                            Surface(
                                Modifier.fillMaxSize(),
                                color = MaterialTheme.colorScheme.background,
                            ) {
                                when (scene) {
                                    "lock" ->
                                        VaultLockScreen(
                                            AuthPhase.Locked,
                                            null,
                                            false,
                                            true,
                                            {},
                                            {},
                                            {},
                                            {},
                                            {},
                                        )
                                    "wallet-skeleton" -> WalletSkeleton()
                                    "library-skeleton" -> LibrarySkeleton()
                                    "settings-skeleton" -> SettingsSkeleton()
                                    "skeleton-transition" -> {
                                        var loading by remember { mutableStateOf(true) }
                                        Box(
                                            Modifier.fillMaxSize()
                                                .then(
                                                    androidx.compose.ui.Modifier.clickable {
                                                        loading = false
                                                    }
                                                )
                                        ) {
                                            ContentRevealTransition(
                                                loading,
                                                antiFlickerMs = 0L,
                                                skeleton = { WalletSkeleton() },
                                            ) {
                                                com.vault.feature.wallet.WalletScreen(
                                                    fixture,
                                                    PaddingValues(
                                                        com.vault.core.designsystem.tokens
                                                            .VaultSpacing
                                                            .screen
                                                    ),
                                                    {},
                                                    {},
                                                    {},
                                                    {},
                                                    { _, _ -> },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                }
            }
        }
    }
}

package com.vault.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vault.core.auth.*
import com.vault.core.common.formatBytes
import com.vault.core.designsystem.components.*
import com.vault.core.designsystem.theme.LocalVaultDark
import com.vault.core.designsystem.tokens.VaultRadius
import com.vault.core.designsystem.tokens.VaultShadowTokens
import com.vault.core.designsystem.tokens.VaultSize
import com.vault.core.model.*

private data class SettingsRowData(
    val key: String,
    val title: String,
    val detail: String,
    val symbol: Symbol? = null,
    val planned: Boolean = false,
    val onClick: (() -> Unit)? = null,
)

@Composable
fun SettingsScreen(
    snapshot: VaultSnapshot,
    padding: PaddingValues,
    onPreferences: (AppPreferences) -> Unit,
    onManage: () -> Unit,
    onPrivacy: () -> Unit,
) {
    val host = LocalSecurityHost.current
    var timeoutDialog by remember { mutableStateOf(false) }
    val timeout = host?.vault?.sessions?.timeout ?: LockTimeout.Immediately
    if (timeoutDialog && host != null)
        AlertDialog(
            onDismissRequest = { timeoutDialog = false },
            title = { Text("Lock after leaving Vault") },
            text = {
                ProtectDialogTouches()
                Column {
                    LockTimeout.entries.forEach { option ->
                        TextButton(
                            {
                                timeoutDialog = false
                                host.changeTimeout(option)
                            },
                            Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Text(option.label)
                        }
                    }
                    Text(
                        "Screen-off and manual lock always lock immediately. Changing this preference requires recent Android authentication.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = { TextButton({ timeoutDialog = false }) { Text("Cancel") } },
        )
    val prefs = snapshot.preferences
    val pinnedCount = snapshot.pinned().size
    val storageSummary =
        remember(snapshot.storage) {
            listOf(
                formatBytes(snapshot.storage.originalBytes),
                formatBytes(snapshot.storage.encryptedBytes),
                formatBytes(snapshot.storage.databaseBytes),
                formatBytes(snapshot.storage.availableBytes),
            )
        }

    val viewerRows = remember {
        listOf(
            SettingsRowData(
                "viewer-default",
                "Default view",
                "Fit to width · page position remembered",
                Symbol.Document,
            ),
            SettingsRowData(
                "viewer-preview",
                "Private card previews",
                "Off by default · enable per document in viewer Tools",
                Symbol.Expand,
            ),
            SettingsRowData(
                "viewer-secure",
                "Viewer screenshot protection",
                "Enabled before document pixels appear",
                Symbol.Shield,
            ),
            SettingsRowData(
                "viewer-bg",
                "Background privacy",
                "Pages hidden and reading access released",
                Symbol.Device,
            ),
        )
    }
    val securityRows =
        listOf(
            SettingsRowData(
                "sec-lock",
                "App lock",
                if (host == null) "Demonstration only" else "Required · Android authentication",
                Symbol.Shield,
            ),
            SettingsRowData(
                "sec-bio",
                "Strong biometrics",
                if (host?.authenticator?.strongAvailable == true) "Available"
                else "Not available or not enrolled · use device screen lock",
                Symbol.Identity,
            ),
            SettingsRowData(
                "sec-credential",
                "Device screen lock",
                if (host?.authenticator?.credentialAvailable == true)
                    "Available · verified by Android"
                else "Configure in Android security settings",
                Symbol.Device,
            ),
            SettingsRowData(
                "sec-auto",
                "Automatic lock",
                timeout.label,
                Symbol.Settings,
                onClick =
                    if (host == null) null
                    else {
                        { timeoutDialog = true }
                    },
            ),
            SettingsRowData(
                "sec-screen",
                "Screenshot protection",
                "Enabled across private screens · Android FLAG_SECURE",
                Symbol.Shield,
            ),
            SettingsRowData(
                "sec-recents",
                "Recent-app protection",
                "Secure window · explicit suppression on Android 13+",
                Symbol.Library,
            ),
            SettingsRowData(
                "sec-encryption",
                "Document encryption",
                "Encrypted at rest · existing data keys are not user-authentication-bound",
                Symbol.Shield,
            ),
            SettingsRowData(
                "sec-now",
                "Lock Vault now",
                "Revoke this session and close document access",
                Symbol.Shield,
                onClick = host?.let { { it.lockVault() } },
            ),
            SettingsRowData(
                "sec-info",
                "Security information",
                "Application access control, key policy and recovery limits",
                Symbol.Info,
                onClick = onPrivacy,
            ),
        )
    val storageRows =
        remember(
            snapshot.documents.size,
            snapshot.collections.size,
            pinnedCount,
            storageSummary,
            onManage,
        ) {
            listOf(
                SettingsRowData(
                    "st-docs",
                    "Documents",
                    "${snapshot.documents.size}",
                    Symbol.Document,
                ),
                SettingsRowData(
                    "st-cols",
                    "Collections",
                    "${snapshot.collections.size}",
                    Symbol.Folder,
                ),
                SettingsRowData("st-pinned", "Pinned documents", "$pinnedCount", Symbol.Pin),
                SettingsRowData("st-orig", "Original document bytes", storageSummary[0]),
                SettingsRowData("st-enc", "Encrypted storage usage", storageSummary[1]),
                SettingsRowData("st-db", "Database and sidecars", storageSummary[2]),
                SettingsRowData("st-avail", "Available device storage", storageSummary[3]),
                SettingsRowData(
                    "st-manage",
                    "Manage documents",
                    "Browse Library",
                    Symbol.Library,
                    onClick = onManage,
                ),
            )
        }
    val backupRows = remember {
        listOf(
            SettingsRowData(
                "bak-export",
                "Export encrypted backup",
                "Unavailable · planned for a later phase",
                Symbol.Document,
                planned = true,
            ),
            SettingsRowData(
                "bak-restore",
                "Restore from backup",
                "Unavailable · planned for a later phase",
                Symbol.Folder,
                planned = true,
            ),
        )
    }
    val aboutRows =
        remember(onPrivacy) {
            listOf(
                SettingsRowData("ab-ver", "Vault.", "0.4.0 · Development build", Symbol.Wallet),
                SettingsRowData(
                    "ab-offline",
                    "Offline by design",
                    "No account. No cloud. No tracking.",
                    Symbol.Device,
                ),
                SettingsRowData(
                    "ab-priv",
                    "Privacy information",
                    "What this prototype does",
                    Symbol.Info,
                    onClick = onPrivacy,
                ),
            )
        }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("settings-list"),
        contentPadding = padding,
        verticalArrangement = Arrangement.Top,
    ) {
        item("title") {
            Column(
                Modifier.padding(top = 4.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    "Make this space your own.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item("appearance-heading") { SettingsGroupHeader("Appearance") }
        item("appearance-theme") {
            GroupedSurfaceItem(position = GroupPosition.Top) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Text("Theme", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(10.dp))
                    ThemeSelector(prefs.theme, { onPreferences(prefs.copy(theme = it)) })
                }
            }
        }
        item("appearance-layout") {
            GroupedSurfaceItem(position = GroupPosition.Middle) {
                SettingsItem(
                    "Library layout",
                    if (prefs.libraryLayout == LibraryLayout.Grid) "Grid" else "List",
                    symbol =
                        if (prefs.libraryLayout == LibraryLayout.Grid) Symbol.Grid else Symbol.List,
                    onClick = {
                        onPreferences(
                            prefs.copy(
                                libraryLayout =
                                    if (prefs.libraryLayout == LibraryLayout.Grid)
                                        LibraryLayout.List
                                    else LibraryLayout.Grid
                            )
                        )
                    },
                )
            }
        }
        item("appearance-motion") {
            GroupedSurfaceItem(position = GroupPosition.Bottom) {
                SettingsItem(
                    "Animation",
                    if (prefs.animation == AnimationPreference.System) "Follow device settings"
                    else "Reduced motion",
                    symbol = Symbol.Settings,
                    onClick = {
                        onPreferences(
                            prefs.copy(
                                animation =
                                    if (prefs.animation == AnimationPreference.System)
                                        AnimationPreference.Reduced
                                    else AnimationPreference.System
                            )
                        )
                    },
                )
            }
        }

        settingsGroupSection("Document viewer", viewerRows)

        item("security-heading") { SettingsGroupHeader("Privacy & security") }
        item("security-intro") {
            GroupedSurfaceItem(position = GroupPosition.Top) {
                Text(
                    "Android authentication is required to access Vault. Locking revokes application access; existing encryption keys themselves are not authentication-bound. Use synthetic PDFs only.",
                    Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        itemsIndexed(securityRows, key = { _, row -> row.key }) { idx, row ->
            GroupedSurfaceItem(
                position =
                    if (idx == securityRows.lastIndex) GroupPosition.Bottom
                    else GroupPosition.Middle
            ) {
                SettingsItem(row.title, row.detail, row.planned, row.symbol, row.onClick)
            }
        }

        settingsGroupSection("Storage", storageRows)

        item("backup-heading") { SettingsGroupHeader("Backup & recovery") }
        item("backup-warning") {
            GroupedSurfaceItem(position = GroupPosition.Top) {
                Text(
                    "Keep your originals. Uninstalling, clearing app data, key loss or device loss can permanently destroy access. No portable backup exists.",
                    Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        itemsIndexed(backupRows, key = { _, row -> row.key }) { idx, row ->
            GroupedSurfaceItem(
                position =
                    if (idx == backupRows.lastIndex) GroupPosition.Bottom else GroupPosition.Middle
            ) {
                SettingsItem(row.title, row.detail, row.planned, row.symbol, row.onClick)
            }
        }

        settingsGroupSection("About", aboutRows)

        if (snapshot.recoveryNotices.isNotEmpty()) {
            item("recovery") {
                Column(
                    Modifier.padding(top = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SectionHeader("Storage attention")
                    snapshot.recoveryNotices.forEach {
                        Text(it, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        item("notice") { PrototypeNotice(Modifier.padding(top = 20.dp)) }
    }
}

private enum class GroupPosition {
    Single,
    Top,
    Middle,
    Bottom,
}

private fun LazyListScope.settingsGroupSection(title: String, rows: List<SettingsRowData>) {
    item("header-$title") { SettingsGroupHeader(title) }
    itemsIndexed(rows, key = { _, row -> row.key }) { idx, row ->
        val pos =
            when {
                rows.size == 1 -> GroupPosition.Single
                idx == 0 -> GroupPosition.Top
                idx == rows.lastIndex -> GroupPosition.Bottom
                else -> GroupPosition.Middle
            }
        GroupedSurfaceItem(position = pos) {
            SettingsItem(row.title, row.detail, row.planned, row.symbol, row.onClick)
        }
    }
}

@Composable
private fun SettingsGroupHeader(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 20.dp, bottom = 10.dp).semantics { heading() },
    )
}

@Composable
private fun GroupedSurfaceItem(position: GroupPosition, content: @Composable () -> Unit) {
    val dark = LocalVaultDark.current
    val r = VaultRadius.medium
    val shape =
        when (position) {
            GroupPosition.Single -> RoundedCornerShape(r)
            GroupPosition.Top -> RoundedCornerShape(topStart = r, topEnd = r)
            GroupPosition.Middle -> RoundedCornerShape(0.dp)
            GroupPosition.Bottom -> RoundedCornerShape(bottomStart = r, bottomEnd = r)
        }
    val borderColor =
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (dark) 0.48f else 0.36f)
    Column(
        Modifier.fillMaxWidth()
            .then(
                if (position == GroupPosition.Bottom || position == GroupPosition.Single)
                    Modifier.vaultLayeredShadow(
                        cornerRadius = r,
                        ambientSpread = 7.dp,
                        ambientOffsetY = 2.dp,
                        ambientAlpha =
                            if (dark) VaultShadowTokens.darkAmbientAlpha * 0.45f
                            else VaultShadowTokens.lightAmbientAlpha * 0.65f,
                    )
                else Modifier
            )
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(BorderStroke(0.5.dp, borderColor), shape)
    ) {
        content()
        if (position == GroupPosition.Top || position == GroupPosition.Middle) {
            HorizontalDivider(
                Modifier.padding(horizontal = 16.dp),
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            )
        }
    }
}

@Composable
fun SettingsItem(
    title: String,
    detail: String,
    planned: Boolean = false,
    symbol: Symbol? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 58.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (symbol != null) {
            Box(
                Modifier.size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow),
                contentAlignment = Alignment.Center,
            ) {
                VaultSymbol(
                    symbol,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (onClick != null) {
            VaultSymbol(
                Symbol.Chevron,
                modifier = Modifier.size(15.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else if (planned) {
            Box(
                Modifier.clip(RoundedCornerShape(VaultRadius.pill))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    "SOON",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun ThemeSelector(
    selected: ThemePreference,
    onSelect: (ThemePreference) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ThemePreference.entries.forEach { theme ->
            val active = selected == theme
            Surface(
                Modifier.weight(1f)
                    .selectable(active, onClick = { onSelect(theme) }, role = Role.RadioButton),
                shape = RoundedCornerShape(14.dp),
                color =
                    if (active) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Box(
                    Modifier.heightIn(min = VaultSize.touch).padding(8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        theme.name,
                        style = MaterialTheme.typography.labelLarge,
                        color =
                            if (active) MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

package com.vault.core.designsystem.components

import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.ui.Modifier

/** Opt out of widget-level saved state as well as keeping the hoisted text in memory. */
@Composable
fun MemoryTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    singleLine: Boolean = true,
) {
    CompositionLocalProvider(LocalSaveableStateRegistry provides null) {
        OutlinedTextField(
            value,
            onValueChange,
            modifier = modifier,
            enabled = enabled,
            label = label,
            supportingText = supportingText,
            isError = isError,
            singleLine = singleLine,
            shape =
                androidx.compose.foundation.shape.RoundedCornerShape(
                    com.vault.core.designsystem.tokens.VaultRadius.search
                ),
        )
    }
}

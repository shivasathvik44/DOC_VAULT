package com.vault.core.designsystem.animation

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.vault.core.designsystem.theme.LocalReducedMotion
import com.vault.core.designsystem.tokens.VaultMotion

val LocalVaultSharedScope = staticCompositionLocalOf<SharedTransitionScope?> { null }
val LocalVaultAnimatedScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

/** Shared bounds are provided only by the host. Standalone previews need no animation host. */
@Composable
fun Modifier.vaultDocumentBounds(id: String?): Modifier {
    val shared = LocalVaultSharedScope.current
    val animated = LocalVaultAnimatedScope.current
    if (id == null || shared == null || animated == null || LocalReducedMotion.current) return this
    return with(shared) {
        this@vaultDocumentBounds.sharedBounds(
            sharedContentState = rememberSharedContentState("document-$id"),
            animatedVisibilityScope = animated,
            boundsTransform = { _, _ ->
                tween(VaultMotion.transition, easing = VaultMotion.easing)
            },
            enter = fadeIn(tween(VaultMotion.short)),
            exit = fadeOut(tween(VaultMotion.short)),
        )
    }
}

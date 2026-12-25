# Vault motion system

Vault Phase 3.1 centralizes UI and navigation motion tokens in [`VaultTokens.kt`](file:///home/capslock/DOC/app/src/main/java/com/vault/core/designsystem/tokens/VaultTokens.kt) (`VaultMotionTokens` and `VaultSkeletonTokens`). All animations are interruptible, hardware-layer friendly, and honor both the in-app Reduced motion setting (`LocalReducedMotion`) and Android's system `animator_duration_scale`.

## Centralized motion tokens

| Interaction | Token | Spec / Duration | Behavior |
| --- | --- | --- | --- |
| Tactile press (`VaultSurface`, cards, `+` FAB) | `press`, `pressScale`, `buttonPressScale` | `90 ms` tween (`0.985f` card / `0.93f` FAB) | Subtle compression without ripple wash |
| List / toggle micro-feedback | `itemFeedback` | `150 ms` | Settings chips and contextual selection tints |
| Skeleton reveal & fade | `skeletonReveal`, `skeletonRevealScale` | `180 ms` fade + `0.985f -> 1.00f` scale | Smooth replacement only after genuine load |
| Search focus transition | `searchFocus` | `200 ms` | Border tint & shadow spread on focus |
| Top-level destination change | `destination` / `destinationExit` | `200 ms` in / `110 ms` out (`0.985f -> 1.00f`) | Calm depth transition without horizontal carousel slide |
| Navigation active pill indicator | `indicatorSpring()` / `indicator` | `dampingRatio = 0.88f`, `stiffness = 430f` (~280 ms) | Single continuous pill traveling between measured tab bounds |
| Nested Collection push / pop | `destination` + `slideInHorizontally` | `200 ms` (`±width / 14`) | Subtle directional hierarchy cue |
| Wallet card expand / collapse | `cardExpand` (`320 ms`) / `cardCollapse` (`280 ms`), `cardSpring()` | `DampingRatioNoBouncy`, `StiffnessMediumLow` | Coordinated width widening, spacing separation & reveal |
| Bottom sheets & `+` icon rotation | `sheet` (`280 ms`), `quickSpring()` | `DampingRatioNoBouncy`, `StiffnessMedium` | Quick actions rotate `+` to `×` (`45°`) |
| Modal / shared document transition | `VaultMotion.transition` | `320 ms` / `DocumentTransition.kt` | Preserved shared-bounds viewer transition |

## Active navigation indicator (`FloatingNavigation.kt`)

- `FloatingNavigationIsland` measures each tab's `positionInParent().x` and `size.width` dynamically via `onGloballyPositioned` into mutable coordinate arrays rather than hardcoding 3 equal thirds.
- This adapts continuously to `320 dp` narrow widths, `520 dp` max nav tablets, RTL layouts, and `1.5x`+ accessibility font scales.
- A single `AnimatedNavigationIndicator` composable (`Animatable<Float>` for offset X and width) animates cleanly in coroutine `launch` blocks whenever `selectedIndex` or measured geometry changes. Rapid taps mid-flight cancel/redirect the active `Animatable` from its current pixel offset without spawning secondary pills or waiting for tab content.

## Wallet card stack & reorder physics (`WalletScreen.kt`, `DocumentComponents.kt`)

- **Resting vs expanded:** In standard stacked mode, rear cards subtly taper inward (`widthInset`) and overlap cleanly (`collapsedOverlap = 40.dp`), while `dimmed` siblings fade to `0.76f` alpha when another card expands (`0.98f–1.00f` without clipping shadows).
- **Auto-reveal on bottom card expand:** When expanding a card causes its action strip (`Open document` / `Collapse`) to extend beneath `FloatingNavigationHost` (`info.viewportEndOffset - info.afterContentPadding`), `WalletScreen` smoothly nudges the list by the exact overflow using `animateScrollBy` (or `scrollBy` under Reduced motion) so controls never lock behind the pill.
- **Drag reordering:** Long-press lifts the card (`zIndex = pinned.size + 2f`), increases blurred ambient shadow, tracks live pointer movement with optional edge auto-scroll, lets siblings reposition via `animateItem()`, and persists the reordered list once on drop (`onDragEnd`). Cancelled drags restore original order without DB writes.

## Contextual skeleton & reduced motion (`VaultSkeleton.kt`)

- `ContentRevealTransition` arms a `110 ms` anti-flicker timer (`VaultSkeletonTokens.antiFlickerDelayMs`): ready in-memory/Room destinations render immediately at `0 ms` with zero flash.
- Genuine asynchronous delays cross `110 ms` into matching geometry placeholders (`WalletSkeleton`, `LibrarySkeleton`, `SettingsSkeleton`, `DocumentPageSkeleton`) pulsing quietly (`0.48f–0.86f`, `950 ms` reverse tween), then settle immediately (`180 ms` scale `0.985f -> 1.0f` + fade) once ready—never holding an artificial minimum display time.
- Under `LocalReducedMotion.current` (in-app Reduced motion) or system `animator_duration_scale = 0`, durations clamp to `0 ms`, shared bounds/horizontal slides are disabled, skeleton pulse freezes at steady neutral `0.72f`, and indicator/card positions snap directly.

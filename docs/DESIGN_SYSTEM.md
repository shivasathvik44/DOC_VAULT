# Vault design system

Vault uses a quiet tactile hierarchy, minimal matte paper surfaces, original outline icons and a deep sage accent. Cards distinguish categories through muted colour and subtle tonal edge highlights without glossy effects, heavy borders or fake security claims.

## Semantic palette (`VaultTheme.kt`)

| Role | Dark | Light |
| --- | --- | --- |
| Background canvas (`background`) | `#111513` | `#F4F3EE` |
| Primary surface (`surface`) | `#1B211D` | `#FFFDF9` |
| Elevated surface (`surfaceContainerLowest`) | `#1E2521` | `#FFFFFF` |
| Surface container (`surfaceContainer`) | `#252D27` | `#ECECE6` |
| Low surface (`surfaceContainerLow`) | `#161B18` | `#F7F6F1` |
| High surface (`surfaceContainerHigh`) | `#2B342D` | `#E5E6DF` |
| Accent (`primary`) | `#B8D9C5` | `#355D4B` |
| Selected nav (`secondaryContainer`) | `#35483D` | `#DCE8DD` |
| Primary text (`onBackground` / `onSurface`) | `#F1F3EE` | `#202923` |
| Secondary text (`onSurfaceVariant`) | `#A5ADA6` | `#636B63` |
| Subtle outline (`outlineVariant`) | `#39423C` | `#E0E3DB` |
| Strong outline (`outline`) | `#49534C` | `#C7CCC3` |

Document cards support seven user-selectable muted palettes (`CardColor`):
- **Sage:** `#BFD6C9`
- **Sand:** `#E1D3B5`
- **Blue:** `#B9CCD9`
- **Rose:** `#DCC5CD`
- **Lavender:** `#CDC6DE`
- **Slate:** `#C4CDD0`
- **Terracotta:** `#DFC0B0`

`CardColor.palette(dark)` computes a soft matte surface (`top`, `bottom`, top-edge `highlight` at `0.56f` light / `0.24f` dark) and constant ink tokens (`CardInk = #202923`, `CardMutedInk = #CC202923`).

Computed WCAG contrast ratios for final token pairs:

| Pair | Ratio |
| --- | --- |
| Light primary text / background | 13.47:1 |
| Light secondary text / surface | 5.42:1 |
| Light accent / surface | 7.33:1 |
| Light selected nav text / container | 11.85:1 |
| Dark primary text / background | 16.48:1 |
| Dark secondary text / surface | 7.12:1 |
| Dark accent / surface | 10.74:1 |
| Dark selected nav text / container | 8.30:1 |
| `CardInk` across all 7 card swatches | 8.77:1–10.11:1 |

## Typography (`VaultTypography`)

Uses the platform sans-serif typeface (`FontFamily.SansSerif`) so OS accessibility scaling applies cleanly without external font dependencies.

| Role | Material token | Size / line height | Weight |
| --- | --- | --- | --- |
| Wordmark (`Vault.`) | `displaySmall` | 34sp / 40sp | Bold |
| Screen title | `headlineMedium` | 28sp / 34sp | Bold |
| Wallet card title | `titleLarge` | 22sp / 27sp | Medium |
| Section title | `titleMedium` | 19sp / 25sp | SemiBold |
| Collection / row title | `titleSmall` | 15sp / 21sp | Medium |
| Supporting copy | `bodyLarge` / `bodyMedium` | 16sp / 23sp; 14sp / 20sp | Normal |
| Secondary metadata | `bodySmall` | 13sp / 18sp | Normal |
| Button label | `labelLarge` | 14sp / 20sp | SemiBold |
| Category label | `labelSmall` | 12sp / 16sp | Medium |
| Navigation label | `labelMedium` | 11.5sp / 16sp | Medium |

## Tokens, depth and card layering (`VaultTokens.kt`, `VaultSurface.kt`)

- **Spacing & radii:** `VaultSpacing` (`2/4/8/12/16/24/32dp`, screen gutter `18dp`, section `20dp`); `VaultRadius` (`12dp` small, `18dp` search, `20dp` medium, `22dp` card, `26dp` sheet, `100dp` pill).
- **Stacked Wallet card depth (`VaultStackTokens`, `VaultShadowTokens`):**
  - Depth progression is capped at `maxDepthLevels = 4` levels from the visible foreground card, with horizontal insets stepping by `4.5.dp` (`3.5.dp` below `350.dp` width), keeping rear cards slightly narrower and centered beneath foreground cards.
  - Collapsed overlap is `40.dp` with a `124.dp` minimum card height and `84.dp` minimum exposed header strip (`exposedMinHeight`). Cards automatically unstack with `12.dp` spacing when drag-reordering or when `fontScale > 1.25f`.
  - **`vaultLayeredShadow`:** renders multi-band exponential-falloff rounded shadows (`5` contact bands, `6` ambient bands). Upward contact shadows (`hasCardBehind`) appear only on cards resting in front of another card; expanded cards elevate (`22.dp` blur) and dragged cards lift (`26.dp` blur) cleanly in z-order.
  - **`vaultTopEdgeHighlight`:** draws a hairline top/corner gradient stroke (`0.dp` bottom bleed) for subtle matte paper definition.

## Floating navigation and overlays (`FloatingNavigation.kt`)

- `FloatingNavigationHost` renders destination content edge-to-edge behind a floating control overlay (`WindowInsets.navigationBars.union(WindowInsets.displayCutout)`), preserving `WindowInsets.safeDrawing` inside scrollable content padding so lists/cards pass behind and scroll clear above the pill.
- When an expanded Wallet card overflows behind the floating overlay, `WalletScreen` smoothly reveals only the occluded overflow so `Collapse` and `Open document` stay unobstructed.
- **`FloatingNavigationIsland`:** `64.dp` minimum height pill (`5.dp` inner padding, `18.dp` horizontal margin / `12.dp` narrow, `14.dp` bottom margin), enclosing `Wallet`, `Library`, and `Settings` tabs and a single continuous measured `AnimatedNavigationIndicator` pill beneath them.
- **`FloatingAddButton`:** detached `58.dp` (`54.dp` narrow) circular primary accent button (`12.dp` / `8.dp` gap) that rotates `+` → `×` (`45°`) when the quick-action sheet is open; both floating controls hide on viewer, details and import routes.
- **`VaultSearchField`:** elevated `surfaceContainerLowest` pill-rounded search surface (`searchFocus` animated border and shadow blur), while status copy honestly reads `"On device"` without simulating biometric/app lock.

## Skeletons (`VaultSkeleton.kt`)

`VaultSkeletonBox`, `WalletSkeleton`, `LibrarySkeleton`, `SettingsSkeleton`, and `DocumentPageSkeleton` mirror destination geometry with quiet neutral pulse opacity (`0.48f–0.86f`) and appear through `ContentRevealTransition` only when loading exceeds `110ms`.

# Vault design system — Phase 5

The [supplied-video analysis](phase5-reference/ANALYSIS.md) establishes the proportions. Vault uses a continuous warm canvas, compact fixed header, original outline icons, muted document surfaces and a restrained sage accent. Native insets and accessible touch targets take precedence over the reference's presentation frame.

## Semantic palette

| Role | Dark | Light |
|---|---|---|
| Canvas | `#111513` | `#F5F5F0` |
| Surface | `#1B211D` | `#FCFCF8` |
| Elevated surface | `#1E2521` | `#FFFFFF` |
| Container | `#252D27` | `#EAECE5` |
| Low / high container | `#161B18` / `#2B342D` | `#F7F6F1` / `#E5E6DF` |
| Accent | `#B8D9C5` | `#355F4E` |
| Selected navigation | `#35483D` | `#D3E3D8` |
| Primary ink | `#F1F3EE` | `#202923` |
| Supporting ink | `#A5ADA6` | `#636B63` |
| Outline / subtle outline | `#49534C` / `#39423C` | `#C7CCC3` / `#E0E3DB` |

Seven persisted `CardColor` choices remain unchanged as identifiers: Sage `#BFD5CA`, Sand `#E0D6B8`, Blue `#B9CCD6`, Rose `#DCC5CD`, Lavender `#CDC6DE`, Slate `#C4CDD0`, Terracotta `#DFC0B0`. Palette mapping is softened without resetting document customization. Card ink stays `#202923` / `#CC202923`; dark mode uses muted light card surfaces with dark ink, tonal depth and restrained highlights.

## Typography

Platform sans-serif follows system font scaling; no font dependency or download.

| Role | Size / line height | Weight |
|---|---|---|
| Wordmark | 38sp / 44sp | Bold |
| Contextual screen heading | 24sp / 30sp | Bold |
| Document heading | 22sp / 27sp | Medium |
| Section heading | 19sp / 25sp | Semibold |
| Collection / row title | 15sp / 21sp | Medium |
| Body | 16sp / 23sp or 14sp / 20sp | Normal |
| Supporting metadata | 13sp / 18sp | Normal |
| Action / category / navigation | 16sp / 22sp; 12sp / 16sp; 11.5sp / 16sp | Semibold / medium / medium |

## Geometry and reusable components

`VaultTokens.kt` owns spacing, geometry, shadows and motion. Standard gutter 21dp; narrow gutter 14dp. Radii: 12dp small, 16dp inputs/recent rows, 18dp collection/settings surfaces, 24dp wallet cards, 26dp sheets, pill actions. Shared Material shapes also reach retained collection/import/rename/move/password dialogs; `MemoryTextField` keeps editor state out of saved-instance state.

`VaultHeader` is fixed above scroll content on Wallet, Library and Settings. Its 68dp minimum grows for larger text. Wallet and applicable collection screens have a 52dp circular search action expanding from the right to an editor. Contextual collection headers provide Back, a path and accessible actions; root Library retains counts, sorting and layout controls. Settings has no document-search action, matching its purpose and the reference's Settings state.

The query/editor are RAM-only. Close clears the query, dismisses the keyboard and restores the compact header. IME Back collapses while the editor retains focus; programmatic focus loss for menus/dialogs preserves the query. Independent browse/result list states and a captured browse anchor preserve underlying scroll position after native keyboard insets settle. Full session lock disposes the entire private composition and its search state.

Wallet depth has four capped levels, 5.5dp inset steps (3.5dp narrow), a 124dp collapsed minimum and 34dp overlap, exposing at least 90dp of each header. Expansion removes only the selected card's overlap. A constant collapsed minimum, without conditionally inserted spacers, prevents first-frame shrinking or collapse jumps. Stacked titles are single-line ellipsized; expanded and large-font separated cards allow additional lines. Unselected neighbors retain overlap and color. No translucent offscreen layer is applied around shortened lazy-item bounds, which would clip their lower curves/shadows. Large fonts (>1.25) and reorder mode separate cards. Current visible IDs determine depth; no fixed item-index offset is assumed.

Expanded cards show real PDF/sample status, page count and original size. Abstract covers remain default. Optional private first-page previews still use the existing authorized renderer and memory limits. Show document opens the existing viewer; Details opens the existing information route. No identifiers, OCR or Share action were added. Tap the card again to collapse; long press retains its contextual menu.

Recently added remains at most three actual unpinned documents, sorted by creation time. Rows have a 60dp minimum, compact colored tile, concise title/metadata and an accessible action target. Library grids use softly colored collection surfaces; list mode uses neutral rows. Grid counts use a compact single line and the duplicate Collections heading is removed. All categories, counts, arbitrary nesting and context actions remain repository-driven.

`VaultLockScreen` is a rendering-only extraction. `AuthGate` still makes the structural authorization decision and never crossfades outgoing private UI into the lock screen. The normal app retains FLAG_SECURE and session permits. Import, detail and viewer controls share shapes/type/color tokens; PDF pixels are not decorated or changed. Deferred backup controls were removed from primary Settings, while explicit data-loss information remains.

## Floating canvas and depth

The persistent overlay contains exactly Wallet, Library and Settings, with an independent right-hand add button on Wallet/Library. Island minimum 69dp, add 67dp (56dp narrow), gap 14dp (8dp narrow), margin 21dp (12dp narrow), bottom margin 14dp plus system insets. Each tab/action retains a minimum 48dp touch target. Content viewport reaches behind the controls; internal scroll padding makes the final item reachable. Header and body share one background; no full-width bottom panel exists.

`vaultLayeredShadow` retains bounded 5/6-band filled contact/ambient drawing, with reduced expanded shadow spread (16dp) and opacity. Thin top-edge highlights give definition. No bitmap blur, glass or cached document snapshots were introduced. The travelling indicator keeps Phase 4A's physical-coordinate/absolute-placement RTL correction.

## Verification and evidence

Important components/screens retain Compose previews, with new compact-header and lock-screen previews. Actual runtime tests, synthetic visual captures, contrast calculations, responsive cases and remaining deviations are recorded in [PHASE_5_REPORT.md](../PHASE_5_REPORT.md). Synthetic captures use a separate application ID/UID and in-memory sample repository; normal-app screenshot protection is never disabled.

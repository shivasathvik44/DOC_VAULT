# Vault. Phase 3.1 — version 0.3.1 (code 4)

Phase 3.1 refines Vault's visual craft, physical card depth, truly floating navigation architecture, continuous sliding selection highlight, skeleton loading system, and tab-switching responsiveness without modifying the Phase 2/3 Room v2 schema, Tink Streaming AEAD encryption format, Android Keystore keys, isolated native PDF rendering pipeline, or privacy guarantees.

This remains a development build for synthetic, replaceable documents; application authentication, biometric unlock, and portable backup remain deferred to Phase 4+.

## 1. Features implemented

- **Refined centralized design system ([VaultTokens.kt](file:///home/capslock/DOC/app/src/main/java/com/vault/core/designsystem/tokens/VaultTokens.kt), [VaultTheme.kt](file:///home/capslock/DOC/app/src/main/java/com/vault/core/designsystem/theme/VaultTheme.kt)):** Tuned light and dark palettes aligned with `Main@1x`, updated display/section/card typography, added muted `Terracotta` as a seventh document card palette, and consolidated stack, shadow, skeleton pulse, and motion tokens.
- **Realistic layered Wallet card stack ([WalletScreen.kt](file:///home/capslock/DOC/app/src/main/java/com/vault/feature/wallet/WalletScreen.kt), [DocumentComponents.kt](file:///home/capslock/DOC/app/src/main/java/com/vault/core/designsystem/components/DocumentComponents.kt), [VaultSurface.kt](file:///home/capslock/DOC/app/src/main/java/com/vault/core/designsystem/components/VaultSurface.kt)):** Added subtle progressive horizontal width tapering capped at 4 visible depth levels, overlapping readable header strips, `hasCardBehind`-scoped upward contact shadows plus downward ambient shadows via `vaultLayeredShadow`, subtle matte top-edge rim highlights (`vaultTopEdgeHighlight`), coherent z-order/hit-testing, soft dimming for non-selected siblings, smooth auto-reveal scroll when an expanded bottom card overflows behind the floating nav, and refined live drag reordering with accessible earlier/later controls.
- **Truly floating navigation & detached add button ([FloatingNavigation.kt](file:///home/capslock/DOC/app/src/main/java/com/vault/core/designsystem/components/FloatingNavigation.kt), [VaultApp.kt](file:///home/capslock/DOC/app/src/main/java/com/vault/core/navigation/VaultApp.kt)):** Removed the bottom opaque clearance bar so scrollable lists and grids render edge-to-edge behind the floating `FloatingNavigationIsland` and detached circular `FloatingAddButton` (`+` → `×` rotation). The floating bar anchors to `WindowInsets.navigationBars.union(WindowInsets.displayCutout)` so soft-keyboard IME entry never pushes navigation mid-screen over search results, and hides cleanly on viewer, detail, and import routes.
- **Continuous sliding navigation indicator ([FloatingNavigation.kt](file:///home/capslock/DOC/app/src/main/java/com/vault/core/designsystem/components/FloatingNavigation.kt)):** Replaced per-tab selection crossfades with a single `AnimatedNavigationIndicator` pill (`Animatable` offset and width driven by measured `onGloballyPositioned` bounds), starting motion on tap frame `0`, adapting cleanly to rapid interrupted taps, narrow `320dp` widths, tablets, RTL, large fonts, and Reduced motion.
- **Navigation performance & precomputed indexing ([Models.kt](file:///home/capslock/DOC/app/src/main/java/com/vault/core/model/Models.kt), [SettingsScreen.kt](file:///home/capslock/DOC/app/src/main/java/com/vault/feature/settings/SettingsScreen.kt), [VaultIcon.kt](file:///home/capslock/DOC/app/src/main/java/com/vault/core/designsystem/components/VaultIcon.kt)):** Introduced `VaultSnapshotIndex` warmed off the UI thread, lazy row composition in Settings, stabilized navigation/action callbacks, guarded keyboard/system-bar IPC, and pre-allocated icon strokes/paths.
- **Contextual skeleton system ([VaultSkeleton.kt](file:///home/capslock/DOC/app/src/main/java/com/vault/core/designsystem/components/VaultSkeleton.kt)):** Implemented `ContentRevealTransition` (110 ms anti-flicker delay, 180 ms scale `0.985f -> 1.00f` + fade reveal), `WalletSkeleton`, `LibrarySkeleton`, `SettingsSkeleton`, and neutral `DocumentPageSkeleton`. Cached or already-ready local destinations render immediately with zero skeleton flash.
- **Recently added & consistent refinement across all screens:** Added a 3-item unpinned `Recently added` section below the Wallet stack with `View all` (never auto-pinning imports or creating sample fiction in real mode), and updated Wallet header (`"On device"` phone pill), Search field focus elevation, Library grid/list, nested Collection breadcrumbs, Settings, Quick Actions, Import organization, and PDF Viewer controls.

## 2. Files created and modified

- **New main files:**
  - `app/src/main/java/com/vault/core/designsystem/components/VaultSurface.kt`
  - `app/src/main/java/com/vault/core/designsystem/components/VaultSkeleton.kt`
  - `docs/MOTION_SYSTEM.md`
  - `docs/UX_PERFORMANCE.md`
- **Modified main / resource / build files:**
  - `app/build.gradle.kts` (`versionCode = 4`, `versionName = "0.3.1"`)
  - `app/src/main/res/values/themes.xml`, `app/src/main/res/values-night/themes.xml`
  - `app/src/main/java/com/vault/core/model/Models.kt`
  - `app/src/main/java/com/vault/data/repository/PersistentVaultRepository.kt`
  - `app/src/main/java/com/vault/data/mock/InMemoryVaultRepository.kt`, `SampleData.kt`
  - `app/src/main/java/com/vault/core/designsystem/tokens/VaultTokens.kt`
  - `app/src/main/java/com/vault/core/designsystem/theme/VaultTheme.kt`
  - `app/src/main/java/com/vault/core/designsystem/components/FloatingNavigation.kt`
  - `app/src/main/java/com/vault/core/designsystem/components/DocumentComponents.kt`
  - `app/src/main/java/com/vault/core/designsystem/components/CommonComponents.kt`
  - `app/src/main/java/com/vault/core/designsystem/components/VaultIcon.kt`
  - `app/src/main/java/com/vault/core/designsystem/components/DocumentActionMenu.kt`
  - `app/src/main/java/com/vault/core/designsystem/components/DocumentPreview.kt`
  - `app/src/main/java/com/vault/core/designsystem/components/QuickActionSheet.kt`
  - `app/src/main/java/com/vault/core/designsystem/components/CategoryPicker.kt`
  - `app/src/main/java/com/vault/core/designsystem/components/VaultPreviews.kt`
  - `app/src/main/java/com/vault/core/navigation/VaultApp.kt`
  - `app/src/main/java/com/vault/feature/wallet/WalletScreen.kt`
  - `app/src/main/java/com/vault/feature/library/LibraryScreen.kt`
  - `app/src/main/java/com/vault/feature/settings/SettingsScreen.kt`
  - `app/src/main/java/com/vault/feature/collection/CollectionEditor.kt`
  - `app/src/main/java/com/vault/feature/adddocument/AddDocumentScreen.kt`, `DemoImportScreen.kt`
  - `app/src/main/java/com/vault/feature/document/DocumentDetailScreen.kt`, `DocumentViewerScreen.kt`
  - `app/src/main/java/com/vault/feature/document/viewer/PdfViewerScreen.kt`, `PrivateDocumentCover.kt`
- **New test & documentation files:**
  - `app/src/test/java/com/vault/ModelsIndexTest.kt`
  - `app/src/androidTest/java/com/vault/Phase31UiRefinementTest.kt`
  - `app/src/androidTest/java/com/vault/storage/Phase31UxPerformanceTest.kt`
  - Updated `README.md`, `docs/DESIGN_SYSTEM.md`, `PHASE_3_1_REPORT.md`

## 3. Design-system changes

Centralized all visual primitives in [VaultTokens.kt](file:///home/capslock/DOC/app/src/main/java/com/vault/core/designsystem/tokens/VaultTokens.kt) and [VaultTheme.kt](file:///home/capslock/DOC/app/src/main/java/com/vault/core/designsystem/theme/VaultTheme.kt):

- **Light palette:** Canvas `#F4F3EE`, Primary surface `#FFFDF9`, Elevated surface `#FFFFFF`, Container `#ECECE6`, Primary text `#202923`, Secondary text `#636B63`, Accent `#355D4B`, Selected nav surface `#DCE8DD`, Subtle outline `#E0E3DB`.
- **Dark palette:** Canvas `#111513`, Primary surface `#1B211D`, Elevated surface `#1E2521`, Container `#252D27`, Primary text `#F1F3EE`, Secondary text `#A5ADA6`, Accent `#B8D9C5`, Selected nav surface `#35483D`, Subtle outline `#39423C`.
- **Typography & swatches:** Platform `FontFamily.SansSerif` matching target reference proportions (`34sp` wordmark, `28sp` screen heading, `22sp` wallet card title, `19sp` section heading, `12sp` card category label, `11.5sp` nav label) and seven matte card colors (`Sage #BFD6C9`, `Sand #E1D3B5`, `Blue #B9CCD9`, `Rose #DCC5CD`, `Lavender #CDC6DE`, `Slate #C4CDD0`, `Terracotta #DFC0B0`) with `CardInk = #202923`. See [DESIGN_SYSTEM.md](file:///home/capslock/DOC/docs/DESIGN_SYSTEM.md).

## 4. Reference-image fidelity and deliberate deviations

Side-by-side comparison ([wallet-comparison.png](file:///home/capslock/DOC/docs/phase3-1-screenshots/wallet-comparison.png)) evaluates Phase 3 `0.3.0`, `Main@1x`, and Phase 3.1 `0.3.1` ([wallet-light.png](file:///home/capslock/DOC/docs/phase3-1-screenshots/wallet-light.png)) plus 25 additional screenshots in [docs/phase3-1-screenshots](file:///home/capslock/DOC/docs/phase3-1-screenshots) and 8 real-clock normal-animation motion filmstrips (`1.0` scales) in [docs/phase3-1-verification/filmstrips](file:///home/capslock/DOC/docs/phase3-1-verification/filmstrips).

- **Matched reference geometry & hierarchy:** Warm cream `#F4F3EE` canvas, compact `"Vault."` header + subtitle + status pill, elevated subtle-outline Search bar, 4-card layered physical stack with tapered rear card widths, upward contact shadows + downward ambient shadows, quiet single-pass cards without badge clutter, `"Recently added"` bounded section, floating white pill navigation bar with single green-tinted active capsule and detached dark sage `+` FAB.
- **Deliberate deviations:**
  1. **Truthful `"On device"` pill instead of biometric `"Locked"` claim:** Uses `Symbol.Device` and opens honest Phase 3 privacy copy without implying biometric/app lock before Phase 4.
  2. **Accessible card heights & system edge-to-edge clearance:** Slightly roomier exposed card strips (`84.dp` minimum) and unstacked `12.dp` spacing above `fontScale = 1.25f` so long document titles and accessibility scaling never clip.
  3. **Hardware-efficient native shadow fallbacks:** Uses filled multi-band rounded rects (`5`/`6` bands) and native Compose `.shadow` on floating controls rather than off-screen `RenderEffect` background blurs, avoiding extra GPU bitmap passes on API 26–37.
  4. **Functional Library & navigation affordances:** Retains `"View all"`, `"Edit order"`, and scrollable Settings/Library behind the floating overlay so real users and instrumentation can reach every destination reliably.

## 5. Layered card-stack, floating nav, and active indicator mechanics

- **Layered card stack (`VaultStackTokens`):** `frontStackIndex` tracks visible items dynamically for large collections, capping width inset progression at `maxDepthLevels = 4` (`4.5.dp` step / `3.5.dp` narrow below `350.dp`). `WalletDocumentCard` scopes upward contact shadows strictly to `hasCardBehind = !first`, keeping top card #0's top rim shadow-free cleanly against the header while creating crisp physical separation between overlapping cards below it.
- **Floating navigation (`FloatingNavigationHost`):** Uses root overlay `Box` with calculated bottom clearance in `contentPadding` instead of an opaque footer bar. When focused inside Search (`WindowInsets.ime` > `navigationBars`), the floating bar remains pinned behind the keyboard while `contentPadding` clears IME height. Quick actions dismiss cleanly via tracked `mainHandler.postDelayed(..., 64L)` cleanup before launching Android's `OpenDocument` activity picker.
- **Active indicator (`AnimatedNavigationIndicator`):** Measures tab X/width via `onGloballyPositioned` and drives two coordinated `Animatable<Float>` states (`indicatorSpring()` damping `0.88f`, stiffness `430f`). Verified interruptible across rapid 10-tap sequences in instrumentation tests and `motion-rapid-tab-switch.png`.

## 6. Navigation delay root cause, optimizations & benchmarks

Detailed analysis and full tables live in [UX_PERFORMANCE.md](file:///home/capslock/DOC/docs/UX_PERFORMANCE.md) and [MOTION_SYSTEM.md](file:///home/capslock/DOC/docs/MOTION_SYSTEM.md).

- **Established baseline root causes:** (1) `O(C²)` synchronous collection BFS, path formatting, and search filtering per composition; (2) monolithic eager `SettingsScreen` composition; (3) per-recomposition `SideEffect` system-bar binder IPC + unconditional `keyboard?.hide()` calls; (4) `VaultScaffold` `onSizeChanged` double measure pass + opaque barrier strip + `320 ms` tab fades; (5) per-frame `VaultSymbol` stroke/path allocations and heavy stroke shadows.
- **Key improvements:** Added precomputed `VaultSnapshotIndex` warmed off UI thread (`ModelsIndexTest` verified), migrated `SettingsScreen` to keyed `LazyColumn`, hoisted system-bar & IME-gated handlers, stabilized lambda callbacks, eliminated the scaffold double measure pass, pre-allocated symbol strokes, and kept `FloatingNavigationHost` continuously mounted with `200 ms / 110 ms` transitions.
- **Measured before-and-after results:**
  - `dumpsys gfxinfo` (API 35, normal animations `1.0`): Cold Settings → Wallet dropped `83.4 ms` max to p99 `32 ms` (Missed Vsync `0`); Warm Library → Settings p95 `32 ms` (Missed Vsync `0`); Warm Wallet → Library p99 `46 ms` (Missed Vsync `0`, vs baseline initial warm p99 `300 ms`); Rapid 10 switches improved p95 `48 ms -> 36 ms`, p99 `65 ms -> 48 ms`, Missed Vsync `1 -> 0` (Janky frames `2.91%`, `3/103`).
  - `VaultUxBenchmark` (`FrameMetrics` CPU measure+draw max `cpu_md_max_ms`): `1.56–13.28 ms` across tab switching and card expand/collapse on API 35 & API 37.
  - `Phase3LibraryScaleTest` (100 real pinned PDFs): `import_ms` improved `2,132 ms -> 1,733 ms` (API 35) / `1,415 ms` (API 37); programmatic 6-scroll batch took `617 ms` (API 35) / `284 ms` (API 37) reflecting layered card shadow draw work.
  - `Phase3PerformanceTest` (100 MiB PDF): auth/first-page/raster `437 / 1,356 / 121 ms` (API 35), main PSS reduced `185,054 -> 168,960 KiB`, 12 repeated sessions ended with fewer FDs (`134 -> 131` API 35; `141 -> 138` API 37).

## 7. Skeleton-loading behavior

`ContentRevealTransition` arms a `110 ms` threshold (`VaultSkeletonTokens.antiFlickerDelayMs`): already-ready Room/in-memory tabs and warm navigations render directly with `0 ms` wait and zero skeleton flash. Genuine slower preparations cross `110 ms` into `WalletSkeleton`, `LibrarySkeleton`, `SettingsSkeleton`, or neutral `DocumentPageSkeleton` (`0.48f–0.86f` pulse, static `0.72f` in Reduced motion), then reveal actual content immediately on readiness via `180 ms` scale (`0.985f -> 1.00f`) + fade without holding artificial minimum timers or showing unverified document pixels.

## 8. Accessibility review, preservation & security verification

- **Accessibility & large-font discoveries:** Running full API 37 verification under Android 17's default `font_scale = 1.5` exposed three real usability issues that were fixed and re-verified clean: (1) anchoring `FloatingNavigationHost` behind IME so large-text search results remain unobstructed; (2) adding `.verticalScroll(rememberScrollState())` and dismissing the keyboard when opening `DocumentActionMenu` / `QuickActionSheet`; (3) auto-revealing bottom expanded Wallet cards via `animateScrollBy(overflow)` cleanly above `FloatingNavigationHost`.
- **Contrast & targets:** All palette pairs achieve `5.42:1`–`16.48:1` WCAG ratios (`CardInk` `8.77:1–10.11:1`), `48dp` minimum touch targets (`VaultSize.touch`), spoken selection/state semantics, accessible reorder arrows alongside long-press drag, `320dp` narrow layout verification (`wallet-narrow-320dp.png`, `library-narrow-320dp.png`), and `1.6x` text separation tests.
- **Security & persistence preserved:** [apk-audit.txt](file:///home/capslock/DOC/docs/phase3-1-verification/apk-audit.txt) confirms `versionCode='4'`, `versionName='0.3.1'`, only `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (zero `INTERNET` or storage permissions), `allowBackup=false`, `isolatedProcess=true` / `exported=false` renderer service, zero PDF test assets inside either app APK, `debuggable` absent in `app-release-unsigned.apk`, and unchanged Room schema v2 (`SchemaReadinessTest`, `Phase3MigrationTest`, `Phase3AccessTest`, `EncryptedStorageTest`, `PdfViewerJourneyTest`, `RealPickerJourneyTest`).

## 9. Verification summary (after final code edit)

| Check | Result | Artifact |
| --- | --- | --- |
| Debug & release build (`--rerun-tasks --offline`) | **Passed** (`139` tasks executed) | [final-build.log](file:///home/capslock/DOC/docs/phase3-1-verification/final-build.log) |
| JVM unit tests (`:app:testDebugUnitTest`) | **26/26 passed** (`24` repo + `2` index), 0 skipped | [unit-tests-summary.txt](file:///home/capslock/DOC/docs/phase3-1-verification/unit-tests-summary.txt) |
| Lint (`:app:lintDebug` / `:app:lintRelease`) | **0 errors** (6 debug warnings / 5 release warnings: 5× Compose `ModifierParameter`, 1× `serialization-bom` `NewerVersionAvailable`) | [lint-debug.txt](file:///home/capslock/DOC/docs/phase3-1-verification/lint-debug.txt), [lint-release.txt](file:///home/capslock/DOC/docs/phase3-1-verification/lint-release.txt) |
| Normal-animation API 35 (`1.0` scales) | **11/11 passed** in `20.404 s` (`Phase31UiRefinementTest`, `Phase31UxPerformanceTest`, `WalletDragJourneyTest`) + 8 motion filmstrips | [api35-normal-animations.txt](file:///home/capslock/DOC/docs/phase3-1-verification/api35-normal-animations.txt) |
| API 35 full instrumentation (`sdk 35`, `4096 B`) | **70/70 passed**, 0 failures/errors/skips | [full-final-api35](file:///home/capslock/DOC/docs/phase3-1-verification/full-final-api35/summary.txt) |
| API 37 full instrumentation (`sdk 37`, `16384 B`, `font_scale=1.5`) | **70/70 passed**, 0 failures/errors/skips | [full-final-api37](file:///home/capslock/DOC/docs/phase3-1-verification/full-final-api37/summary.txt) |
| APK & manifest security audit | Verified debug (`15,925,215` bytes) & unsigned release (`11,197,650` bytes) | [apk-audit.txt](file:///home/capslock/DOC/docs/phase3-1-verification/apk-audit.txt) |

- **Known limitations:** API 26 runtime emulator/device unavailable locally (`minSdk = 26`); emulator frame/jank metrics reflect host-OpenGL/QEMU overhead rather than physical 120 Hz OEM hardware; five pre-existing/new `ModifierParameter` lint warnings (`CommonComponents.kt`, `VaultSkeleton.kt`) and one offline BOM advisory remain as non-error advisories.
- **Recommended Phase 4 integration points:** Wire genuine BiometricPrompt/device-credential & app lock gating cleanly above `SecureReadLease` revocation and background pause listeners (`PdfViewerScreen` / `VaultApplication`); update the `"On device"` header pill and planned Settings privacy rows to reflect actual lock/auto-lock policy without loosening `FLAG_SECURE`, recents suppression, or isolated PDF parsing.

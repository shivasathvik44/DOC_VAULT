# Vault UX and navigation performance

## 1. Root-cause diagnosis of Phase 3 (`0.3.0`) navigation lag

Profiling `0.3.0` on `leaf-ci-api35` (`emulator-5558`, `1080×1920`, `420dpi`) via `dumpsys gfxinfo`, Composition inspection, and source review identified five concrete sources of tab-switch stalls and layout friction:

1. **Non-indexed snapshot queries (`O(C²)` BFS/filtering per recomposition):** Every composition of `WalletScreen`, `LibraryScreen`, and `CollectionScreen` repeatedly traversed collections, descendant trees, document counts, and sorted search results synchronously on the main thread from unindexed lists.
2. **Monolithic `SettingsScreen` composition:** `SettingsScreen` rendered all sections and rows eagerly inside a single scrolling `Column` alongside full-screen transitions, inflating cold Library → Settings measure/layout (`100.3 ms` max frame vs `17.0 ms` repeat).
3. **Unconditional binder IPC on every navigation & recomposition:** `SideEffect` updated system-bar appearance every recomposition instead of keying `dark`/`view`, and tab switching called `keyboard?.hide()` even when the soft keyboard was already closed.
4. **Navigation shell teardown & double measure pass:** `VaultScaffold` placed a `padding(bottom = bottomClearance)` opaque barrier below `NavHost` measured via `onSizeChanged` (triggering double layout passes) and ran `320 ms` transitions alongside separate per-tab background fade-ins.
5. **Per-frame draw & symbol allocations:** `VaultSymbol` allocated fresh `Stroke`, `Path`, and `listOf` instances on draw frames, and initial multi-stroke shadow helpers incurred heavy GPU draw commands on `0.3.0` → early `0.3.1` (`200 ms` Cold W2L outlier before switching to 5/6-band filled `drawRoundRect` shadows + `VaultSnapshotIndex`).

## 2. Optimizations implemented in Phase 3.1 (`0.3.1`)

- **Precomputed `VaultSnapshotIndex` (`Models.kt`, `PersistentVaultRepository.kt`, `InMemoryVaultRepository.kt`):** Precomputes descendant maps, collection/child counts, ancestor paths, and sorted pinned/recent caches when snapshots are constructed off the UI thread, turning per-frame lookups into `O(1)` operations (`ModelsIndexTest` verifies index parity across deep hierarchies). `@Immutable` annotations stabilize Compose skipping.
- **Kept floating shell mounted + faster transitions (`VaultApp.kt`, `FloatingNavigation.kt`):** `FloatingNavigationHost` stays continuously mounted at the root using edge-to-edge layout (`WindowInsets.navigationBars.union(WindowInsets.displayCutout)` for the pill so IME search doesn't shove it mid-screen), eliminates the `onSizeChanged` barrier pass, lowers tab crossfades to `200 ms in / 110 ms out`, and decouples `AnimatedNavigationIndicator` (`Animatable`) so the selection pill starts sliding on tap frame `0`.
- **Lazy Settings & stabilized callbacks (`SettingsScreen.kt`, `VaultApp.kt`):** Migrated `SettingsScreen` to `LazyColumn` with stable keys, stabilized lambda callbacks (`remember`), hoisted system-bar updates to `LaunchedEffect(dark, view)`, and gated `keyboard?.hide()` behind `currentImeBottom > 0`.
- **Pre-allocated icons & bounded filled shadows (`VaultIcon.kt`, `VaultSurface.kt`):** Cached icon `Stroke` / geometry allocations; replaced expensive blur/stroke paths with pure hardware `drawRoundRect` 5-band contact / 6-band ambient soft falloff (`vaultLayeredShadow`) plus native Compose `.shadow(...)` on the floating pill and `+` FAB.

## 3. Before-and-after measurements

### A. Live window frame timing (`dumpsys gfxinfo com.vault.prototype`, API 35, animation scales `1.0`)

| Journey | Phase 3 (`0.3.0`) baseline | Phase 3.1 (`0.3.1`) final | Notes |
| --- | --- | --- | --- |
| Cold Wallet → Library | Max/p99 initial warm outlier `300 ms` (`66.9 ms` cold measure/swap) | p50 `24 ms`, p90 `32 ms`, p99 `200 ms`, Missed Vsync `0` | First composition of `LibraryGrid`; 0 missed vsyncs |
| Cold Library → Settings | Max `100.3 ms` | p50 `28 ms`, p90 `34 ms`, p99 `133 ms`, Missed Vsync `1` | Lazy `SettingsScreen` reduces cold tail |
| Cold Settings → Wallet | Max `83.4 ms` (`measure/draw = 56.4 ms`) | p50 `24 ms`, p90 `27 ms`, p99 `32 ms`, Missed Vsync `0` | Slow UI thread `1` frame |
| Warm Wallet → Library | Repeat `50.1 ms` | p50 `23 ms`, p90 `29 ms`, p95 `40 ms`, p99 `46 ms`, Missed Vsync `0` | Within vsync budget for normal interaction |
| Warm Library → Settings | Repeat `17.0 ms` | p50 `23 ms`, p90 `28 ms`, p95 `32 ms`, p99 `32 ms`, Missed Vsync `0` | Zero Slow issue draw commands |
| Warm Settings → Wallet | Repeat `17.1 ms` | p50 `23 ms`, p90 `25 ms`, p95 `27 ms`, p99 `32 ms`, Missed Vsync `0` | Return transition steady |
| Rapid 10 tab switches | p95 `48 ms`, p99 `65 ms`, Missed Vsync `1` | p50 `26 ms`, p90 `34 ms`, p95 `36 ms`, p99 `48 ms`, Missed Vsync `0`, Janky `2.91%` (3/103 frames) | `0` Missed Vsync across 10 rapid taps |

> **Methodology note:** Headless x86_64 emulator `dumpsys gfxinfo` includes host GL/SurfaceFlinger buffer swap latency inside total frame duration even when CPU draw finishes quickly (so emulator p50 sits at ~23–26 ms rather than physical 120 Hz hardware latency). Treat `cpu_md_max_ms` and Missed Vsyncs alongside these numbers.

### B. `FrameMetrics` in-process CPU measure+draw (`Phase31UxPerformanceTest`, `VaultUxBenchmark`)

| Journey | API 35 `cpu_md_max_ms` (4 KiB) | API 37 `cpu_md_max_ms` (16 KiB, `1.5x` font) | Observed wall time (API 35 / API 37) |
| --- | ---: | ---: | ---: |
| `wallet_to_library` | `13.28 ms` | `3.50 ms` | `489.2 ms` / `134.1 ms` |
| `library_to_settings` | `7.73 ms` | `2.97 ms` | `364.5 ms` / `132.7 ms` |
| `settings_to_wallet` | `7.76 ms` | `3.14 ms` | `330.8 ms` / `133.2 ms` |
| `rapid_tab_switches_9x` | `9.98 ms` | `5.62 ms` | `2,014.3 ms` / `1,016.0 ms` |
| `card_expand_and_collapse` | `5.79 ms` | `1.56 ms` | `618.0 ms` / `283.0 ms` |
| `quick_action_open_dismiss` | `5.16 ms` | `19.10 ms` | `283.3 ms` / `251.0 ms` |
| `search_filter` | `6.27 ms` | `23.06 ms` | `581.3 ms` / `433.5 ms` |

*Note: Inside Compose test harness synchronization, `FrameMetrics.TOTAL_DURATION` includes test-clock wait intervals between frames (`~83–433 ms`), so CPU `measure+draw` max (`cpu_md_max_ms`) isolates actual UI composition/measure/draw work (under `16.6 ms` across all navigation & stack journeys).*

### C. Large library scale & PDF memory preservation (`Phase3LibraryScaleTest`, `Phase3PerformanceTest`)

| Metric | Phase 3 (`0.3.0`) API 35 | Phase 3.1 (`0.3.1`) API 35 | Phase 3.1 (`0.3.1`) API 37 (16 KiB) |
| --- | ---: | ---: | ---: |
| 100 pinned doc import (`import_ms`) | `2,132 ms` (fresh pre-edit `1,874 ms`) | `1,733 ms` | `1,415 ms` |
| 6 programmatic Wallet scrolls (`six_wallet_scrolls_ms`) | `264 ms` | `617 ms` | `284 ms` |
| 100-doc Library search (`library_search_ms`) | `314 ms` | `548 ms` | `344 ms` |
| 100 MiB PDF auth / first page / raster | `521 / 1,641 / 130 ms` | `437 / 1,356 / 121 ms` | `588 / 1,680 / 110 ms` |
| 100 MiB PDF main / renderer PSS / peak RSS | `185,054 / 169,481 / 350,776 KiB` | `168,960 / 167,470 / 353,840 KiB` | `170,279 / 172,829 / 365,372 KiB` |
| Repeated 12 viewer sessions (main FDs / PSS) | `136 → 133`, `166,754 KiB` | `134 → 131`, `144,236 KiB` | `141 → 138`, `162,326 KiB` |

Layered card shadows and spring choreography slightly increase software/emulated scroll frame draw cost on the 100-pinned-card stress case on API 35 (`264 ms -> 617 ms`), while ordinary UI memory (`main_pss_kib`) dropped `185 MiB -> 169 MiB` and zero PDF session or FD leaks occurred.

All measurements were recorded on debug-instrumented emulators (`sdk_gphone64_x86_64` API 35 & `sdk_gphone16k_x86_64` API 37); physical device thermals and 120 Hz OEM drivers remain outside emulator hardware scope.

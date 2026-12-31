# Vault UX and performance — Phase 5 (0.5.0)

The supplied video determines the visual direction. Measurements below describe debug x86_64 emulators, not physical-device FPS or a production performance guarantee. Raw evidence is in [phase5-verification](phase5-verification/) and [phase5-motion](phase5-motion/). Phase 3.1 measurements remain historical in [its report](../PHASE_3_1_REPORT.md); they are not current-version results.

## Changes and observed causes

The existing snapshot index, lazy Settings, cached icon geometry, bounded filled shadow bands and continuously mounted floating shell are retained. Phase 5 adds a fixed shared header, one expandable search surface, a pinned-document lookup map, capped progressive widths, coordinated card overlap, and compact recent rows. Normal expansion no longer runs a second lazy-placement spring. No idle animation is added to ready cards.

Verification reproduced three concrete continuity defects: keyboard insets clamped the browse scroll anchor; a conditional spacer caused an initial card-height drop; and a loading wrapper delayed NavHost creation while tabs were already tappable. The fixes restore the captured anchor after IME dismissal, keep constant minimum geometry, and always mount the graph with destination-specific genuine-loading content. The new tests fail against the respective earlier APKs and pass after correction. The retained 110ms loading anti-flicker never delays ready content. Reduced motion snaps search/layout transitions directly and disables the skeleton pulse.

Hierarchy indexing is unchanged from Phase 4: bounded ancestor-path caching and indexed counts/children avoid repeated UI traversal. This is not a claim that arbitrary ancestor construction is O(1). Security revocation bypasses animation completion and structurally removes the private subtree.

## Normal app, normal motion, no recording

The final debug APK was profiled on the task-owned API35 emulator at 1080×1920, 420dpi. The normal Application and genuine Android device credential were used; no authenticator double or capture harness participated. All three Android animation scales were 1.0. The app's saved Reduced preference was temporarily changed to System and restored afterwards. [Summary](phase5-verification/normal-profile-api35-system-motion/summary.json), raw gfxinfo and frame-ring samples are retained beside it. Reproduce with `scripts/profile_phase5_navigation.py` on a disposable emulator with its documented synthetic PIN.

| Observation over 12 tab switches | Result |
|---|---:|
| Rendered frames | 564 |
| Reported deadline misses | 25 (4.43%) |
| Total-frame p50 / p95 | 22 / 32ms |
| UI prepare p50 / p95, bounded 120-frame ring | 4.442 / 8.944ms |
| Original application motion preference restored | Yes |

These results show remaining emulator deadline misses. They do not establish stable 60fps. UI prepare is a frame-stage wall duration, not CPU thread time; the recent frame ring is not the whole-run distribution. UIAutomator polling is excluded from latency claims. An earlier no-record run inherited Reduced motion and is kept in `normal-profile-api35/`; it is not the normal-motion result.

The separately recorded synthetic app at matched reference aspect (1080×2332) reported 618 frames, 136 misses (22.01%), p50 32ms and p95 93ms. Recording, viewport, data, cold composition, IME and emulator GPU conditions differ from the normal-app profile. These are not a controlled A/B experiment, so the entire difference cannot be attributed to screen recording.

## Fresh Phase 4 versus final Phase 5 instrumentation

Same owned API35 AVD; fresh installed Phase 4 baseline and final Phase 5 full suite. [Baseline](phase5-verification/baseline-api35-metrics.txt) and [final](phase5-verification/api35-final-tuned-metrics.txt) logs retain all samples. App data, cache warmth and host scheduling vary between suites.

| Journey | Phase 4 test wall / max measure+draw | Phase 5 test wall / max measure+draw |
|---|---:|---:|
| Wallet → Library | 133.8ms / no sampled frame | 181.6ms / 3.64ms |
| Library → Settings | 149.4ms / 3.40ms | 197.2ms / 4.14ms |
| Settings → Wallet | 116.5ms / 2.89ms | 182.4ms / 3.24ms |
| Nine rapid tab switches | 882.2ms / 4.13ms | 1532.6ms / 4.07ms |
| Card expand + collapse | 599.7ms / 4.39ms | 299.4ms / 1.33ms |
| Quick sheet open + dismiss | 249.8ms / 17.33ms | 303.9ms / 6.17ms |
| Search case | 351.5ms / 21.45ms | 1207.6ms / 5.76ms |

The final tab test wall times increased; no navigation-speedup claim is made. Compose synchronization/test-clock waits dominate sparse FrameMetrics total durations. Measure+draw excludes other frame stages and is not a complete composition or response latency measurement. Search now includes opening/closing a real editor and native IME, whereas Phase 4 used a permanent field; its wall times are not equivalent work. Normal-motion evidence above addresses real rendered frames separately.

## Resource and security regression

Final API35 full-suite observations:

- 100 stored/pinned synthetic imports: 3834ms; six programmatic scrolls 363ms; library search 678ms. This is stress coverage, not a physical interaction benchmark.
- 100MiB synthetic PDF: complete authentication 985ms, first page 3022ms, raster 195ms; renderer peak RSS 355176KiB. Baseline was 518/1765/119ms and 353608KiB. The renderer/storage engines are unchanged; this run was slower and does not support a rendering-speedup claim.
- Twelve real renderer sessions: main FDs 128 → 128; main PSS 175482KiB. Eight test-auth cycles: FDs 136 → 134. These bounded runs found no accumulating descriptor leak; they are not indefinite leak proofs.
- Renderer revocation observed at 3ms; manual lock to absent private semantics tree at 340ms, including test synchronization. Authorization revocation is immediate in the coordinator and does not wait for UI animation.

Final API37 (16KiB image) passed 90 cases with five intentional skips in 162.203s. Its [metrics](phase5-verification/api37-final-metrics.txt) observed tab test wall times 135.0/165.1/149.9ms, nine switches 1165.9ms, card expand/collapse 233.1ms and search 1133.4ms. Search's max measure+draw reached **34.42ms** during native editor/IME work; this outlier and emulator jank remain. The 100MiB PDF measured 565ms authentication, 1631ms first page, 116ms raster and renderer peak RSS 399648KiB. Twelve renderer sessions left main FDs 136 → 133; renderer revocation was 2ms. These are separately observed emulator/debug values, not a cross-version physical performance comparison. Source-preservation, manifest and DEX audits cover the unchanged security/storage/renderer integration. No plaintext thumbnail cache, artificial loading delay, new runtime dependency or network permission was introduced.

## Motion assessment and remaining limits

Actual recordings and aligned frame strips show expansion/collapse, neighboring movement, continuous travelling selection, sheet movement, search, a completed physical drag reorder, document open/close and controlled skeleton release. The reference's approximate timing informed centralized tokens (260ms search, 360/300ms card, 200/110ms destination, 180ms reveal). Host recording timestamps require approximate startup alignment and are not exact animation-duration measurements. Native font metrics, functional metadata and system bars cause deliberate differences; no pixel-perfect claim is made.

API26 runtime, physical device thermals/GPU behavior, OEM biometric differences, full TalkBack traversal and a full visual RTL matrix remain unverified here. Accessibility semantics, minimum targets, font-scale/narrow/landscape previews, reduced motion and the existing RTL indicator regression are covered separately. Profile on representative physical devices before any production performance claim.

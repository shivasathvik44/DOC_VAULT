# Phase 4A — independent review of Vault 0.3.1

Audit-boundary status: scoped corrections verified, **GO for Phase 4B** on the API35 baseline. API37/API26 and broader manual coverage were outstanding at that boundary. This document records the audit before authentication implementation; the subsequent implementation and final verification are in [PHASE_4_REPORT.md](PHASE_4_REPORT.md).

## Repository and preservation

At audit entry the application was version 0.3.1, code 4. No usable Git history is accessible in this checkout (`git status`/`git log` cannot identify a repository). No resets were used. Before edits, source and both APKs were preserved under `.build-tools/phase31-baseline/`. The Phase 3 source inventory provides a narrower, explicit comparison against previously archived source. `docs/phase4-verification/phase31-changed-from-archived-phase3.txt` lists 27 previously archived paths changed by 3.1; this does not enumerate newly added files or establish authorship independently.

The requested earlier reports and design, motion, performance, storage, encryption, PDF-rendering, viewer-security, threat-model and review-checklist documents exist. Historical test reports and filmstrips are supporting evidence, not fresh passing results. The archived wallet screenshot retains the refined card stack, separate add button and floating island.

## Independent baseline

`docs/phase4-verification/baseline-build.log`: debug and release assembly, unit tests, debug/release lint and test APK assembly succeeded (139 tasks; 1m19s). The baseline unit task was cache/up-to-date backed; the existing sources/reports contained 26 JVM tests. A later focused execution actually ran 28 tests after adding audit cases. Debug lint has six warnings (five ModifierParameter and one dependency-version advisory); release lint has five ModifierParameter warnings. No lint errors. The historical claim of clean release lint must therefore not be repeated for 3.1.

Fresh device runs were attempted on isolated API35 and API37 emulators. The unchanged baseline API35 rerun completed successfully: **70/70**, 178.3s (`baseline-api35-rerun.txt`). The first API35 run was interrupted by an incorrectly overlapping reproduction launch; its process-crash result is retained, not attributed to an application defect. API37 recorded an ActivityScenario teardown timeout (PAUSED instead of DESTROYED), then its process/session was interrupted before completion. Neither log is a passing full suite. API35 rerun evidence is separate. No physical phone was modified. API26 runtime coverage is unavailable.

## Findings

### Medium — direction-relative indicator offset with physical measurements

`app/src/main/java/com/vault/core/designsystem/components/FloatingNavigation.kt`, `FloatingNavigationIsland`: tab X comes from `positionInParent()` (physical coordinates). The highlight previously used `Modifier.offset`, whose placement follows layout direction, with default start alignment. The unchanged APK failed with `RTL wallet center expected:<891.0> but was:<189.0>` on the API35 test display. These coordinate systems disagree in RTL. A focused `navigationIndicatorMatchesPhysicalBoundsInRtl` test checks physical centers of all three tabs. Correction uses absolute top-left alignment and `absoluteOffset`, retaining the same single interruptible Animatable indicator and existing visual treatment. Actual reproduction: the test fails against the preserved 3.1 APK (`rtl-baseline-reproduction.txt`), then passes against the corrected APK (`rtl-corrected.txt`, 1/1, 2.637s). No test assertion was weakened.

### Medium — quadratic retained ancestry and path index

`app/src/main/java/com/vault/core/model/Models.kt`, `VaultSnapshotIndex.init`: for every collection, the previous index traversed all parents and retained both a full ancestor list and full joined path. A chain of N nodes retained N(N+1)/2 ancestor references, plus path characters. Constant-time lookup did not imply linear construction or memory use. Before correction the added measurement test recorded warm-up times of 42ms at 1,000 levels and 260ms at 3,000 levels on this host; these are single-run JVM observations, not Android frame measurements.

Correction keeps eager ID, parent, pin, recent and bottom-up count indexes, but computes cycle-safe breadcrumbs on demand with a synchronized 32-entry LRU. No document/collection schema or hierarchy API changes. Path lookup now costs O(depth), rather than retaining every path indefinitely. Cache eviction and old snapshot replacement release references; managed-memory erasure is not claimed. A 10,000-level construction check and mutation consistency tests are added.

### Informational — additional plaintext index references

The snapshot index retains document and collection objects, and 3.1 prewarms it before delivery. This is expected for an unlocked UI, but Phase 4 must discard the entire snapshot and its index on revocation. Clearing only bitmap caches or placing a lock overlay over existing content would be inadequate. Existing repository text/name caches and ViewModel/import/navigation state require the same session ownership review.

### Informational — authentication is absent, as expected in 3.1

In the preserved 3.1 baseline, MainActivity composes VaultApp directly; VaultApplication prepares the repository when first requested. Settings mark application authentication as planned. This is not a 3.1 regression, but must change before any Phase 4 security claim. Existing data keys are not user-authentication-bound.

## Security preservation review

`docs/phase4-verification/security-source-comparison.txt` compares archived hashes: document crypto, KeyManager, metadata crypto, authenticated leases/proxy source, database implementation, DocumentStorage, isolated renderer, render session, AIDL and manifest are unchanged from the archived Phase 3 source. PersistentVaultRepository differs with snapshot prewarming; no key replacement or ciphertext-format change was introduced by this audit.

Room schema remains v2, encrypted file format remains v1, and no dependency or permission was added. The manifest retains disabled backup/data-transfer rules and a non-exported isolated PDF service. Full authentication precedes native parsing; a read-only descriptor supplies the same leased source. Passwords/pixels remain transient. Security-related hash equality supports preservation, not proof of complete security.

No confirmed critical/high 3.1 security regression has been established. At this audit boundary, full application authentication, app-wide FLAG_SECURE, revocable repository permits and root composition removal were assigned to Phase 4B. No claim of protection against compromised processes, operating systems, external cameras or forensic memory recovery is made.

## Navigation, wallet and loading review

The floating host overlays destination content; content clearance is padding, not a full-width opaque navigation surface. Only the island and detached add button are interactive surfaces. Exactly three primary destinations remain. Viewer/import routes hide navigation. Existing stable keys, saveable destination state and accessible reorder controls are retained. Recently added uses persisted creation timestamps, excludes pinned items and limits output to three; it does not synthesize imports. Skeleton reveal uses genuine loading states with anti-flicker timing, and reduced motion suppresses its animation.

The navigation, card depth, expanded-preview restrictions and existing resource budgets were preserved. This source review does not replace remaining runtime checks for three-button navigation, IME, large fonts, rapid switching, renderer revocation or OEM behavior.

## Verification and decision

See `docs/phase4-verification/` for original and interrupted logs. Added checks preserve previous tests and add deep-index measurements, mutation consistency and RTL bounds verification. Focused correction build succeeded in 33s (79 tasks). All 28 JVM tests passed, including mutation invalidation and the deep construction check. Single-run post-correction warm-up measured 1ms / 3ms / 12ms at 1,000 / 3,000 / 10,000 levels. This does not establish device navigation performance. XML is preserved in `docs/phase4-verification/audit-unit-tests/`. RTL reproduction and correction were verified on API35. Final debug/release assembly, unit tests, debug/release lint and test APK assembly all succeeded in 3m35s (139 tasks; 35 executed). No lint errors; warning counts remain six debug/five release. Full corrected API35 suite passed **71/71** in 152.504s (`audit-corrected-api35.txt`), preserving all 70 prior cases and adding RTL bounds coverage. Decision: **GO for Phase 4B**. No unresolved critical/high source defect was established in this audit; the preserved baseline and scoped fixes have a verified API35 regression suite. At the audit boundary, API37 completion, API26 and broader OEM/accessibility/lifecycle coverage remained limitations. Subsequent Phase 4B implementation and its verification must be assessed using the separate final report.

## Phase 4B continuation

Authentication implementation follows the go decision above. Its integration fixes, current source inventory and actual system/upgrade verification are documented separately in [PHASE_4_REPORT.md](PHASE_4_REPORT.md). The baseline/audit findings above describe the preserved 3.1 state, not the final 4.0 runtime.

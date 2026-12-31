# Vault 0.5.0 — Phase 5

Phase 5 implementation is complete as a development deliverable: **0.5.0 / code 6**. The existing app is refined against the exact supplied video, with actual visual/motion evidence, successful debug/release builds, 44 passing JVM tests and 90 passing instrumentation cases on each of API35 and API37 (five explicit skips per default suite). Genuine Android authentication and actual in-place upgrades are verified separately. Remaining visual, performance, accessibility and device-coverage limits are explicit below.

## Reference and preservation

The exact 18.0248-second local reference, `Screencast From 2026-12-31 03-14-20.mp4`, was accessed and inspected through full-size one-second frames and 125ms card/navigation/search sequences. [Analysis, measured proportions and deliberate deviations](docs/phase5-reference/ANALYSIS.md), [source metadata/hash](docs/phase5-reference/source.json) and extracted images are retained. No audio or surrounding desktop/presentation frame is reproduced.

At the start of Phase 5, no usable Git repository/history was accessible. The existing source and APKs were preserved under `.build-tools/phase4-baseline/`; no resets or user-data clears were used. Earlier reports remain historical evidence. The fresh normal-app baseline was inspected through genuine Android device credentials and saved UI trees, without disabling FLAG_SECURE.

## Implemented refinements

- Shared fixed compact header across Wallet, Library and Settings; contextual collection Back/path handling. Permanent Wallet/Library search fields and the large Wallet status pill were replaced with a circular search action. Truthful security/storage information remains in Settings and the lock screen.
- One right-anchored expandable search surface, coordinated wordmark fade, focus/IME behavior, explicit Close and Android Back. Search still uses actual repository documents, tags, collections and paths. Query/editor remain RAM-only. Independent result/browse states and explicit browse-anchor restoration after native IME dismissal preserve scrolling.
- Capped progressive card widths, softened palettes, matte highlights and restrained shadows. Expansion removes overlap only for the selected card; neighbors keep their readable overlap. One expanded ID coordinates switching. Reorder retains genuine gestures, edge scrolling, accessible earlier/later actions and persisted drop ordering.
- Compact expanded metadata and real Show document / Details actions. No masked identifiers, Share, OCR or other new capability. Abstract covers stay default; authorized optional first-page previews retain the existing private renderer path.
- Compact recent rows, at most three persisted unpinned documents, smaller colored tiles and real actions. Library has soft colored collection tiles, neutral list rows, sorting/counts and reusable nesting. All nine roots and custom categories remain intact.
- Refined navigation/add proportions and the retained continuously travelling single indicator. The corrected physical-coordinate RTL placement remains. Full-height content scrolls behind the controls with final-item clearance.
- Matching skeleton geometry, genuine loading only, retained anti-flicker and scale/fade reveal. Already-ready tab content has no fabricated delay. Insets, shapes and typography also reach import/category/rename/move/password flows and viewer controls; actual PDF pixels are unchanged.
- Rendering-only VaultLockScreen extraction and compact lock layout. The structural authorization branch is unchanged. Settings retain real authentication, lock, appearance, layout, viewer and storage controls. Deferred backup rows were removed while data-loss information remains.

## Corrections during verification

The first synthetic capture build omitted its custom Kotlin directory because built-in Kotlin does not compile added Java source directories; it was corrected using AndroidSourceSet.kotlin, following [official Android documentation](https://developer.android.com/build/migrate-to-built-in-kotlin). The harness is a separate application ID/UID and is not included in normal APKs.

Visual inspection found translucent outer lazy-item layers clipping the lower curves/shadows of overlapping unselected cards. The unnecessary dimming layer was removed. A new editor assertion initially included placeholder text despite an empty EditableText value; it now asserts the actual editor value. The first full run exposed browse-scroll drift during native IME inset changes; explicit saved browse anchors restore only after keyboard dismissal. Intermediate-frame testing also reproduced a card-height drop against the earlier APK (2.073s failing case). The expanded minimum and conditional spacer were unified, then all seven targeted cases passed in 18.623s, including first-frame expansion/collapse bounds. Collapsed stacked titles use a single ellipsized line; expanded and large-font separated layouts retain more lines. A controlled initial-loading test reproduced `You must call setGraph() before calling getGraph()` in the earlier APK. The navigation graph now stays mounted while each destination owns its appropriate genuine-loading skeleton; add actions wait for ready data. The public theme hint maintains the lock canvas during private metadata preparation. A direct reduced-motion branch avoids one-frame search travel. Failed builds/runs are retained and are not counted as successful verification.

## Build and runtime verification

| Check | Observed result |
|---|---|
| Fresh preserved Phase 4 build/lint/test APK | Successful, 33s; unit task cache-backed, existing 44-test reports copied |
| Fresh Phase 4 API35 regression | 81 passed, 4 intentional skips; 85 total, 135.717s |
| Installed Phase 4 normal-app inspection | Genuine Android unlock; lock/wallet UI trees retained |
| Seed under installed 0.4.0 before upgrade | Passed, 1.861s; nested synthetic collections/PDF, pin/order, preferences, aliases and ciphertext manifest |
| Actual 0.4.0→0.5.0 in-place upgrade + genuine API35 system tests | 3 passed, 38.898s; cancellation/wrong/correct device PIN, enrolled emulator fingerprint, screen-off revocation and separate app gate |
| Upgrade data verification | Existing aliases/ciphertext/original PDF hash, hierarchy/order/preferences and native page rendering asserted after genuine unlock |
| First focused UI run | 25 passed, 1 new editor-assertion failure; evidence retained |
| First full Phase 5 API35 run | 86 passed, 5 intentional skips, 1 new scroll-restoration failure; 92 total; evidence retained |
| Scroll fix targeted run | 6 passed, 17.141s |
| Full API35 after scroll fix | 87 passed, 5 intentional skips; 92 total, 148.939s |
| Intermediate-frame card reproduction / correction | Earlier APK fails retained assertion; corrected APK passes all 7 targeted cases, 18.623s |
| Pre-final-tuning API35 full suite | 88 passed, 5 intentional skips; 93 total, 151.894s |
| Final focused UI including loading, reduced motion and overlay-aware recent taps | 19 passed, 32.855s |
| Final reference-tuned debug/release/JVM/lint/test APK build | Successful, 3m39s; 44 JVM tests freshly executed; zero lint errors, six debug/five release warnings |
| Final API35 full suite, deliverable APK | **90 passed, 5 intentional skips; 95 total, 227.366s** |
| Final API37 full suite, 16KiB image, deliverable APK | **90 passed, 5 intentional skips; 95 total, 162.203s** |
| Final genuine API35 authentication rerun | **2 passed, 21.364s**; enrolled fingerprint and screen-off/separate app gate |
| API37 seed under installed 0.4.0 | **1 passed, 5.629s**; original data retained |
| API37 actual in-place upgrade + stock-runner system checks | **2 passed, 1 explicit skip; 3 total, 32.595s**; PIN cancellation/wrong/correct PIN, key/ciphertext/document preservation and native PDF rendering, screen-off revocation; no enrolled fingerprint on this AVD |
| Final default-runner rebuild after test-only configuration update | Successful, 34s; normal debug/release APK hashes unchanged |

The 95-case default suite has five intentional skips: three genuine-system tests require the separately built stock runner; two fixture seeds require older installed versions. These skips are not authentication passes. The Phase 5 seed was run separately under 0.4.0 on both emulators. Genuine authentication results above are separate from the default runner's test authenticator.

Fresh JVM reports contain 24 in-memory repository tests, four hierarchy/index tests and 16 session coordinator tests: **44 passed, no skips/failures**. The final lint XML contains zero errors: five ModifierParameter convention warnings in both variants and one NewerVersionAvailable serialization BOM warning in debug. Dependencies were intentionally preserved. [Build log](docs/phase5-verification/final-reference-build-test-lint.log), [debug lint](docs/phase5-verification/final-lint-debug.xml), [release lint](docs/phase5-verification/final-lint-release.xml), [API35 results](docs/phase5-verification/regression-api35-final-tuned.xml), [API37 results](docs/phase5-verification/regression-api37-final.xml) and separate stock-runner XML/logs are retained. No physical-device or API26 coverage is claimed.

## Security and scope

No new runtime dependency, permission, account, analytics, network feature, external sharing, renderer engine or key migration is introduced. The [source preservation audit](docs/phase5-verification/security-source-preservation.json) rechecks 16 critical files byte-for-byte against the saved Phase 4 archive, including MainActivity, Application, coordinator, authenticator, repository, cryptography, key manager, renderer service/session, database/schemas, manifest and models. AuthGate's rendering extraction preserves the existing authorization/generation branch. The [merged-manifest audit](docs/phase5-verification/final-manifest-audit.json) confirms package/version, backup disabled, only MainActivity exported, isolated non-exported renderer and no INTERNET/broad storage permission. [Normal APK DEX checks](docs/phase5-verification/normal-apk-marker-audit.json) found no capture activity, replacement Application, test authorization marker or synthetic test PIN in either deliverable. Existing process authorization, session generations, gate, private UI owner, repository checks, complete file authentication, leases/proxy descriptors, isolated renderer, password handling, background cleanup and memory budgets remain. Private lock transitions are not crossfaded. Room schema v2 and encryption format v1 remain unchanged.

Existing keys are **not user-authentication-bound**. Portable backup and recovery are unavailable and deferred indefinitely by the user; they are not a Phase 5 roadmap item. Clearing data/uninstalling, device loss or key loss can destroy access. This remains a development build for synthetic, replaceable documents.

Normal app captures remain protected. `app/src/visual` builds `com.vault.visual`, a separate UID using only an in-memory fictional repository and a plain Application. It instantiates no real vault, Room, keys, URI imports or native PDF source. Its activity/scenes are absent from normal debug/release APKs, and release capture builds are refused. Captured lock UI and fictional viewer are visual component previews, not proof of real system authentication or private PDF capture. The controlled skeleton-release scene is a component transition test, not a storage performance measurement.

## Visual and motion evidence

The [Wallet comparison](docs/phase5-comparisons/wallet-expanded.png), [Library comparison](docs/phase5-comparisons/library.png), [Settings comparison](docs/phase5-comparisons/settings.png) and [Search comparison](docs/phase5-comparisons/search.png) pair cropped reference canvases with actual synthetic Android UI at matched aspect. No phone frame was added to the app. Native system bars, platform sans-serif metrics, functional counts/context actions, all nine categories and actual settings cause deliberate differences. The expanded-card secondary action is Details, with truthful metadata replacing identifiers. The result follows the reference closely in header/card/control proportions and palette; pixel-perfect fidelity is not claimed.

`docs/phase5-visual/` contains light/dark, collapsed/expanded/switching cards, recent rows, grid/list, Education, B.Tech, Other Documents, Settings, search/results, quick actions, sample organization, fictional viewer, lock and skeleton captures. Responsive cases include 320/360/390dp, larger matched-aspect portrait, 1.6 Compose font scale and landscape. Three-button navigation was enabled and verified (`navigation_mode=0`), then the original gestural overlay was restored. Capture JSON records Android animation scales read back as 1/1/1. These are synthetic previews using shared application components, not captures of private normal-app data. Import and viewer previews use the existing fictional demo flow; actual encrypted import and native PDF functionality are tested separately in the normal app.

Actual real-time [interaction recording](docs/phase5-motion/interactions.mp4) and [controlled skeleton reveal](docs/phase5-motion/controlled-skeleton-reveal.mp4) were captured with normal animations. Event timestamps and sequential strips are retained under `docs/phase5-motion/`. The primary recording contains card expansion/collapse/switching, neighboring movement, all tab directions, travelling highlight, search, sheets, physical drag and fictional document opening/closing. Host-event timestamps need alignment to the recorder's first frame; they are not exact animation-duration measurements. The skeleton release is controlled only in the separate preview app and does not manufacture delay in production. The primary interaction recording uses API35. The complete controlled reveal was recaptured on API37 with a 1.5s settled-state tail; the initial short recording is retained under `initial-short-reveal/`. Ordered strips use actual sampled frames, with approximate recorder-start alignment rather than inferred intermediate frames.

One screen-recorded matched-aspect synthetic run reported 618 rendered frames, 136 deadline misses (22.01%), p50 32ms and p95 93ms in `gfxinfo-normal-animations.txt`. Recording, virtual GPU behavior, cold composition, native IME and the 1080×2332 viewport all affect this run. This is observed emulator jank, not proof of stable 60fps, and no physical-device smoothness is claimed. A separate **normal app, genuine credential, no recording, System motion** profile at 1080×1920/420dpi observed **564 frames, 25 misses (4.43%), p50 22ms, p95 32ms** over 12 tab switches. The bounded recent 120-frame UI-prepare ring measured p50 4.442ms/p95 8.944ms. The original Reduced app preference was restored. This is not a controlled A/B against the capture run, which differs in recording, viewport, dataset and cold/IME behavior. The full [performance analysis](docs/UX_PERFORMANCE.md) records these limits and the fresh Phase 4 comparison. Final test wall times for ordinary tabs increased from 116.5–149.4ms to 181.6–197.2ms; no speedup is claimed. Search now opens/closes a real editor/IME and is not equivalent work to the old permanent search field.


## Security/runtime evidence boundaries

The actual 0.4.0→0.5.0 upgrades used `adb install -r` on the preserved installations, with no data clear or key replacement. Fixture manifests retain existing aliases, ciphertext SHA-256 values, original PDF hash, nested parent/child IDs and wallet order. The native verifier checks them after genuine Android unlock and renders a real synthetic PDF page. API37 additionally explicitly asserts Dark theme, List layout and Reduced motion preferences. [API37 fixture](docs/phase5-verification/upgrade-before-api37.json) and [native verification metrics](docs/phase5-verification/native-upgrade-api37-metrics.txt) contain synthetic identifiers only. API35's native upgrade verification preceded the final visual tuning; the critical engine files stayed byte-identical and final genuine fingerprint/screen-off cases were rerun.

Out-of-process normal-app Overview verification uses the normal Application without instrumentation, genuine PIN entry and unchanged FLAG_SECURE. Both API35 and API37 task snapshots were visibly black/redacted, and returning required a new Vault unlock. On API37 the launcher initially centered a retained instrumentation task; the capture helper now explicitly identifies and centers the `Vault.` task before saving the image. Its final JSON asserts that actual task selection. Instrumented Overview checks explicitly drive lifecycle state on API37, so those alone are not described as an external task-snapshot test.

The retained full suite covers actual encrypted import/picker return, duplicate handling, collection/document operations, gate/lock/background/configuration state, stale callback/permit rejection, sensitive-state cleanup, PDF password/error/rendering paths, revocation, private previews, drag ordering, large libraries and bounded renderer sessions. New UI cases cover compact search correctness, focus/Back/IME anchor restoration, interrupted search, overlap/switching, intermediate card bounds, immediate reduced search, initial-loading navigation, nested library search and locking during a search transition. No existing security assertion was removed; label/gesture helpers were adapted to the compact header and floating overlay.

## Source and artifacts

Working source remains the single native Android app module, feature-oriented MVVM/StateFlow with existing repository/storage/authentication boundaries. UI tokens, pure rendering components and navigation behavior change without a new service layer or runtime library. The existing toolchain/version catalog is retained; only app version/code, conditional capture source set and test animation configuration change in Gradle.

The [file inventory](docs/phase5-verification/changed-files.txt) compares against the preserved source archive. The archive did not include every pre-existing report/script, which is explicitly distinguished from confirmed source changes. Principal implementation files:

- New `VaultHeader.kt` and `VaultLockScreen.kt`; updated design tokens/theme, DocumentComponents, FloatingNavigation, VaultSkeleton, MemoryTextField, QuickActionSheet and previews.
- Updated WalletScreen, LibraryScreen, SettingsScreen, VaultApp, AuthGate rendering and PDF viewer toolbar treatment.
- New Phase5UiTest, SearchTestSupport and Phase4UpgradeSeedTest; retained existing suites with changed search/action gesture helpers and an additional upgrade motion-preference assertion.
- Separate `app/src/visual` manifest/activity plus `capture_phase5_visual.py` and `profile_phase5_navigation.py`; the normal source sets never include these capture entry points.
- README, this report, design/motion/performance docs and the explicit backup-deferral clarification in KEY_AUTHORIZATION_STRATEGY.
- Generated reference analysis/frames, comparisons, visual screenshots, motion recordings/strips and raw build/test/profile/audit evidence under `docs/phase5-*`.

| Artifact | Bytes | SHA-256 |
|---|---:|---|
| [Installable debug APK](artifacts/phase5/Vault-0.5.0-debug.apk) | 17,354,207 | `c72d8991605fa1f3101606d8802295c143047741046fc9467eeb6a9fbb19128d` |
| [Unsigned release APK](artifacts/phase5/Vault-0.5.0-release-unsigned.apk) | 12,400,692 | `45914a61375e7bcc0c8699dece82c97ff20741f284fd72bbad8558ecf96c3021` |

Both normal APKs are version **0.5.0 / code 6**. Release is intentionally unsigned and needs the owner's signing configuration before installation/distribution. [SHA256SUMS](artifacts/phase5/SHA256SUMS.txt) is provided. The separate synthetic capture APK is a local verification fixture and is not a Vault deliverable.

## Remaining limits and deliberate differences

The reference is reproduced closely in composition, progressive card depth, compact header/search, pastel collections, floating controls and restrained motion. Native platform font metrics, accessible action sizes, real document metadata, all nine categories, deeper navigation and actual security settings deliberately differ. Expanded-card height and exact shadow falloff are close rather than pixel-identical. Search raises the native IME; a reference desktop/demo need not show that system surface. Dark theme is a designed equivalent because the supplied reference is light-only.

The matched-aspect captures, 320/360/390dp, landscape, 1.6 Compose font scale, light/dark and three-button cases were inspected; full TalkBack traversal, all languages/RTL screen layouts, extreme font sizes and physical/OEM devices were not. Existing automated RTL travelling-indicator coverage remains. Capture-only scenes show shared application components and fictional content; real private PDFs and authentication are verified through normal-app tests rather than captured unprotected. The snapshot security checks do not protect external cameras, rooted systems or a compromised process.

Remaining emulator jank and sparse test-clock metrics are documented rather than hidden by artificial loading. Physical frame pacing, release-signed installation, API26 runtime and broader accessibility/OEM testing are follow-up validation work. No backup/recovery implementation is scheduled: it remains unavailable and deferred indefinitely. There is no production-readiness or independently audited security claim.

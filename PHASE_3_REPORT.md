# Vault. Phase 3 — version 0.3.0 (code 3)

Phase 3 adds actual offline native PDF viewing to the Phase 2 encrypted wallet. It preserves the single app module, Compose visual identity, Room/StateFlow repository, import/recovery state machine, Tink file format and Keystore aliases. This remains a development build for synthetic, replaceable documents, with no application authentication or portable backup.

## Features implemented

- Complete fresh authenticated verification before parsing, followed by Tink authenticated random access through an Android read-only proxy descriptor. No persistent plaintext PDF or thumbnail.
- Per-session non-exported isolated native PdfRenderer service. Only the specific descriptor and transient password enter that process; no database, ciphertext path or keys are sent.
- Actual continuous multi-page display, mixed page proportions, current page/count, previous/next, go-to-page and first-page actions. Lazy visible/adjacent loading; page count and last position persist.
- Pinch and double-tap zoom, directional panning, cropped viewport re-rendering, explicit accessible zoom/pan/reset and fit controls. Bounded allocations; no default stretching, cropping or recoloring of source pages.
- Full-screen presentation with an obvious exit and functional Android Back. No brightness/system-settings permission or global brightness change.
- API 35+ native transient PDF password entry, visibility toggle, qualified rejection errors and retry/cancel. No unlocked replacement is written; original internal PDF password protection stays intact.
- Default abstract cards, with per-document optional first-page preview inside expanded cards for unprotected PDFs. Native password sessions are not reused by covers. Custom crop/page cover editor and brightness boost are deferred.
- Existing shared-bounds card navigation, preserved return to expanded cards, renderer-readiness-driven preparation states, cancellation/back, and active source cleanup.
- Long-press reorder handles, neighboring movement, edge scrolling and one final persistent order commit. Earlier/later controls remain available. Collection organization is untouched.
- Truthful document information, rendering/loading/error states and concise viewer settings/status. Actual parsing failure never deletes an imported document.
- FLAG_SECURE before sensitive pixels, supported recents suppression, immediate background hiding and release of renderer, descriptors, passwords and page-cache references. Protection stays on for the current Activity through return transitions.

## Baseline and preservation

Inspected README, both earlier phase reports, design/storage/format/threat notes, schema v1, screenshots/evidence, Gradle configuration and relevant source/tests. Preserved the Phase 2 APK before any build replaced it.

Fresh Phase 2 baseline: build passed; all **24 JVM tests** passed; release lint clean; debug lint retained its one documented serialization dependency-update advisory; direct API 35 instrumentation passed **36/36**. Historical Phase 2 API 37 evidence remains archived, rather than being relabeled a fresh baseline run.

## Secure access and isolation

`SecureReadLease` is acquired under repository coordination against a committed document and pins one opened ciphertext inode. Deletion while leased returns a clear close-document error. Metadata operations and verification remain separate from byte rewriting. A cancellation-aware continuation closes an authenticated capability if cancellation races its handoff.

`DocumentCrypto.authenticate` bounds the existing envelope, unwraps its existing Tink keyset with immutable-identity AAD, and uses the installed Tink 1.24.0 `newSeekableDecryptingChannel`. It drains the whole plaintext into SHA-256 and checks original length plus Keystore HMAC before returning access. Verification and later reads use the same channel/inode. An ordinary offset channel skips the envelope; this is not a custom cryptographic random-access scheme. Random reads retain Tink authentication. Failures revoke access and return EIO to the proxy.

StorageManager.openProxyFileDescriptor (API 26+) supplies the seekable read-only input. A normal pipe was explicitly rejected for PDF input. Whole-document memory descriptors were not selected because the existing maximum is 100 MiB. There is no disk-backed plaintext fallback.

`IsolatedPdfRenderService` is non-exported and isolated. API 29+ uses a distinct legal instance identifier for each bound session; API 26–28 retains isolated bindService behavior. Only the granted document descriptor, page/viewport dimensions and transient PDF password are sent. Native operations are serialized and one native page is opened at a time. Bounded raw pixel rows return through an anonymous reliable pipe; large bitmaps never cross ordinary Binder transactions and the main process does not decode arbitrary image files returned by the parser. Unbinding terminates the isolated native process, including stalled parser state.

Renderer crash/disconnection revokes its source and surfaces retry through a fresh session. Full authentication is repeated when reopening. The isolated UID/private-storage test verifies real device behavior, rather than assuming the manifest flag alone establishes isolation.

## Plaintext and password lifetime

Plaintext exists transiently in Tink buffers, the kernel proxy/page cache, native parser memory, anonymous IPC pixels, main-process bitmaps and GPU/display buffers. It is not written to a persistent PDF/image file or preferences. Revocation, backgrounding and closing release references/descriptors; managed memory and GPU/kernel buffers cannot be claimed forensically erased.

Native API 35+ LoadParams handles the password. Earlier runtimes use the existing native constructor and report protected documents as unsupported. Extension-aware native APIs were investigated but are not enabled without verified extension/device coverage. SecurityException can mean required/rejected password or an unsupported scheme, so UI error wording is deliberately qualified. Password char arrays are cleared where practical; transient String copies required by the native/Binder APIs cannot be guaranteed erased. Passwords are excluded from saveable state, Room, logs and stored document transformations.

FLAG_SECURE is applied synchronously before composition can show actual pixels, with recent-app screenshots disabled on supported APIs. Pause/stop hides content and closes access; resuming authenticates afresh. The flag deliberately remains set for the Activity after leaving the viewer so shared exit transitions cannot expose pixels. This is stronger than route-only protection and means ordinary screens in that Activity may remain screenshot-protected until recreation. No app-lock or compromised-device guarantee is implied.

## Rendering, cache and resource bounds

Page count is limited to 10,000 and native page edges to 14,400 PDF points. A render target is limited to four million pixels with a 4096 edge maximum. Client width is bounded to 2048. At zoom, the current page's normalized visible region is rendered at viewport resolution, with a 60 ms gesture update debounce; the PDF is never modified. Zoom is bounded to 1–6×.

The RAM LRU retains at most three entries and 16 MiB of bitmap references; native rendering has one additional bounded target and a row-sized transfer buffer. The viewer requests only the current and immediately adjacent pages. Cache references clear on memory-pressure callbacks and session closure. These bounds do not imply total process RSS is 16 MiB: parser allocations, UI-held images, runtime, GPU and filesystem buffers are additional. Actual measurements are recorded below.

## Database and actual upgrade

Room schema **v2** adds `lastViewedPage INTEGER NOT NULL DEFAULT 0` and `previewEnabled INTEGER NOT NULL DEFAULT 0` to documents. The existing nullable `pages` field receives native page count after successful parsing/render preparation. Both schema exports remain; explicit `MIGRATION_1_2` performs two additive ALTER TABLE operations. No fallback/destructive migration, key rotation, file rewrite or reimport occurs.

Actual upgrade procedure installed the saved Phase 2 APK, imported through Android DocumentsUI, pinned a document and selected Dark. It then installed Phase 3 with `adb install -r` without clearing data. After startup, every original column in all three document rows, 14 collections and the control row was byte-identical; schema changed 1→2 and every original ciphertext SHA-256 matched. This includes encrypted text, IDs, parent relationships, fingerprints, wallet positions and appearance preferences. A separate MigrationTestHelper test validates v1→v2 schema/data preservation. [Upgrade evidence](docs/phase3-verification/upgrade-result.txt).

The initial integrated viewer attempt exposed an illegal isolated-service instance identifier; it failed closed without deleting data. The identifier was corrected. Final opening of the original Phase 2 document is recorded with the completed verification below, rather than counting that failed attempt as a viewing pass.

## Dependencies and files

All existing runtime dependency versions are retained. Added AIDL generation uses the platform/build toolchain; no third-party PDF, image or cryptographic dependency was added to the Android app. Host-only reportlab/Pillow/pypdf/OpenSSL tooling generated synthetic assets; a temporary Python cryptography package generated a known-password AES fixture. These are not shipped runtime dependencies.

New main files: `core/security/SecureDocumentSession.kt`; renderer AIDL plus `IsolatedPdfRenderService.kt` and `PdfRenderSession.kt`; viewer `PdfViewerViewModel.kt`, `PdfViewerScreen.kt`, `PdfPageContent.kt`, `PdfPageCache.kt`, `PrivateDocumentCover.kt`. Modified persistent repository/crypto/model/schema/application integration, navigation, document details/preview/actions, Wallet, Settings, manifest and version/build configuration. Existing tokens/themes, import/recovery logic and encrypted format remain.

New test files are `Phase3AccessTest.kt`, `Phase3MigrationTest.kt`, `Phase3PerformanceTest.kt`, `Phase3LibraryScaleTest.kt`, `PdfViewerJourneyTest.kt`, `WalletDragJourneyTest.kt` and `SecureRenderingTest.kt`. They cover authenticated access, isolation/native rendering, migration, viewer gestures/password/privacy, resource/performance measurements and a real 100-document UI library. Existing 24 JVM and 36 device tests remain meaningful; the real-picker journey now checks the actual viewer and details. Synthetic fixtures cover text, mixed sizes, scans, unusual dimensions, malformed data, AES passwords and a detached-CMS signed PDF. The signed fixture was independently generated/checked on the host solely to establish a real signature container; Vault does not verify signatures or legal validity.

A [final source inventory](docs/phase3-verification/source-inventory.txt) and [synthetic fixture provenance](docs/TEST_FIXTURES.md) accompany the implementation.

## Verification results

Verification used JDK 17, SDK Platform 37.1 / Build-Tools 37.0.0 and isolated x86_64 Google API emulators. API 35 was Android 15, 4 KiB pages, 2 GiB RAM; API 37 was Android 17 with the installed 16 KiB-page image and 4 GiB RAM. Normal display was 1080×1920 at 420dpi. Both devices ran in airplane mode. These are emulator results, not physical/OEM certification.

| Check | Actual final result |
| --- | --- |
| assembleDebug / assembleRelease | Passed; installable debug and unsigned release APKs generated |
| testDebugUnitTest | **24 passed**, zero failures/errors/skips |
| lintDebug | Passed: zero errors, one retained serialization-BOM update advisory |
| lintRelease | Passed: no issues |
| API 35 full instrumentation | **60 passed**, zero failures/errors/skips; 97.821 s runner time |
| API 37 full instrumentation | **60 passed**, zero failures/errors/skips; 114.813 s runner time |
| API 35 normal-animation viewing/return/preview journeys | **2 passed**, all three system animation scales at 1 |
| Actual Phase 2→3 upgrade | Original rows/ciphertext preserved; original five-page document rendered with existing keys |
| Manifest/APK audit | No app INTERNET/broad storage permission; renderer non-exported/isolated; no PDF test assets in app APKs |
| API 26 runtime | Unavailable: no installed API 26 image/device; minSdk remains 26 |

Each 60-test run contains all 36 meaningful prior device tests plus 24 additions: 12 access/cache tests, one isolated-render test, one real migration test, seven viewer journeys, one native-clock drag journey, one rendering/resource benchmark and one 100-document UI benchmark. The 24 JVM tests are a separate count. The real-picker journey now checks the actual viewer/details instead of the obsolete Phase 2 placeholder.

New coverage includes complete-authentication-before-parsing, authenticated random reads, read-only descriptor enforcement, tampered tail/after-verification reads, truncated envelope, wrong identity, missing wrap key, cancelled authentication lease release, concurrent deletion refusal, real isolated UID/private-storage denial, mixed page sizes/text/scans, native malformed/oversized errors, password rejection/retry and signed-byte preservation. UI coverage includes go-to-page, counters, previous/next, pinch/double-tap/pan, explicit controls, full-screen/Back, activity recreation, background reopening, private preview opt-in and actual drag/accessible order controls. Password draft tests scan actual saved-state Parcel bytes in UTF-8/UTF-16.

The native drag test deliberately uses real MotionEvents/clock without a Compose idle gate while a pointer is held. Earlier runs exposed parent card touch consumption, off-screen lazy-list selector assumptions and a test that attempted interaction after lifecycle save. Those were corrected. Two held-pointer diagnostic runs were explicitly stopped; partial/failed logs remain and are not passing evidence. An invalid service instance identifier failed closed before its correction. Final full runs above include the corrected implementation and tests.

Evidence: [build/JVM/lint log](docs/phase3-verification/final-build.log), [JVM XML](docs/phase3-verification/unit-tests.xml), [API 35 XML](docs/phase3-verification/full-final-api35.xml), [API 37 XML](docs/phase3-verification/full-final-api37.xml), [normal animations](docs/phase3-verification/normal-animation-api35.xml), [debug lint](docs/phase3-verification/lint-debug.txt), [release lint](docs/phase3-verification/lint-release.txt). XML device summaries are generated from the direct runner's per-test status bundles; raw runner logs are retained alongside them. Direct instrumentation retained synthetic upgrade data instead of uninstalling the app between tests.

### Measured rendering and resource behavior

Final full-run measurements below are milliseconds from System.nanoTime. First-page time starts before full authentication and includes verification, binding, native parsing and actual bitmap delivery. Render time is the first raster plus bounded IPC pixel transfer, not parsing. These are single emulator samples under the test harness, not distributions or production latency guarantees.

| Synthetic PDF | Original bytes | API 35 auth / first page / raster | API 37 auth / first page / raster |
| --- | ---: | ---: | ---: |
| One page | 459 | 13 / 458 / 27 ms | 11 / 489 / 35 ms |
| Five mixed-size text pages | 5,227 | 9 / 437 / 29 ms | 12 / 479 / 36 ms |
| Approximately 10 MiB | 10,486,198 | 65 / 547 / 34 ms | 87 / 610 / 38 ms |
| Approximately 50 MiB | 52,429,238 | 274 / 1,047 / 110 ms | 369 / 1,255 / 80 ms |
| Near 100 MiB limit | 104,857,016 | 521 / 1,641 / 130 ms | 621 / 1,800 / 170 ms |
| Six image-heavy pages | 24,313,156 | 135 / 709 / 59 ms | 150 / 632 / 50 ms |

The large whitespace-stream PDFs are generated without a whole-file source allocation; the image-heavy fixture streams from assets. The benchmark renders up to six pages and repeated crop/zoom views, then measures 12 additional open/render/close sessions. Main-process descriptors were **136→133** on API 35 and **138→138** on API 37 after settling. A separate earlier focused run was 111→111. These finite repetitions show no observed descriptor growth, not proof against all leaks.

Main PSS samples in the full suites ranged 173,493–185,054 KiB on API 35 and 159,948–165,059 KiB on API 37. Renderer PSS samples ranged 66,968–169,481 KiB and 63,190–165,820 KiB respectively. Kernel VmHWM measured the isolated process high-water resident set: the largest near-limit case reached **350,776 KiB (API 35)** / **396,776 KiB (API 37)**. This is substantial native parser memory despite small page bitmaps, and requires further low-RAM/physical-device work. The LRU budget is not a total RSS guarantee. UI/runtime/test-harness and kernel/shared mappings affect PSS/RSS differently; full-suite measurements are not isolated release-build baselines.

Measured first-page cache payloads were 1,440,000 or 2,037,600 bytes. The separate allocation-budget test verifies eviction within 16 MiB and memory-pressure clearing. Main-handler probe latency was 0 ms at the sampled points; this is not frame pacing/FPS profiling.

The real 100-document test imported and pinned another 100 documents, scrolled the actual wallet and searched Library while retaining stable order. API 35: import 2,132 ms, six programmatic wallet scroll operations 264 ms, Library search 314 ms. API 37: 1,910 / 350 / 386 ms. These are deterministic programmatic scroll measurements, not a fling/jank distribution. Added scale-test records were deleted after its checks without touching prior documents.

Raw [API 35 measurements](docs/phase3-verification/performance-api35.txt), [API 37 measurements](docs/phase3-verification/performance-api37.txt) and [final CSV](docs/phase3-verification/performance-summary.csv) are retained. The API 37 raw log also contains the earlier focused run; the CSV selects the six final records with high-water metrics.

### Privacy, upgrade viewing and screenshots

A host audit streamed the current app cache, files and no-backup data (including Room/sidecars, staging and ciphertext), without saving a plaintext archive. It inspected **168 files / 750,278 bytes**, found zero known synthetic private-marker matches, zero PNG/JPEG file headers and zero PDF/image file extensions. The current 16,282,727-byte main/system log buffer contained zero occurrences of the tested filename/page/password markers. No shared-preferences directory existed; preferences are in Room. This excludes executable caches and packaged test assets and cannot prove historical evicted logs, memory erasure or filesystem remanence. [Audit JSON](docs/phase3-verification/privacy-audit.json).

After the final upgrade, the original Phase 2 sample-a was opened and displayed **Page 1 of 5** with a rendered-page semantics node. Background/recents/foreground reopened it, and Back returned to the expanded original card. Every original ciphertext checksum still matched afterward. [Final upgrade evidence](docs/phase3-verification/upgrade-result.txt), [actual viewer hierarchy](docs/phase3-verification/upgraded-viewer-hierarchy.json).

Actual application screenshots include dark/light Wallet, Library, Education, abstract expansion, viewer settings and 320dp/1.5× text layouts. The screenshot of the active viewer is intentionally black: FLAG_SECURE blocks ordinary capture. The captured recent-app card is also blank and reveals no PDF pixels. Protection was never disabled to create showcase images. A renderer-ready hierarchy accompanies that secure-window evidence; the black image is not represented as a visible page screenshot. [Screenshot index](docs/phase3-screenshots/README.md).

### Build artifacts

- `app/build/outputs/apk/debug/app-debug.apk`: **16,271,256 bytes**, installable, version 0.3.0 / code 3.
- `app/build/outputs/apk/release/app-release-unsigned.apk`: **11,131,902 bytes**, unsigned release artifact.
- [SHA-256, manifest and fixture-exclusion audit](docs/phase3-verification/manifest-apk-audit.txt).

The requested viewer/security foundation is implemented with the verified coverage above. Custom crop/brightness remain deferred; unavailable device/security/manual checks below are not marked complete.

## Known limits and deferred work

- API 26 runtime/device is unavailable in the installed environment; minSdk is still 26. Older password support remains explicitly unavailable where the native API cannot provide it; extension backports are unverified.
- The extreme 10,000-page boundary, genuine OS out-of-memory conditions, every unsupported PDF security scheme and external screen-recording variants are not exhaustively runtime-tested. Allocation limits, unusual dimensions, ordinary screenshots/recents and process death are verified.
- No production authentication, biometric/PIN gate, auto-lock, authenticated key rotation, portable backup, encrypted portable recovery or independent security audit. Keys remain device-bound and not user-authentication-gated.
- No PDF editing, password removal, annotations, OCR, full-text index, external reader/sharing/printing or network integration.
- Custom cover page/crop editing and optional presentation brightness are deferred. Current opt-in previews use only the first page inside expanded cards, with protected PDFs kept abstract. There is no persistent image cache.
- Native parse/render calls cannot always be interrupted per page; Back/background revokes the descriptor and terminates the isolated session. Long stationary-edge/cancel drag scenarios and full TalkBack, landscape/tablet, physical/OEM and low-RAM behavior still need broader manual review.
- Native security exceptions are sometimes ambiguous. No separate unsupported-security-scheme fixture has been sourced; unsupported error handling is qualified. Parsing/rendering success does not validate signatures or authenticity.
- Screenshot/recents enforcement depends on Android, not protection from external cameras/rooted systems. Accessibility/manual OEM, landscape/tablet and physical power-loss coverage must be read from actual results; no unperformed check is claimed.
- Synthetic byte-marker scans and memory/descriptor samples are finite evidence, not proof against every leak or forensic memory recovery. Native parser allocation peaks are not fully controllable through the bitmap cache budget.
- Whole-file authentication adds deliberate opening latency, particularly near 100 MiB. Resource-demanding or malformed PDFs may be refused while preserving their stored originals. Quarantine cannot recover lost keys or immutable database identity.

Phase 4 should integrate genuine application authentication and lock lifecycle with these revocable sessions; review key policy/rotation, broader physical/OEM/API26 testing and independent security assessment. Preserve the complete-authentication-before-parsing boundary, isolated parser and no-plaintext-disk policy. Portable backup/key-loss recovery remains Phase 5.

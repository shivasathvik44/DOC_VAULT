# Vault.

A native, offline Android document wallet. **Version 0.5.0 (code 6)** refines the native wallet against the supplied reference video: compact expandable search, coordinated overlapping cards, softly colored collections and consistent motion. Phase 4 Android authentication, revocable sessions and screen privacy remain mandatory.

**Development build: use synthetic, replaceable documents only.** Existing data keys remain **not user-authentication-bound**. Portable backup and recovery remain unavailable and are deferred indefinitely. Clearing data, uninstalling or losing the device/Keystore keys may permanently destroy access. Keep original documents elsewhere. See the [Phase 4 audit](PHASE_4A_AUDIT.md), [Phase 5 implementation and verification](PHASE_5_REPORT.md), and [authentication architecture](docs/AUTHENTICATION_ARCHITECTURE.md).

[Installable debug APK](artifacts/phase5/Vault-0.5.0-debug.apk) · [Unsigned release APK](artifacts/phase5/Vault-0.5.0-release-unsigned.apk) · [Checksums](artifacts/phase5/SHA256SUMS.txt)

## Build and run

Use JDK 17, Android Studio supporting AGP 9.5, SDK Platform **37.1**, Build-Tools **37.0.0** and Platform-Tools. Minimum Android API remains **26**. Kotlin is built into AGP; do not add the legacy Kotlin Android plugin.

Set `local.properties`:

```properties
sdk.dir=/absolute/path/to/Android/Sdk
```

```bash
export JAVA_HOME=/path/to/jdk-17
./gradlew :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:lintDebug :app:lintRelease
adb install -r app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:connectedDebugAndroidTest
```

Use `gradlew.bat` on Windows. Device tests keep animations enabled; use normal Android animation scales (1.0) for frame-sampling cases. Reduced motion is verified separately. Device tests need a connected emulator/device; set `ANDROID_SERIAL` when necessary. The debug APK is installable; release output is unsigned. First-time Gradle dependency downloads need network access; cached builds can use `--offline`. **Vault declares no INTERNET or broad storage permission.**

To retain synthetic upgrade data during manual device verification, install the app/test APKs and run instrumentation directly:

```bash
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -r com.vault.prototype.test/com.vault.VaultTestRunner
```

The instrumentation APK contains synthetic PDF assets and a test-only DocumentsProvider. It is not part of either app APK. Tooling permissions in the test APK do not grant them to Vault.


Regression tests use a replacement Application and authenticator double **only in androidTest**. For genuine Android authentication, build a separate stock-runner test APK:

```bash
./gradlew -PvaultRealAuthTests=true :app:assembleDebugAndroidTest
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -r -e class com.vault.Phase4SystemAuthTest com.vault.prototype.test/androidx.test.runner.AndroidJUnitRunner
```

The real-authentication test requires a disposable emulator configured with synthetic Android screen-lock PIN `246810` and, for its biometric case, an enrolled emulator fingerprint. When instrumentation prints `PHASE4_READY_FOR_EMULATOR_FINGERPRINT`, send `adb -s <emulator-serial> emu finger touch <enrolled-id>` from another terminal, then `adb -s <emulator-serial> emu finger remove`. These commands simulate a finger on the enrolled Android emulator sensor; they do not bypass the app authenticator. Never run that credential-setup procedure on a personal device. No test PIN, fake authenticator, unlock intent or runtime bypass is included in the normal APK. The Gradle property selects only the test APK runner. Rebuild without the property before running the default regression suite. Real-system and double-based results are reported separately.

Actual Overview behavior can also be verified outside instrumentation on a disposable emulator configured with the synthetic test PIN:

```bash
python3 scripts/verify_phase4_overview.py --serial emulator-5554 --output /tmp/vault-overview.json
```

The script refuses physical-device serials, uses real Android verification and never changes FLAG_SECURE. On API37 the instrumented test explicitly drives stop/resume because Overview otherwise retains its target Activity as resumed. Evidence and exact counts are in the phase report.

## Reference and privacy-safe visual verification

The exact 18-second local reference was extracted with FFmpeg. [Reference analysis and frames](docs/phase5-reference/ANALYSIS.md), [design tokens](docs/DESIGN_SYSTEM.md), [motion system](docs/MOTION_SYSTEM.md) and [actual verification](PHASE_5_REPORT.md) distinguish reference frames, synthetic previews and normal-app runtime tests.

Normal APKs always retain screenshot protection. A capture-only source set builds a **separate application ID and UID**, `com.vault.visual`, using only an in-memory fictional repository. It instantiates neither VaultApplication nor Room, keys or real PDF imports. Capture scenes are absent from normal debug/release APKs. The Kotlin source set follows the official [built-in Kotlin configuration](https://developer.android.com/build/migrate-to-built-in-kotlin).

```bash
./gradlew -PvaultVisualHarness=true :app:assembleDebug
adb -s <disposable-emulator> install -r app/build/outputs/apk/debug/app-debug.apk
python3 scripts/capture_phase5_visual.py --serial <disposable-emulator> --mode screens --output /tmp/vault-visual
python3 scripts/capture_phase5_visual.py --serial <disposable-emulator> --mode motion --output /tmp/vault-motion
# Optional targeted re-capture, retaining the final settled reveal:
python3 scripts/capture_phase5_visual.py --serial <disposable-emulator> --mode reveal --output /tmp/vault-reveal
# Rebuild normal APKs without the property before distributing/installing Vault.
./gradlew :app:assembleDebug :app:assembleRelease
```

The capture script only accepts emulator serials, enables normal Android animation scales and restores the task emulator's display size. Its controlled skeleton-release scene tests visual state transition, not actual storage-loading duration. No secure-window flag is changed in the normal app. The harness build is refused for release tasks.

## Use Vault

- **Unlock:** cold launch requires Android authentication. If needed, configure a device screen lock in Android Settings. Settings → Privacy & security provides Lock Vault now and background timeout choices (immediate by default). Screen-off/manual lock always revoke immediately; changing the timeout requires recent authentication.
- **Import:** press the detached `+`, choose single/multiple PDF and use Android's picker. Returning from the picker normally requires unlocking again and choosing Continue import; filenames are not read while locked. Organize into any nested collection, optionally customize/pin, then Encrypt & import. Other Documents is the fallback; pinning is off by default. Imports are independent of their sources and preserve complete original bytes.
- **Duplicates:** exact-content matches default to skip. Locate an existing document or explicitly keep an independent copy. Distinct files with the same name remain separate.
- **Search:** tap the header’s circular search action on Wallet, Library or a collection. Search actual document titles, tags and collection paths. Close or Back dismisses the editor and restores browsing; search text remains RAM-only and is discarded on lock.
- **Wallet:** only pinned documents appear in the layered card stack (`Recently added` shows up to 3 unpinned imports below the stack without auto-pinning). Tap a card to expand (`Show document` and `Details` reveal above the floating navigation; tap the card again to collapse). Edit order exposes long-press drag handles, edge auto-scroll and accessible earlier/later controls; only the completed drop is persisted.
- **Floating navigation:** Wallet, Library and Settings live in a detached floating pill with one continuous sliding active highlight and a separate circular `+` action button. Content scrolls smoothly behind the overlay, which anchors cleanly behind the IME keyboard during searches and hides on viewer, detail and import routes.
- **Library:** browse arbitrary nesting, switch grid/list, sort or search titles, tags and collection paths. Rename, move, pin, customize and safely remove collections. Removing a non-empty collection relocates its contents to Other Documents.
- **Viewer:** opening freshly authenticates the whole encrypted source before native parsing. Scroll continuous pages, use previous/next or Go to page, pinch/double-tap to zoom, and drag to pan when zoomed. Tools provides zoom/reset, fit width/page, directional pan and First page. Zoom renders the selected viewport at bounded resolution instead of enlarging a low-resolution full-page image indefinitely.
- **Presentation:** Enter full screen hides organization controls. Exit full screen or Android Back restores controls; a second Back closes the viewer. No global brightness changes are made.
- **PDF passwords:** API 35+ uses the native password-aware loader. Passwords exist only for the active operation and are never saved. Wrong-password and unsupported-security errors are qualified because native APIs cannot always distinguish them. Older native engines report protected content as unsupported; no external reader or insecure fallback is used.
- **Private previews:** abstract cards remain default. For an unprotected PDF, viewer Tools can enable an actual first-page preview inside that document's expanded card. Protected PDFs retain abstract cards and require a fresh password session to view. Custom page/crop editing and brightness boost are deferred.
- **Details:** document information retains real original/encrypted sizes, import/access times, known page count, pin and integrity state. Successful storage, authentication, parsing and rendering are separate checks; none proves an official document genuine.

Import limits remain **100 MiB per PDF, 300 MiB / ten files per batch, one active import and 16 MiB free-space reserve**. Header checks do not establish PDF safety. Native parsing is isolated. Rendering limits are 10,000 pages, page edges up to 14,400 PDF points and bounded render targets. Unsupported or malformed documents remain stored.

## Privacy and persistence

Room schema **v2** (`lastViewedPage`, `previewEnabled`) and all Phase 2/3 records, encrypted fields, ciphertext blobs, Android Keystore keys and preferences retain their schema/format through Phase 5. No database migration or key replacement was added.

PDFs, staging and sensitive metadata remain encrypted in backup-excluded private storage. Tink supplies authenticated seekable decryption; Android Keystore retains three separate non-exportable key roles. The isolated renderer receives a read-only proxy descriptor, never keys or unrestricted storage access. No persistent plaintext PDF/thumbnail or external sharing grant is created.

FLAG_SECURE is applied before Activity composition across the app, with explicit Overview suppression on API33+. Private UI is absent when locked or paused; leases, proxies and renderers close even within a background grace period. A process-only permit gates repository commands and private delivery. Rotation may restore navigation in session-owned RAM; full lock/process death discard it and return to Wallet after authentication. Status pills state "On device" without claiming authentication-bound encryption.

Structural metadata—including sizes, relationships, timestamps, last page and preview preference—remains visible in Room; this is field encryption, not whole-database encryption. Android enforcement does not protect a rooted/compromised OS or process, external cameras or forensic memory inspection. Read the [threat model](docs/SECURITY_THREAT_MODEL.md) and [key-policy proposal](docs/KEY_AUTHORIZATION_STRATEGY.md).

## Structure and documentation

One app module, MVVM, StateFlow and one Navigation Compose host. Key architecture: `core/auth` owns authorization and the root gate, the repository/secure source/render session enforce permits, and `VaultApplication` owns session-scoped storage and RAM UI state. Retained Phase 3.1 components:

```text
core/model/Models.kt                              VaultSnapshotIndex linear eager lookup/count/recency tables + bounded on-demand breadcrumbs
core/designsystem/tokens/VaultTokens.kt           Visual, stack, shadow, skeleton and VaultMotionTokens
core/designsystem/theme/VaultTheme.kt             Refined palettes, 7 preserved card color choices and typography
core/designsystem/components/VaultSurface.kt      VaultSurface, layered contact/ambient shadows & rim highlights
core/designsystem/components/VaultSkeleton.kt     Anti-flicker ContentRevealTransition & layout skeletons
core/designsystem/components/FloatingNavigation.kt FloatingNavigationHost, AnimatedNavigationIndicator, FloatingAddButton
```

Phase 4 adds stable AndroidX Biometric 1.4.0; no third-party PDF/shadow library was added. Important components retain Compose previews.

- [Phase 5 report](PHASE_5_REPORT.md), [Phase 4 report](PHASE_4_REPORT.md) and [Phase 4A audit](PHASE_4A_AUDIT.md)
- [Phase 3.1 report and verification](PHASE_3_1_REPORT.md)
- [Design system](docs/DESIGN_SYSTEM.md), [Motion system](docs/MOTION_SYSTEM.md) and [UX performance](docs/UX_PERFORMANCE.md)
- [Phase 3.1 screenshots](docs/phase3-1-screenshots) and [verification / filmstrips](docs/phase3-1-verification)
- [Rendering architecture](docs/PDF_RENDERING_ARCHITECTURE.md), [Viewer security](docs/VIEWER_SECURITY.md) and [Threat model](docs/SECURITY_THREAT_MODEL.md)
- [Encrypted format](docs/ENCRYPTION_FORMAT.md), [Storage architecture](docs/STORAGE_ARCHITECTURE.md) and [Review checklist](docs/REVIEW_CHECKLIST.md)
- Archived [Phase 1](PHASE_1_REPORT.md), [Phase 2](PHASE_2_REPORT.md) and [Phase 3](PHASE_3_REPORT.md) reports

The December 11–31 commit sequence is [reconstructed project history](docs/PROJECT_HISTORY.md); original verification dates and reports remain unchanged.
check (docs/PROJECT_HISTORY.md) for more info!

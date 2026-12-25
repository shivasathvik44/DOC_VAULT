# Vault.

A native, offline Android document wallet. **Version 0.3.1** (code 4) refines the visual design, tactile card stacking, truly floating navigation with a continuously sliding active indicator, contextual skeleton reveals, recently added section and tab-switching responsiveness on top of Phase 3's authenticated isolated PDF viewer.

**Development build: use synthetic, replaceable documents only.** App authentication, biometric unlock and portable backup remain unavailable. Clearing data, uninstalling or losing the device/Keystore keys may permanently destroy access. Keep original documents elsewhere.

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

Use `gradlew.bat` on Windows. Device tests need a connected emulator/device; set `ANDROID_SERIAL` when necessary. The debug APK is installable; release output is unsigned. First-time Gradle dependency downloads need network access; cached builds can use `--offline`. **Vault declares no INTERNET or broad storage permission.**

To retain synthetic upgrade data during manual device verification, install the app/test APKs and run instrumentation directly:

```bash
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -r com.vault.prototype.test/androidx.test.runner.AndroidJUnitRunner
```

The instrumentation APK contains synthetic PDF assets and a test-only DocumentsProvider. It is not part of either app APK. Tooling permissions in the test APK do not grant them to Vault.

## Use Vault

- **Import:** press the detached `+`, choose single/multiple PDF and use Android's picker. Organize into any nested collection, optionally customize/pin, then Encrypt & import. Other Documents is the fallback; pinning is off by default. Imports are independent of their sources and preserve complete original bytes.
- **Duplicates:** exact-content matches default to skip. Locate an existing document or explicitly keep an independent copy. Distinct files with the same name remain separate.
- **Wallet:** only pinned documents appear in the layered card stack (`Recently added` shows up to 3 unpinned imports below the stack without auto-pinning). Tap a card to expand (`Open document` reveals cleanly above the floating navigation). Edit order exposes long-press drag handles, edge auto-scroll and accessible earlier/later controls; only the completed drop is persisted.
- **Floating navigation:** Wallet, Library and Settings live in a detached floating pill with one continuous sliding active highlight and a separate circular `+` action button. Content scrolls smoothly behind the overlay, which anchors cleanly behind the IME keyboard during searches and hides on viewer, detail and import routes.
- **Library:** browse arbitrary nesting, switch grid/list, sort or search titles, tags and collection paths. Rename, move, pin, customize and safely remove collections. Removing a non-empty collection relocates its contents to Other Documents.
- **Viewer:** opening freshly authenticates the whole encrypted source before native parsing. Scroll continuous pages, use previous/next or Go to page, pinch/double-tap to zoom, and drag to pan when zoomed. Tools provides zoom/reset, fit width/page, directional pan and First page. Zoom renders the selected viewport at bounded resolution instead of enlarging a low-resolution full-page image indefinitely.
- **Presentation:** Enter full screen hides organization controls. Exit full screen or Android Back restores controls; a second Back closes the viewer. No global brightness changes are made.
- **PDF passwords:** API 35+ uses the native password-aware loader. Passwords exist only for the active operation and are never saved. Wrong-password and unsupported-security errors are qualified because native APIs cannot always distinguish them. Older native engines report protected content as unsupported; no external reader or insecure fallback is used.
- **Private previews:** abstract cards remain default. For an unprotected PDF, viewer Tools can enable an actual first-page preview inside that document's expanded card. Protected PDFs retain abstract cards and require a fresh password session to view. Custom page/crop editing and brightness boost are deferred.
- **Details:** document information retains real original/encrypted sizes, import/access times, known page count, pin and integrity state. Successful storage, authentication, parsing and rendering are separate checks; none proves an official document genuine.

Import limits remain **100 MiB per PDF, 300 MiB / ten files per batch, one active import and 16 MiB free-space reserve**. Header checks do not establish PDF safety. Native parsing is isolated. Rendering limits are 10,000 pages, page edges up to 14,400 PDF points and bounded render targets. Unsupported or malformed documents remain stored.

## Privacy and persistence

Room schema **v2** (`lastViewedPage`, `previewEnabled`) and all Phase 2/3 records, encrypted fields, ciphertext blobs, Android Keystore keys and preferences remain unchanged in Phase 3.1. No database migration was added.

PDFs, staging and sensitive metadata remain encrypted in backup-excluded private storage. Tink supplies authenticated seekable decryption; Android Keystore retains three separate non-exportable key roles. The isolated renderer receives a read-only proxy descriptor, never keys or unrestricted storage access. No persistent plaintext PDF/thumbnail or external sharing grant is created.

Viewer and private preview windows set FLAG_SECURE before showing pixels, disable supported recent-app screenshots and hide/release content when backgrounded. Protection deliberately remains active for the current Activity after returning, covering exit transitions. Status pills honestly state `"On device"` and planned app-lock/backup controls stay un-simulated until Phase 4. Structural metadata—including sizes, relationships, timestamps, last page and preview preference—remains visible in Room; this is field encryption, not whole-database encryption.

## Structure and documentation

One app module, MVVM, StateFlow and one Navigation Compose host. Phase 3.1 additions and updates:

```text
core/model/Models.kt                              VaultSnapshotIndex O(1) hierarchy/count/recency cache
core/designsystem/tokens/VaultTokens.kt           Visual, stack, shadow, skeleton and VaultMotionTokens
core/designsystem/theme/VaultTheme.kt             Refined palettes, 7 card swatches (+Terracotta) and typography
core/designsystem/components/VaultSurface.kt      VaultSurface, layered contact/ambient shadows & rim highlights
core/designsystem/components/VaultSkeleton.kt     Anti-flicker ContentRevealTransition & layout skeletons
core/designsystem/components/FloatingNavigation.kt FloatingNavigationHost, AnimatedNavigationIndicator, FloatingAddButton
```

No new runtime library or third-party PDF/shadow dependency was added. Important components retain Compose previews.

- [Phase 3.1 report and verification](PHASE_3_1_REPORT.md)
- [Design system](docs/DESIGN_SYSTEM.md), [Motion system](docs/MOTION_SYSTEM.md) and [UX performance](docs/UX_PERFORMANCE.md)
- [Phase 3.1 screenshots](docs/phase3-1-screenshots) and [verification / filmstrips](docs/phase3-1-verification)
- [Rendering architecture](docs/PDF_RENDERING_ARCHITECTURE.md), [Viewer security](docs/VIEWER_SECURITY.md) and [Threat model](docs/SECURITY_THREAT_MODEL.md)
- [Encrypted format](docs/ENCRYPTION_FORMAT.md), [Storage architecture](docs/STORAGE_ARCHITECTURE.md) and [Review checklist](docs/REVIEW_CHECKLIST.md)
- Archived [Phase 1](PHASE_1_REPORT.md), [Phase 2](PHASE_2_REPORT.md) and [Phase 3](PHASE_3_REPORT.md) reports

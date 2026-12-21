# Vault. Phase 2 — version 0.2.0

This phase replaces normal in-memory runtime with persistent, offline, encrypted local document storage while retaining the existing Compose design and navigation. This is a development build for synthetic, replaceable PDFs. Encryption tests do not establish production security.

## Completed implementation

- Room-backed reactive repository, coroutine mutations and asynchronous IO startup; no fictional documents in the normal vault.
- Idempotent first-run initialization of nine empty root categories, four Education collections and B.Tech / Semester Marks Memos. Other Documents remains protected. User modifications and deleted optional defaults are retained.
- Real Storage Access Framework single/multiple PDF pickers, content URI metadata inspection and bounded streaming. No URI-to-filesystem conversion, source mutation or ongoing persisted source grant.
- Organization UI with title, nested destination, in-flow collection creation, color/icon and optional pin. Default destination is Other Documents; default pin is off.
- Dedicated validation for type/header, size, readable streams, revoked access, empty/short/interrupted streams, available storage and bounded batches. Safe errors and real read progress; precommit cancellation and cleanup.
- Independently encrypted private PDFs, per-document Tink keys wrapped by Android Keystore, metadata field AEAD and keyed content fingerprints. Full authenticated staging verification precedes commitment.
- Exact-content duplicate handling, including within a batch; skip, locate and explicit independent copy. Different bytes with the same filename remain separate.
- Persistent rename, move, collection hierarchy/customization, pin/order, access timestamps, theme, layout, sort and motion. Wallet/Library share the same StateFlow snapshot.
- Safe confirmed document deletion and non-empty collection relocation; explicit import/deletion recovery, missing-file statuses and retained orphan ciphertext.
- Real storage statistics and truthful details/verification UI. Real imports never display fictional PDF pages. Page count remains nullable; password/signature status is unknown.
- No app network integration, accounts, analytics, broad storage permission, renderer, authentication or portable backup. Existing floating navigation, detached add button, shared bounds, themes and previews remain.

## Architecture and database

The original single app module and NavHost remain. `VaultApplication` owns IO-scoped initialization; `VaultViewModel` observes the persistent repository and an import coordinator. `VaultRepository` mutations are now suspend functions. `InMemoryVaultRepository` remains an isolated preview/test fixture and supplies existing hierarchy validation for metadata edits. Runtime UI models contain no filesystem paths or URI strings.

Room **schema v1** is exported at `app/schemas/com.vault.data.local.VaultDatabase/1.json`:

| Table | Purpose and principal fields |
| --- | --- |
| vault_control | Singleton initialization marker, encrypted key-check sentinel and theme/layout/motion/sort enums |
| collections | Stable ID, indexed optional parent FK, encrypted name, icon/color/order and timestamps |
| batches | Stable import ID, lifecycle and creation time |
| documents | Stable ID, indexed parent/batch FKs, encrypted text JSON, random unique storage ID, keyed fingerprint, original/encrypted lengths, nullable page count, style/pin/order/times, format/lifecycle/integrity verification |
| recovery_notices | Structural ID and fixed recovery code; no sensitive descriptions |

Foreign keys use RESTRICT. Mutations validate cycles/parents and transact related rows. Snapshot observations use transactional relations. No destructive migration fallback exists. Phase 1 had no persisted database, so there is no older schema to migrate; `MigrationTestHelper` creates/validates exported v1. Future versions need real upgrade migrations and tests.

Four non-sensitive enum preferences share the singleton Room row. This avoids adding a second persistence stack for small existing preferences. Sensitive searches and edit drafts are kept out of saveable state; search operates on decrypted in-memory models without a persistent plaintext index.

## Keys, file format and metadata

Three versioned Keystore aliases (`vault.v1.documents`, `.metadata`, `.fingerprints`) separate wrapping, text protection and duplicate tokens. AES keys are 256-bit GCM, randomized encryption required, provider-generated IVs and non-exportable. The third key is HMAC-SHA256. Keys are not biometric/device-credential gated. Hardware/StrongBox backing is not assumed. There is no hardcoded or exportable fallback key.

Creation is allowed only for an empty first-time vault. Existing data plus missing keys fails closed; the app preserves bytes and shows an unavailable/recovery state. Key-check decryption validates the metadata key. Invalidated and unavailable key errors are handled without resetting storage. Rotation, authenticated key policy and portable recovery remain future work.

Files use a bounded, versioned application envelope: eight-byte `VLT2DOC!` magic, 32-bit version 1, 32-bit bounded wrapped-keyset length, wrapped Tink keyset, then Tink AES256_GCM_HKDF_1MB streaming ciphertext. Keystore wrapping and streaming AAD bind immutable document/storage UUIDs and key version; streaming AAD also binds the exact wrapped blob. Mutable names/parents are excluded. Tink owns segment construction, randomness and derivation; no application-defined chunk nonce algorithm exists.

Collection names and JSON document titles/original filenames/tags are encrypted before Room calls, including default names. Row-specific AAD prevents text substitution between records. SHA-256 is computed while consuming original bytes; only its separately keyed HMAC token persists. Raw digests are transient. File verification drains authenticated decryption into a count/hash and returns after authenticated EOF. No plaintext consumer or persistent plaintext PDF exists.

This is selected-field encryption, not whole-database encryption. Exposed structure includes IDs, default category identifiers, relationships, counts, lengths, timestamps, lifecycle/verification state, card styling, pin/order and within-vault equality tokens. Decrypted text lives in process memory. See [format](docs/ENCRYPTION_FORMAT.md) and [threat model](docs/SECURITY_THREAT_MODEL.md).

## Import, deletion and recovery

Limits are centralized: 100 MiB per document, 300 MiB and ten documents per batch, one active batch and 16 MiB free-space reserve. Reads use a bounded buffer and Tink's 1 MiB streaming segments. Unknown lengths are checked as bytes arrive. Provider-reported lengths are checked for mismatch; metadata and headers are untrusted.

Import reserves encrypted metadata and Importing rows, encrypts private staging files, verifies every file's authenticated digest/length, and resolves duplicates. Finalization marks the batch Committing, atomically renames approved files within the private filesystem, then marks all approved rows and batch Ready in one database transaction. Files and relevant directories are synced. Pending records never appear as completed. The short finalization section is non-cancellable; a crash after Ready preserves the import even if success feedback was not displayed.

Rollback removes only tracked uncommitted files/rows. It refuses to compensate a Ready batch. Startup retries incomplete batches and deletion tombstones. Deletion records intent and removes the wallet pin before deleting bytes and the row. Missing committed files retain records; verification failure preserves ciphertext. Orphans are quarantined and reported. Reconciliation is repeatable and never silently resets the vault. These mechanisms bridge database/filesystem commit gaps; they do not assume the two are one atomic storage system.

Recovery notices remain visible, with retry for unavailable initialization. Quarantine currently has no restore/export UI and does not guarantee recovery from database or key loss. Original keys and immutable identity are necessary. Flash deletion is not forensic erasure.

Storage lives in backup-excluded app-private `noBackupFilesDir/vault` with `documents`, `staging`, `quarantine` and Room files. Android backup/transfer exclusions are retained. Metrics use logical encrypted lengths (including staging/quarantine), committed original lengths, database/WAL/SHM sizes and StatFs immediately available bytes; filesystem allocation overhead is excluded.

## Dependencies

The verified Phase 1 AGP 9.5.3 / Gradle 9.9.4 / Kotlin 2.5.0 / Compose BOM 2026.12.00 UI stack is retained. Additions:

| Dependency | Version | Purpose |
| --- | --- | --- |
| Room runtime/ktx/compiler/testing | 2.8.5 | Persistence, generated DAO and schema tests |
| KSP2 | 2.3.15 | Compatible Room processing with built-in Kotlin |
| Tink Android | 1.24.0 | Established bounded Streaming AEAD |
| Serialization BOM | 1.8.1 | Align core/JSON transitives for Room migration tests; fixes observed binary mismatch |
| UI Automator (test only) | 2.4.1 | Real system-picker interaction |

No new third-party UI, PDF renderer or backend library. The test-only DocumentsProvider and its synthetic assets are absent from app APKs. UI Automator's instrumentation APK brings INTERNET/REORDER_TASKS permissions for tooling; neither is in the app. Debug tooling exports Compose PreviewActivity; release exports only the launcher Activity. Room service/startup provider are non-exported; the profile-installer receiver is removed. [Merged manifest audit](docs/phase2-verification/manifest-audit.txt).

## Verification

Verification used a complete JDK 17, SDK Platform 37.1 / Build-Tools 37.0.0 and isolated x86_64 Google APIs emulators. API 35 ran Android 15 at 1080×1920, 420dpi with 2 GiB RAM; API 37 ran Android 17 with the installed 16 KiB-page Google APIs image and 4 GiB RAM. Both ran in airplane mode. These are emulators, not physical-device/OEM certification.

| Check | Actual result |
| --- | --- |
| assembleDebug / assembleRelease | Passed; installable debug and unsigned release APKs generated |
| testDebugUnitTest | **24 passed**, zero failures/errors/skips |
| lintDebug | Passed, zero errors and one NewerVersionAvailable advisory for deliberately aligned serialization BOM 1.8.1 |
| lintRelease | Passed, no issues |
| API 35 full instrumentation suite | **36 passed**, zero failures/errors/skips |
| API 37 full instrumentation suite | **36 passed**, zero failures/errors/skips |
| API 35 real-picker journey with normal animations | **1 passed**; separate direct instrumentation invocation with all three animation scales at 1 |
| Merged app manifests | No INTERNET or broad storage permissions in either app variant |
| API 26 runtime | Not verified: no installed API 26 image/device |

Each 36-test run comprises seven preserved isolated demo/UI journeys, 20 real Keystore/Room storage tests, one schema validation, two saved-state privacy tests, four real-picker journeys and two streaming/limit benchmarks. The 24 JVM tests cover hierarchy/document behavior. They are not added to the per-device count. No test uses fake cryptography to claim a real Keystore result.

Storage cases include byte-preserving round trips, randomized ciphertext/IVs, authentication failure/tampering, wrong keys, swapped immutable identity, truncation/bounded headers/version rejection, missing keys, marker privacy including tags, safe metadata operations, foreign keys/rollback, idempotent defaults, duplicate behavior, source disappearance, injected read/cancel/space failures, every enumerated import/deletion boundary, missing files and retained orphans. Marker scans include database sidecars and synthetic saved-state Parcel checks in UTF-8/UTF-16; their finite scope is a limitation.

Baseline evidence is retained separately; a baseline mock import test exposed touch/IME timing. The same seven meaningful journeys remain covered with reliable semantic actions. An initial full Phase 2 run passed 33/36: three native picker tests assumed the AOSP package while the fresh Google image used `com.google.android.documentsui`. Selectors now support both variants and wait for the multiple-selection action. The final full suites above pass. Earlier failed-run evidence remains and is not counted as success. Kotlin also reports advisory unused Boolean-return warnings for test semantic callbacks; no build errors result.

Evidence: [build/unit/lint log](docs/phase2-verification/build-unit-lint.log), [JVM XML](docs/phase2-verification/unit-tests.xml), [API 35 XML](docs/phase2-verification/full-final-api35.xml), [API 37 XML](docs/phase2-verification/full-final-api37.xml), [debug lint](docs/phase2-verification/lint-debug.txt), [release lint](docs/phase2-verification/lint-release.txt).

### Measured synthetic streaming behavior

API 35 full final run, wall-clock milliseconds from instrumented `System.nanoTime`. Import times include staged authenticated verification and commit; repeat verification is separate. This is one warm emulator run, not a distribution, peak-memory profile or physical-device performance guarantee.

| Synthetic input | Original bytes | Import + verification | Repeat verification |
| --- | ---: | ---: | ---: |
| One-page PDF | 459 | 34 ms | 8 ms |
| Genuine five-page fixture | 911 | 36 ms | 12 ms |
| Approximately 10 MiB | 10,486,217 | 145 ms | 59 ms |
| Approximately 50 MiB | 52,429,257 | 512 ms | 236 ms |
| Near 100 MiB limit | 104,857,036 | 956 ms | 472 ms |

Importing another 95 small synthetic documents to reach 100 took 1,863 ms; reopening retained all 100 and search succeeded. Unknown-length over-limit input and file/batch caps also passed. The large PDFs use generated valid content-stream whitespace without allocating a whole large fixture in RAM. Source and encryption buffers are bounded; peak heap and long-run descriptor/memory leakage were not profiled. [Raw benchmark measurements](docs/phase2-verification/benchmarks-api35-final.txt).

### Normal UI and persistence review

Normal runtime empty launch, light/dark appearance, floating navigation, Library/Education, native picker, organization, duplicate locate, progress/cancel and real document information/verification were exercised and captured from the running app. All screenshots use synthetic content; Phase 1 fictional screenshots remain archived separately. After a real picker import, the instrumentation APK/source provider was uninstalled. Vault was force-stopped and relaunched, and the synthetic PDF was found and authenticated. The whole API 35 emulator was then rebooted: the source provider remained absent, airplane mode remained enabled, the same document authenticated, and the ciphertext SHA-256 remained unchanged across both restarts. This checks source independence and real process/device restart separately from injected crash-boundary tests. [Restart evidence](docs/phase2-verification/restart-check.txt).

A real imported document was pinned through its action sheet, expanded in Wallet, opened into details with normal animations and returned to the expanded card. Wallet/Library were reviewed at **320dp width and 1.5× text**; navigation labels and the detached add action remained accessible. Content remains scrollable at increased text size. Light/dark screenshots and measured storage/loss-warning settings were captured. Temporary emulator display settings were restored after review. Full TalkBack, landscape/tablet, three-button navigation and broad OEM testing remain manual follow-ups, not claimed passes.

Selected actual screenshots: [empty light Wallet](docs/phase2-screenshots/wallet-empty-light.png), [empty dark Wallet](docs/phase2-screenshots/wallet-empty-dark.png), [Library](docs/phase2-screenshots/library-dark.png), [Education](docs/phase2-screenshots/education-dark.png), [picker](docs/phase2-screenshots/system-picker.png), [organization](docs/phase2-screenshots/import-organize-dark.png), [duplicate review](docs/phase2-screenshots/duplicate-review-dark.png), [live progress](docs/phase2-screenshots/import-progress-dark.png), [real details](docs/phase2-screenshots/document-details-dark.png), [after reboot](docs/phase2-screenshots/after-reboot-verification.png), [expanded card](docs/phase2-screenshots/card-expanded-dark.png), [narrow large-text Wallet](docs/phase2-screenshots/wallet-narrow-large-text.png), [light Settings](docs/phase2-screenshots/settings-light.png), [storage usage](docs/phase2-screenshots/storage-usage-light.png).

### Build artifacts

- Installable debug APK: `app/build/outputs/apk/debug/app-debug.apk` — 15,716,966 bytes.
- Unsigned release APK: `app/build/outputs/apk/release/app-release-unsigned.apk` — 11,033,490 bytes.
- [Exact SHA-256 values](docs/phase2-verification/apk-checksums.txt). Both declare version 0.2.0 / code 2.

The requested in-scope storage/import screens are implemented. API 26 runtime, physical devices, signed-PDF fixture behavior, exhaustive hardware-key failure states, full accessibility review and physical power-loss durability remain unverified as detailed below. No production-security or complete-device-coverage claim is made.

## Files created and modified

New main files: `VaultApplication.kt`; `core/common/VaultFailure.kt`; `core/security/{KeyManager,MetadataCrypto,DocumentCrypto}.kt`; `core/designsystem/components/MemoryTextField.kt`; `data/local/{VaultDatabase,DefaultCollections}.kt`; `data/storage/DocumentStorage.kt`; `data/repository/PersistentVaultRepository.kt`; `feature/adddocument/{ContentUriSource,ImportModels,ImportValidation,PdfImportCoordinator}.kt`; `feature/document/DocumentDetailScreen.kt`. The old fictional import is retained as `DemoImportScreen.kt`.

Modified integration files: `MainActivity.kt`, `Models.kt`, `VaultRepository.kt`, `InMemoryVaultRepository.kt`, `VaultViewModel.kt`, `VaultApp.kt`, common/document/preview components, collection/import/library/wallet/settings screens, application manifest, Gradle scripts/catalog/properties. Existing design tokens, palette and navigation structure remain.

New tests: storage harness/synthetic provider/fixtures, `EncryptedStorageTest`, `SchemaReadinessTest`, `SensitiveStateTest`, `StreamingBenchmarkTest`, `RealPickerJourneyTest` and exported schema. Existing 24 JVM tests now exercise suspend mutations; seven original UI journeys use isolated in-memory dependencies. New docs: this report, storage/threat/format notes, verification evidence and Phase 2 screenshots. README updated; Phase 1 report and screenshots preserved.

## Limits and next phases

- Development build only. No independent security review, user authentication, portable backup, recents/screenshot protection, secure deletion guarantee or compromised-OS protection. Key/device/app-data loss can be permanent.
- Header/MIME checks do not prove structural PDF safety, authenticity, legal validity, password status or signature status. Password-protected and five-page synthetic fixture bytes are tested without parsing. A digitally signed fixture has not been exercised.
- No real PDF renderer, thumbnails, zoom, external sharing or printing. Real documents use truthful details and authenticated verification; fictional viewer remains isolated demo/preview material.
- Crash-boundary tests inject process-death-like Errors and reopen storage. These are separate from actual whole-process/reboot checks; they are not a claim of physical power-loss coverage.
- Byte-marker privacy scans are finite synthetic evidence, not a proof against all leaks, heap inspection or filesystem remanence. Keys are real Android Keystore objects in integration tests; hardware backing/StrongBox and broad OEM behavior are not certified.
- Permanent invalidation and temporary hardware unavailability have typed failure handling but require broader physical-device verification. No silent replacement keys are used over existing data.
- API 26 runtime is unavailable in the installed emulator images. API 35 and target-level results must be read from the final results below; compilation/minSdk alone is not runtime verification.
- Search/sorting and snapshots are in memory; 100-document behavior is tested, very large libraries are unmeasured. Storage checks cannot prevent all disk failures or provider stalls. Batch finalization intentionally completes once begun.
- Recovery quarantine needs a deliberate review workflow. It cannot reconstruct lost keys or missing immutable DB identity. No recovery promise replaces keeping source originals.

Phase 3 should introduce a native PDF renderer behind an authenticated all-file consumption boundary, bounded private plaintext lifetime and explicit parsing errors; retain opaque password/signature content and avoid external fallback. Add real migrations when schema changes, user-visible recovery review, larger/OEM/API26 testing and independent security review. Later authentication needs planned key policy/rotation and lock lifecycle integration; portable backups need independent recoverable key material rather than exporting original Keystore keys.

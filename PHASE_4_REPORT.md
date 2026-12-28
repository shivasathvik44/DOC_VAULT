# Vault 0.4.0 — Phase 4

Version 0.4.0 / code 5 implements application authentication and revocable local sessions on the existing wallet. Cross-runtime verification and its remaining limits are recorded below. This is a development build for synthetic documents, not an independently assessed production security release.

## Phase 4A audit and corrections

The preserved 3.1 source/APKs and independent [audit](PHASE_4A_AUDIT.md) precede authentication implementation. Git history was unavailable; comparison used archived source hashes and a preserved source archive. No user changes were reset.

Two confirmed medium defects were corrected: the floating indicator mixed physical coordinates with RTL-relative placement, and the snapshot index retained quadratic ancestry/path data in deep trees. The RTL assertion fails on the saved 3.1 APK and passes after correction. Breadcrumbs are now cycle-safe, on demand, with a 32-entry cache; ID/parent/count/pin/recent indexes stay eager. Mutation consistency and a 10,000-level construction check were added. The audit approved Phase 4B after the baseline and corrections passed API35 regression verification.

The premium card stack, independent add button, floating island, hierarchy, skeletons, import organization and isolated PDF pipeline are retained. Recently added remains limited to three unpinned documents. No unrelated product redesign was introduced.

## Authentication and application authorization

- Official AndroidX Biometric 1.4.0, strong biometrics and Android screen-lock credentials. API30+ uses supported combined/credential-only prompts; API26–29 uses strong biometrics and explicit Keyguard confirmation. No custom credential form or weak-biometric fallback.
- Missing secure authentication fails closed to setup-required UI and Android security settings. The gate contains no document counts, titles, previews, search or navigation island.
- Process-scoped synchronized state machine, immutable request IDs, outstanding-native-prompt reservation, stale-callback rejection and foreground-only grant. No authorization survives process death or comes from a saved preference.
- Session-generation permits gate repository entry, suspend/stream checkpoints, source access and delivery. An old repository cannot borrow a new session. Locked access does not initialize Room or decrypt metadata.
- Structural root gate removes private composition. Session-owned ViewModelStore and navigation saveable registry live only in RAM. Rotation retains context under the same valid session; full lock discards it and returns to Wallet after authentication.
- Immediate default auto-lock, optional 30-second/one-minute/five-minute background grace, monotonic deadlines, process-scoped expiry, screen-off/manual revocation and top-resumed activity handling for Overview/multi-window. No foreground inactivity timer interrupts reading.
- Backgrounding closes leases, proxy sources/threads, bindings, pipes and renderer sessions even during grace. Bitmap, snapshot/index, name, import and navigation ownership is dropped at full lock. Binding creation and closure are coordinated; pending binds cancel on revocation.
- Picker results wait as opaque bounded URI selections in Activity RAM. They require authentication and explicit Continue import before metadata inspection or import. Manual lock/screen-off discard them; lost grants/recreation fail safely to reselection.
- Functional security settings, mandatory app lock, current method availability, timeout and Lock Vault now. Timeout changes require proof within 30 seconds or a new OS prompt. Backup/restore remains unavailable.
- FLAG_SECURE before composition, explicit Overview suppression on API33+, untrusted obscured/partially obscured Activity touches rejected, and obscured-touch filtering on PDF-password, security-preference and reusable confirmation dialog views. Legitimate accessibility services are not disabled. Debug tooling PreviewActivity is removed as an alternative entry point.

## Data and encryption preservation

Room schema remains v2; encrypted document format remains v1. No destructive migration, alias replacement, re-encryption, HMAC migration, credential storage or portable backup was added. KeyManager, metadata crypto and document crypto retain their previous key/file policy. Existing encrypted files remain byte-for-byte intact across the verified upgrade.

**Existing data keys are not user-authentication-bound.** This phase implements application-enforced access, not cryptographic per-use biometric protection of the original keys. The [future key strategy](docs/KEY_AUTHORIZATION_STRATEGY.md) defers irreversible migration until independently recoverable portable backup, rollback and invalidation handling are reviewed.

Already-entered non-cancellable import/deletion finalization may finish internally after lock to preserve consistency. It cannot publish private completion into a revoked session. Precommit streaming cancels/rolls back, and retirement removes uncommitted prepared batches. File-check cancellation propagates without misclassifying healthy files as corrupt.

## Integration corrections found during testing

The implementation was corrected for deterministic cancellation cleanup before returning from authenticated source acquisition, rotation capture before child disposal, retained reading position, stale test repository references after picker locking, real credential IME Back behavior, API37's Compose credential keypad and a Kotlin/D8 labeled-return bytecode failure. Failed/interrupted attempts are retained in `docs/phase4-verification/`; they are not counted as successful runs. Existing assertions were adapted to revoked ownership and safe Wallet return rather than bypassing the production boundary.

## Actual verification

| Check | Actual result |
|---|---|
| Preserved 3.1 debug/release/unit/lint baseline | Successful; cached unit reports, six debug/five release warnings |
| Unchanged 3.1 API35 baseline | 70 passed, 178.3s |
| Corrected audit API35 | 71 passed, 152.504s |
| JVM including coordinator/hierarchy/operations | 44 passed |
| API35 final full regression | 81 passed, 4 explicitly skipped, 106.222s; 85 total |
| API35 focused lifecycle/picker/cancel cleanup | 8 passed, 26.626s |
| Genuine API35 credential/cancel/wrong PIN/upgrade | Passed, 18.308s |
| Genuine API35 enrolled emulator fingerprint | Passed, 2.762s; emulator simulation, not a physical fingerprint |
| Genuine API35 screen-off and separate app gate | Passed, 14.439s |
| Final APK API35 genuine biometric + screen-off repeat | 2 passed, 17.373s; stock runner, real Android prompt |
| API35 process death from genuinely unlocked normal app | New PID starts locked; no private titles; cold Activity launch 827ms |
| API35 protected wallet and lock captures | Private screenshot region fully black in both; FLAG_SECURE never disabled |
| API37 no configured credential | Setup-required gate verified; existing private fixture hidden |
| API37 genuine system authentication | 2 passed, 1 explicitly skipped (unenrolled biometric), 31.647s |
| API37 final full regression | 81 passed, 4 explicitly skipped, 121.350s; 85 total |
| API35 + API37 normal-app Overview | Checked-in out-of-process script passed on both; fresh unlock required on return, task captures retained |
| Final debug/release/unit/lint | Successful, 2m30s; 44 JVM tests passed; no lint errors, six debug/five release warnings |

API37 instrumentation keeps the target Activity resumed while Overview is focused, and its controller requires explicitly restoring the stopped task. Its in-process native case therefore drives CREATED/RESUMED, restores the same task using test-only shell permissions, and still asserts the original permit is revoked and private UI stays absent. Real Overview behavior is checked independently in the normal app by `scripts/verify_phase4_overview.py`, with genuine Android PIN verification, Launcher focus and a required fresh unlock on return. This distinction and failed harness attempts are retained rather than counted as passing end-to-end Overview tests. Native screenshot artifacts are exported from the target UID's cache and removed; no privacy flags are disabled.

Each final regression run has 81 passing cases and four deliberate skips: three real-system authentication methods run separately, and the seed method intended only for the preserved 3.1 upgrade installation. The final API35 physical card-tap test explicitly scrolls clear of the floating controls and waits for its expanded action; its open/return/privacy assertions remain intact. API37’s full regression preceded the final lock-screen system-bar contrast adjustment; final build/lint and API35 cover that adjustment.

Real-OS tests use a separate stock-runner APK; regression tests use a double confined to androidTest. The normal APK has no fake authenticator, synthetic PIN, unlock intent or bypass switch. The Gradle property selects the test runner only. Test harness permissions/providers do not ship in the application.

Actual upgrade procedure installs the saved 3.1 APK, imports a synthetic five-page PDF, creates nested collections, pins/reverses order and sets dark/list/reduced-motion preferences, then installs 4.0 in place without clearing data. Verification compares existing IDs/relationships, original wallet ordering, theme/layout, all original ciphertext hashes and aliases; it authenticates original PDF bytes and renders a real page after genuine Android unlock. API35 preserves old entries even when later regression tests add new documents. API37 uses an independently seeded fixture before its real-system checks.

Single-run debug observations, not production benchmarks: final API35 manual lock to absent private tree 101ms; renderer revocation 2ms; eight double-authenticated application session cycles 1,168ms with FD count 133→134 and post-cycle PSS 165,490KiB (`api35-verified-metrics.txt`, PID4941). API35 credential start-to-repository 5,002ms includes system prompt/input time. API37 observed 277ms from authorized session to prepared repository and 670ms to Wallet visibility; one credential interaction took 5,143ms including Android input time. Source index construction before correction was 42/260ms at 1,000/3,000 levels; after correction 1/3/12ms at 1,000/3,000/10,000. Do not infer Android frame-rate improvements or physical-device performance from these JVM observations. The same final API35 debug run recorded Wallet→Library/Library→Settings/Settings→Wallet wall times of 116.3/114.6/99.9ms and nine rapid switches in 815.7ms. Sparse FrameMetrics samples were classified as janky by the existing benchmark; these emulator/instrumentation measurements do not establish smooth physical-device frame pacing. Existing navigation/rendering evidence is retained separately.

## Files and architecture

One feature-oriented app module remains. `core/auth/SessionCoordinator.kt`, `AndroidAuthenticator.kt` and `AuthGate.kt` own authority, official authentication and root composition. MainActivity handles lifecycle/system interactions; VaultApplication owns generation-specific repository/UI lifetime. PersistentVaultRepository, secure sources and PdfRenderSession enforce the same permit. ViewModels/import coordination drop private state; Settings activates real policy.

[Changed/new source inventory](docs/phase4-verification/changed-files.txt) compares against the preserved 3.1 archive; some retained UI files have formatting-only changes. Reports, README, authentication/session/key-strategy docs and the threat model were added/updated. The checked-in Overview verifier refuses physical-device serials and uses only the documented synthetic emulator credential. The only new declared runtime dependency is stable AndroidX Biometric 1.4.0 (with official transitive support libraries). Existing AGP/Kotlin/Compose/Room/Tink versions, min SDK26 and target SDK37 remain.

## Limitations and Phase 5

No physical device, API26 runtime, physical fingerprint/face hardware, broad OEM/120Hz/low-RAM matrix or independent security assessment is claimed. Exhaustive real hardware lockout, enrollment/credential-removal, accessibility-overlay and multi-window combinations remain unverified. API37 biometric enrollment is not yet verified; the strong biometric path is verified on API35's emulator. Managed/GPU/kernel remnants and arbitrary blocking provider/native work cannot be guaranteed instantly erased/preempted. OS enforcement of screenshots/Overview may vary; external cameras and compromised OS/processes are outside the boundary.

Pending selections may be discarded by Activity recreation/process death; reselection is safe. Import organization drafts and precommit work are discarded on loss of access, including configuration/background transitions; completed atomic imports are preserved and the user is directed to check Library. Resuming a valid grace session refreshes the repository snapshot. Release output is unsigned. No OCR, sharing, printing, online account, analytics, cloud sync or portable backup was added. Device/key loss remains potentially irreversible. Phase 5 should implement independently recoverable portable encrypted backup/restore and test interrupted recovery before any authentication-bound key migration. Do not store irreplaceable or real sensitive material until broader review and device validation.

## Artifacts

- [Installable debug APK](artifacts/phase4/Vault-0.4.0-debug.apk)
- [Unsigned release APK](artifacts/phase4/Vault-0.4.0-release-unsigned.apk)
- [SHA-256 checksums](artifacts/phase4/SHA256SUMS.txt)
- [API35 normal-app Overview capture](docs/phase4-verification/normal-app-overview-api35.png) and [API37 capture](docs/phase4-verification/normal-app-overview-api37.png) — the Vault task is redacted, not a fabricated UI screenshot.
- [Actual synthetic enrollment screen](docs/phase4-verification/screenshots/emulator-fingerprint-enrolled-api35.png)
- [Protected-capture measurements](docs/phase4-verification/screenshot-privacy-api35.json)

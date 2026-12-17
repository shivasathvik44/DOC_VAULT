# Phase 1 implementation report

Date: 30 December 2026  
Application: **Vault.** (`com.vault.prototype`)  
Version: `0.1.0-prototype`

## Outcome

A native Kotlin/Jetpack Compose application has been implemented in the previously empty workspace. The debug application builds, launches on an API 35 emulator, and passes **24 repository tests, seven device UI journeys and Android lint with zero issues**.

This is a fictional, in-memory prototype. It does not store PDFs, render actual PDFs, encrypt documents, authenticate users or create backups. It is not suitable for sensitive documents or production use.

## Features implemented

- Central light/dark design system, system-theme preference, typography, spacing/radius/size/motion tokens and original vector-like outline icons.
- Edge-to-edge activity, inset-aware layouts, theme-aware system bars and a content viewport clear of floating controls.
- Floating navigation island with exactly Wallet, Library and Settings. A detached rightmost add button has press feedback, rotation, haptics and a four-action sheet. Navigation is hidden in import and viewer destinations.
- Pinned-only Wallet with a lazy overlapping card stack, expansion/collapse, fictional inline previews, long-press actions, accessible reorder controls, unpinning and an empty state.
- Stable shared-bounds transitions from wallet cards and Library document items to the first preview page; natural return to the preserved navigation entry and scroll position.
- Global mock search across document titles, tags, collection paths and collection names.
- Adaptive grid/list Library with session layout preference, custom/name sorting, document and subcollection counts, and reusable nested browsing with scrollable breadcrumbs.
- All nine top-level defaults, including Other Documents. Education contains B.Tech, 12th / Intermediate, 10th / SSC and Other Education. B.Tech contains its certificates and a collection of eight semester samples.
- Single and three-PDF mock selection flows with titles, nested destination selection, collection creation, card colour/icon customization, optional pinning, validation and dismissible success feedback. Unpinned import and Other Documents are the defaults.
- Document open, rename, move, pin/unpin, information and confirmed deletion, synchronized across all screens.
- Collection creation, nested creation, rename, icon/colour editing, safe moves and deletion. Non-empty collection removal atomically moves direct documents and subcollections to Other Documents without deleting nested contents.
- Immersive fictional viewer with page count, vertical page scrolling, 100–250% zoom controls, horizontal panning when zoomed, document actions, information and full-screen viewing. Back exits full screen before leaving the viewer.
- Settings for theme, layout and reduced motion; clearly planned security rows; accurate no-file-storage information; unavailable backup/recovery rows; version and privacy information.
- Semantic descriptions and selected states, 48dp minimum controls, large-font simplification, stable lazy keys, preserved per-destination UI state, and important Compose previews.

## Architecture decisions

The project remains one application module with feature-oriented packages. Kotlin is built into AGP; the separate Compose compiler plugin matches Kotlin's version. Dependency versions are centralized in the version catalog, and Compose artifacts are aligned by the stable BOM.

`VaultRepository` defines the state and mutation contract. `InMemoryVaultRepository` owns an immutable `VaultSnapshot` inside a `StateFlow`; a lock makes each mutation atomic. `VaultViewModel` coordinates commands and user feedback. Rendering stays in reusable Compose components and feature screens.

Stable string IDs and parent collection IDs define the hierarchy. Descendant traversal is iterative. Collection moves reject cycles; invalid operations do not partially mutate state. Other Documents remains a protected top-level fallback. Wallet ordering is independent of collection organization. The repository unit tests include 100-level nesting.

A **single Navigation Compose host** contains the top-level destinations and a nested Library graph. Saved back-stack state preserves Library depth and each destination's saveable search/scroll state. This design resolved a real device-test failure caused by a separately hoisted nested navigation controller.

The document transition uses stable `SharedTransitionLayout`/`sharedBounds` APIs. Card expansion is a deliberate first step, followed by Open preview. No delayed auto-navigation is used. Reduced motion bypasses shared bounds and shortens app-controlled animation timings to zero; Compose follows the device animation scale as well.

The mock repository uses synchronous in-memory commands. A future persistent implementation should introduce suspend/IO commands while retaining the reactive state contract. No additional domain-use-case wrappers, DI framework, image library, icon library or PDF dependency were necessary for this phase.

No UI model exposes a local path or file handle. No accounts, server, cloud sync, analytics, advertising or network code were introduced. Android backup and device transfer are explicitly excluded. The merged debug manifest has **no INTERNET or storage permission**; AndroidX supplies one app-specific signature permission for non-exported dynamic receivers.

## Dependencies and toolchain

| Component | Pinned version |
| --- | --- |
| Android Gradle Plugin | 9.5.3 |
| Gradle wrapper | 9.9.4, distribution checksum pinned |
| Kotlin / Compose compiler | 2.5.0 |
| Compose BOM | 2026.12.00 |
| Compose UI / Foundation / Animation, resolved by BOM | 1.13.1 |
| Material 3, resolved by BOM | 1.5.0 |
| AndroidX Core | 1.20.0 |
| Activity Compose | 1.13.1 |
| Lifecycle Compose / ViewModel | 2.11.1 |
| Navigation Compose | 2.10.2 |
| Kotlin Coroutines Android | 1.11.0 |
| JUnit | 4.13.2 |
| AndroidX test runner / test extension | 1.7.0 / 1.3.0 |
| Compile SDK / build tools | 37.1 / 37.0.0 |
| Minimum / target SDK | 26 / 37 |
| Verification JDK | Temurin 17.0.20.1 |

Only stable runtime dependencies are used. Material bottom-sheet APIs carry their normal API opt-in annotation; no alpha or beta dependency was added for effects. A temporary formatter was used during authoring and is not an application dependency.

Version selection and compatibility references: [AGP 9.5 release notes](https://developer.android.com/build/releases/agp-9-5-0-release-notes), [Compose BOM](https://developer.android.com/develop/ui/compose/bom), [Kotlin Gradle compatibility](https://kotlinlang.org/docs/gradle-configure-project.html), [Navigation releases](https://developer.android.com/jetpack/androidx/releases/navigation), [Lifecycle releases](https://developer.android.com/jetpack/androidx/releases/lifecycle), [Activity releases](https://developer.android.com/jetpack/androidx/releases/activity), [Gradle 9.9.4](https://docs.gradle.org/9.9.4/release-notes.html). The pinned combination was verified by the actual build and tests below.

## Build and verification results

Final verification commands:

```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
./gradlew :app:connectedDebugAndroidTest
```

Executed with a complete JDK 17, SDK Platform 37.1 and the isolated `emulator-5580` API 35 x86_64 device. Both commands completed successfully. Instrumented tests used disabled system animations to avoid timing variability involving the IME and sheets; this is now configured through `testOptions.animationsDisabled`. Normal-animation flows were also exercised during actual-screen capture.

| Check | Observed result |
| --- | --- |
| Debug APK | Built successfully |
| Launch | `am start -W` returned Status: ok; application rendered |
| Repository unit tests | 24 passed, zero failed/skipped |
| Instrumented Compose tests | 7 passed, zero failed/skipped |
| Android lint | Zero errors and zero warnings |
| Merged manifest | No INTERNET or storage permissions |
| Visual capture | Actual application screens, including 320dp / 1.5× text, saved under docs/screenshots |

Evidence is retained in [the build log](docs/verification/build-and-tests.log), [unit test XML](docs/verification/unit-tests.xml), [device test XML](docs/verification/device-tests.xml), [lint XML](docs/verification/lint.xml) and [manifest permission inspection](docs/verification/manifest-permissions.txt). Full generated HTML reports are also under `app/build/reports/`.

The seven UI journeys cover card expansion/viewer return, honest settings and theme changes, single mock import, rename/move/pin synchronization, Education nesting and tab restoration, search/pinning of an unpinned document, and creation of a custom collection containing another collection.

The 24 repository tests cover default structure, import defaults and batch atomicity, stable IDs, rename validation, moves, pin idempotence, wallet order validation, access timestamps, deletion, cycle prevention, missing parents, deep nesting, non-empty deletion, safe relocation, the Other Documents fallback, customization, search and preference updates.

Earlier verification found and resolved: a broken cached JDK wrapper, the need for SDK 37.1 with the current Compose release, stale SDK paths in a Gradle daemon, compiler diagnostics, nested-controller lifetime errors, dark-theme text inheritance, backup lint findings, feedback covering a search-result touch target, and a clipped navigation label at 320dp / 1.5× text. A newer software-only emulator crashed before boot; the final device tests used the installed older emulator with KVM acceleration. These failed attempts are not counted as successful verification.

APK: `app/build/outputs/apk/debug/app-debug.apk`  
SHA-256: `ed4acac0edd82cdd923e1433c650353aa536874d391fdb5dac0a04d83cf4063f`

## Known limitations and incomplete interactions

- PDF selection is simulated with one sample or a fixed three-document batch. No device picker or PDF bytes are accessed.
- All document content is fictional Compose artwork. No official card, certificate, personal number, signature or real identity is reproduced.
- Edits and preferences last for the active process. Activity recreation retains the ViewModel and saveable UI state; process death restores the fictional seed data.
- Wallet reordering uses explicit earlier/later buttons. Drag reordering is not implemented.
- Viewer zoom uses controls and horizontal scrolling. Pinch gestures, text selection, sharing, printing and real PDF rendering are not implemented.
- The app's Reduced motion preference controls its coordinated animations. Standard Material sheets continue to follow device animation settings.
- App lock, biometric unlock, automatic lock, screenshot protection, recent-app hiding, encryption and backup/recovery are planned. Their settings do not simulate active protection.
- Actual PDF storage usage is zero; file sizes in document information are explicitly sample metadata.
- Text is currently English and primarily defined in Compose. Localization extraction is future work.
- Instrumentation with animations enabled showed intermittent IME/sheet timing failures. The reproducible automated suite disables device animations; normal-animation behavior is covered by manual screen capture rather than a fully automated animation test.
- API 35 was used for device verification. API 26 and API 37 runtime behavior, a full device matrix, manual TalkBack/Switch Access audits and performance benchmarks are not claimed as tested.
- Very deep data hierarchies are unit tested; exhaustive visual testing at extreme depth and extreme font scales remains future validation work.

All requested Phase 1 destinations have interactive implementations. Planned security/storage/backup features remain intentionally unavailable, and document pages remain the required fictional preview surfaces.

## Next-phase integration points

1. Replace the in-memory repository with Room-backed metadata and coroutine-based IO commands. Preserve IDs, parent constraints, atomic operations and StateFlow observations; add migration and process-restoration tests.
2. Introduce a private document source/storage boundary. Connect Android's Storage Access Framework to actual PDF selection without exposing filesystem paths or requesting broad storage access.
3. Add Android Keystore key management and encrypted file storage through a separately reviewed storage implementation. Define key lifecycle, failure recovery and threat assumptions before accepting sensitive documents.
4. Introduce app lock and biometric authentication as a navigation gate. Authentication destinations should hide floating controls. Implement screenshot/recents behavior only when it can be represented truthfully in Settings.
5. Replace `DocumentPreview`'s fictional body with a native PDF renderer using bounded page caching, lifecycle-aware cleanup and large-document testing. Retain the current shared-bounds and viewer navigation contracts.
6. Add reviewed encrypted export/restore flows with recovery and corruption tests, then activate the currently unavailable settings.
7. Expand API/device, font, assistive-technology, rotation, offline and performance testing. Benchmark large wallet stacks and large nested libraries before optimizing or adding drag/pinch interactions.

## Files created and modified

The workspace was empty. Every implementation and documentation file listed below was created for this phase; no unrelated application functionality was changed. Generated build outputs, local SDK tooling, caches and `local.properties` are excluded from portable source control by `.gitignore`.

- `.gitignore`
- `PHASE_1_REPORT.md`
- `README.md`
- `app/build.gradle.kts`
- `app/src/androidTest/java/com/vault/VaultJourneyTest.kt`
- `app/src/main/AndroidManifest.xml`
- `app/src/main/java/com/vault/MainActivity.kt`
- `app/src/main/java/com/vault/core/designsystem/animation/DocumentTransition.kt`
- `app/src/main/java/com/vault/core/designsystem/components/CategoryPicker.kt`
- `app/src/main/java/com/vault/core/designsystem/components/CommonComponents.kt`
- `app/src/main/java/com/vault/core/designsystem/components/DocumentActionMenu.kt`
- `app/src/main/java/com/vault/core/designsystem/components/DocumentComponents.kt`
- `app/src/main/java/com/vault/core/designsystem/components/DocumentPreview.kt`
- `app/src/main/java/com/vault/core/designsystem/components/FloatingNavigation.kt`
- `app/src/main/java/com/vault/core/designsystem/components/QuickActionSheet.kt`
- `app/src/main/java/com/vault/core/designsystem/components/VaultIcon.kt`
- `app/src/main/java/com/vault/core/designsystem/components/VaultPreviews.kt`
- `app/src/main/java/com/vault/core/designsystem/theme/VaultTheme.kt`
- `app/src/main/java/com/vault/core/designsystem/tokens/VaultTokens.kt`
- `app/src/main/java/com/vault/core/model/Models.kt`
- `app/src/main/java/com/vault/core/navigation/VaultApp.kt`
- `app/src/main/java/com/vault/core/navigation/VaultViewModel.kt`
- `app/src/main/java/com/vault/data/mock/InMemoryVaultRepository.kt`
- `app/src/main/java/com/vault/data/mock/SampleData.kt`
- `app/src/main/java/com/vault/domain/repository/VaultRepository.kt`
- `app/src/main/java/com/vault/feature/adddocument/AddDocumentScreen.kt`
- `app/src/main/java/com/vault/feature/collection/CollectionEditor.kt`
- `app/src/main/java/com/vault/feature/document/DocumentViewerScreen.kt`
- `app/src/main/java/com/vault/feature/library/LibraryScreen.kt`
- `app/src/main/java/com/vault/feature/settings/SettingsScreen.kt`
- `app/src/main/java/com/vault/feature/wallet/WalletScreen.kt`
- `app/src/main/res/drawable/ic_vault.xml`
- `app/src/main/res/values/strings.xml`
- `app/src/main/res/values/themes.xml`
- `app/src/main/res/xml/data_extraction_rules.xml`
- `app/src/test/java/com/vault/InMemoryVaultRepositoryTest.kt`
- `build.gradle.kts`
- `docs/DESIGN_SYSTEM.md`
- `docs/REVIEW_CHECKLIST.md`
- `docs/screenshots/btech-dark.png`
- `docs/screenshots/card-expanded-dark.png`
- `docs/screenshots/education-dark.png`
- `docs/screenshots/import-dark.png`
- `docs/screenshots/library-dark.png`
- `docs/screenshots/quick-actions-dark.png`
- `docs/screenshots/settings-dark.png`
- `docs/screenshots/viewer-dark.png`
- `docs/screenshots/wallet-dark.png`
- `docs/screenshots/wallet-light.png`
- `docs/screenshots/wallet-narrow-large-text.png`
- `docs/verification/build-and-tests.log`
- `docs/verification/device-tests.xml`
- `docs/verification/lint.xml`
- `docs/verification/manifest-permissions.txt`
- `docs/verification/unit-tests.xml`
- `gradle.properties`
- `gradle/libs.versions.toml`
- `gradle/wrapper/gradle-wrapper.jar`
- `gradle/wrapper/gradle-wrapper.properties`
- `gradlew`
- `gradlew.bat`
- `settings.gradle.kts`

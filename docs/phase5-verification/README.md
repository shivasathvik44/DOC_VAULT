# Phase 5 verification evidence

Read the [Phase 5 report](../../PHASE_5_REPORT.md) for outcomes and limitations. This directory retains successful runs and intermediate failures; a filename alone does not indicate a passing check.

| Evidence | Files |
|---|---|
| Fresh preserved 0.4.0 baseline | `baseline-build.log`, `baseline-unit-tests/`, `baseline-api35.txt/xml`, `baseline-api35-metrics.txt`, `baseline-*-ui.xml` |
| Final build, 44 fresh JVM tests, lint | `final-reference-build-test-lint.log`, `unit-tests/`, `final-lint-*.xml`, `lint-summary.json` |
| Final test-only configuration rebuild | `final-stock-test-build.log`, `final-default-test-build.log`; normal APK hashes remained identical |
| Final full normal-app/default-runner regressions | `regression-api35-final-tuned.txt/xml`, `regression-api37-final.txt/xml`, `api35-final-tuned-metrics.txt`, `api37-final-metrics.txt` |
| Genuine system authentication / in-place upgrades | `upgrade-seed-api*.txt`, `upgrade-before-api*.json`, `system-auth-upgrade-api*.txt/xml`, `native-upgrade*-metrics.txt`; final API35 fingerprint/screen-off rerun in `system-auth-api35-final.txt/xml` |
| External Overview privacy, normal app | `normal-app-overview-api35.json/png`, `normal-app-overview-api37.json/png`; genuine Android PIN, no instrumentation/bypass |
| Normal app, genuine PIN, normal motion, no recording | `normal-profile-api35-system-motion/summary.json` and raw frame data; earlier `normal-profile-api35/` inherited Reduced and is distinct |
| Source/build integration preservation | `security-source-preservation.json`, `final-manifest-audit.json`, `normal-apk-marker-audit.json`, `changed-files.txt`, `contrast.json` |
| Targeted geometry/search/loading fixes | `final-focused-ui-api35.txt`, `card-continuity-before-api35.txt`, `card-continuity-after-api35.txt/xml`, `loading-navigation-before-api35.txt` and intermediate build/test logs |

The default test runner substitutes the Application/authenticator only in androidTest. Genuine-system tests use the separate stock-runner APK and normal Application. Five assumptions in the default full suite deliberately skip these three system tests and two old-version seeds. The 0.4.0 seed ran separately before each actual install-r upgrade. API37 has no enrolled fingerprint, so its stock-runner fingerprint case is a separate explicit skip; API35's enrolled sensor passed.

The external Overview checks are separate from instrumented lifecycle probes. The normal window remains secure throughout. App-surface comparisons/recordings are in `../phase5-comparisons/`, `../phase5-visual/` and `../phase5-motion/`; they come from the separate in-memory synthetic capture application. Reference frames are in `../phase5-reference/`. No real personal document is captured.

All device evidence uses task-owned headless emulators, not the attached physical device. API35 uses 4KiB pages; API37 uses a 16KiB image. Native OS credentials and synthetic upgrade records remain on these disposable AVDs for reproduction. Test APKs and old source/APKs are retained locally under `.build-tools/`, outside the normal application source sets. The release artifact is unsigned; no physical-device or API26 runtime result is implied.

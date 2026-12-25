# Phase 3 verification evidence

Final outcomes are in [PHASE_3_REPORT.md](../../PHASE_3_REPORT.md).

- `baseline-build.log` / `baseline-device35.log`: unchanged Phase 2 baseline (24 JVM / 36 device tests).
- `final-build.log`, `unit-tests.xml`, `lint-debug.txt`, `lint-release.txt`: final builds/checks.
- `full-final-api35` and `full-final-api37` logs/XML: 60/60 device tests on each runtime. XML summaries parse direct runner status bundles; raw logs are authoritative.
- `normal-animation-api35` log/XML: two final viewing/return/preview journeys with system animation scales at 1.
- `native-wallet-drag-api35.log`: earlier native-clock drag activation/drop/accessibility proof; also included in both final full suites.
- `upgrade-before` / `upgrade-after` and `upgrade-result.txt`: actual v1→v2 APK upgrade snapshots and final unchanged-ciphertext/native-viewer proof. Metadata snapshots contain synthetic encrypted records, not encryption keys.
- `upgraded-viewer-hierarchy.json`: actual original Phase 2 fixture is renderer-ready with five pages; ordinary secure-window screenshots intentionally hide its pixels.
- `privacy-audit.json`: finite current private-file/log marker audit.
- `performance-api35.txt`, `performance-api37.txt`, `performance-summary.csv`: actual measurements. API37 raw log includes an earlier run; CSV selects final records with native high-water metrics.
- `manifest-apk-audit.txt`: permissions, isolation flags, absence of PDF fixtures in app APKs, sizes and SHA-256.
- `device-api35.txt`, `device-api37.txt`: API/page-size/display/offline settings.
- `fixture-generation.txt`: locally generated synthetic fixtures including AES protection and a self-signed detached-CMS signature. No application signature-validation claim.

Other `first`, `focused`, `drag` and `interrupted` artifacts preserve intermediate/failed diagnostics. They are not substituted for final passes. `initial-protected-error.png` is the initial failed-open screenshot blocked by secure-window policy; final screenshot evidence is separate.

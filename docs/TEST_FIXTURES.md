# Synthetic PDF fixture provenance

All files under `app/src/androidTest/assets` are replaceable synthetic test inputs, packaged only in the instrumentation APK. No real government credentials or personal information are used. App APK exclusion is audited separately.

- `synthetic-multipage.pdf` and `synthetic-password.pdf` are preserved Phase 2 assets; their protected bytes are treated opaquely in the original storage tests.
- `synthetic-viewer.pdf` is a locally generated five-page reportlab document with mixed portrait/landscape dimensions, synthetic text and restrained colors.
- `synthetic-scanned.pdf` contains six deterministic locally generated noise images embedded as image-based pages; no camera or external image input.
- `synthetic-unusual.pdf` has a 20,000-point page edge to exercise the rendering dimension guard.
- `synthetic-viewer-password.pdf` is the five-page synthetic source encrypted with the explicitly selected test password `VaultSynthetic-Only-123` using pypdf AES-256. This public fixture password is not an app credential and appears only in tests/tooling.
- `synthetic-signed.pdf` has a genuine detached-CMS signature generated with an ephemeral self-signed OpenSSL test certificate. Host CMS verification succeeded, then ephemeral signing keys were removed. Device tests verify complete unchanged original bytes after rendering, not signature/legal validity.
- Large approximately 10/50/100 MiB PDFs are generated as bounded streams by SyntheticPdf; no giant committed source fixture or complete in-memory production import is required.

Current committed fixture sizes and SHA-256:

- `synthetic-multipage.pdf` — 911 bytes; `f97b9a1ddcbe8cc4ed13191bfd80ab2a4cc0f095ce5287ac3a219a441be0365e`
- `synthetic-password.pdf` — 1641 bytes; `4c9c292ddbed5314daa82fe2ade3412dceb0d5c9dde9687c40730f9daee20c28`
- `synthetic-scanned.pdf` — 24313156 bytes; `a58c658270c39a0dc284a34f8cf98b96696e3b1e942e2f76e850535810e9b3bf`
- `synthetic-signed.pdf` — 33806 bytes; `33502948d3232efbc1b1e1f6bac93618bf9bf1cff7ed56976c664d001749c7c1`
- `synthetic-unusual.pdf` — 1360 bytes; `524cd17f64c733c692c8fb6aa8939f48a6cafc1e29896ef38c375bd4b50bf9a6`
- `synthetic-viewer-password.pdf` — 5706 bytes; `8e2cc92b7c8c220a90cadb5e32404fbc0cd6f6323cd114ae36f39a872ef5e5c3`
- `synthetic-viewer.pdf` — 5227 bytes; `729b80db144752c190b2748374070ff034d2cab1ec3e8d6b8e1bf3ca0cc83b02`

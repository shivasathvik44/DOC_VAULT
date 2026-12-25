# Phase 3 rendering architecture

Decision before integration: preserve Phase 2 Tink AES256_GCM_HKDF_1MB envelopes and keys. Installed Tink 1.24.0 exposes `StreamingAead.newSeekableDecryptingChannel(SeekableByteChannel, byte[])`. A bounded ordinary channel view skips the application envelope; cryptographic random access remains entirely Tink's responsibility.

Acquire a committed-record read lease and open one read-only ciphertext file descriptor under repository coordination. Deletion is refused while a lease is active. Validate its envelope and immutable identity, decrypt the entire stream into a digest, and compare original length plus keyed fingerprint before exposing any descriptor to PDF parsing. Verification and random reads use the same open inode, identity and Tink channel. A read-only Android StorageManager proxy descriptor provides seekability without plaintext disk files. Reads continue authenticated decryption; callback failures revoke access and return EIO. No ordinary pipe is used as PDF input.

Bind a non-exported isolated service and pass only that specific proxy descriptor. Native PdfRenderer parsing/page rendering run there; keys, database and ciphertext paths remain in the main process. Serialize native operations and keep one page open. Transfer bounded raw pixels through an anonymous pipe descriptor, rather than Binder bitmap parcels or PNG decoding in the main process. Only small bounded metadata crosses ordinary Binder. Kill the isolated session process after unbinding to discard parser state and handle stalled native work.

Limit individual render targets to 4 megapixels, maximum edge 4096, and page count to 10,000. Main-process page cache budget is 16 MiB with at most three visible/adjacent entries; one active render target is additional. Cropped viewport rendering at zoom avoids unbounded full-page allocations. These are allocation bounds, not measured peak RSS; device measurements are recorded separately.

Android API 35+ LoadParams accepts a transient password. Older runtimes use the legacy constructor and report protected PDFs as unsupported when SecurityException occurs; no unreviewed PDF library or in-process fallback. Even API 35 SecurityException cannot reliably distinguish a wrong password from every unsupported security scheme, so messages must say so.

Viewer window FLAG_SECURE must be set before displaying pixels. On background/route disposal, hide pages immediately, drop bitmap/password references, close active pipes, revoke the proxy and release its lease, and unbind the isolated service. Reopening performs fresh complete verification. Page position and non-sensitive appearance enums may persist; passwords and pixels never enter saved state. Optional crop editor and brightness are deferred if they threaten these boundaries.

Research: [PdfRenderer isolation and seekability](https://developer.android.com/reference/android/graphics/pdf/PdfRenderer), [StorageManager proxy descriptors](https://developer.android.com/reference/android/os/storage/StorageManager), [LoadParams](https://developer.android.com/reference/android/graphics/pdf/LoadParams.Builder), [Tink streaming](https://developers.google.com/tink/streaming-aead). Subsequent verification passed on API 35 and API 37 (including its 16 KiB-page image); API 26 runtime remains unavailable. See PHASE_3_REPORT.md for actual counts and limits.


## Verified implementation notes

Schema v2 adds lastViewedPage and previewEnabled through an additive migration; format/key version remains v1. Native API 35+ passwords are verified with a known-password AES-256 fixture. A genuinely signed synthetic fixture retains every original byte after rendering; no signature-validity feature is implemented. Full suites pass 60 cases on each tested runtime.

Native calls remain synchronous inside the isolated process. Off-screen requests cancel their coroutine/pipe work at available boundaries; Back/background revokes access and unbinds/terminates that parser session rather than promising arbitrary native-operation interruption. Measured native high-water RSS near the import limit exceeds the bitmap budget substantially. Total process memory, physical-device behavior and API26 require further review.

The opt-in cover is first-page, expanded-card-only and memory-backed. Password-protected covers and custom crop/page editing are deferred. Viewer protection remains enabled for the current Activity through return transitions. The first page appears through a readiness-driven fade after actual authenticated rendering, without a fixed navigation delay.

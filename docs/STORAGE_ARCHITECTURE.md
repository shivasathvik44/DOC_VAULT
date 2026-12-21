# Phase 2 storage architecture

The existing Compose screens, single navigation host, `VaultSnapshot` and repository contract remain. Normal runtime uses a Room repository; the in-memory repository and fictional pages remain isolated preview/test fixtures.

Implementation decisions (verification is recorded separately in PHASE_2_REPORT.md):

- Room 2.8.5 with KSP2, schema exports and a v1 migration-test foundation. Phase 1 had no persisted database; future versions require explicit migrations. No destructive fallback. Preferences live in the same singleton Room control row: they contain only theme, layout, sort and motion enums, and this avoids a second persistence dependency.
- Database, document staging, final documents and quarantine live below `noBackupFilesDir/vault`. Android backup and transfer exclusions remain in place.
- Collection names and document title/original filename/tags are AES-256-GCM encrypted fields. Search and name sorting operate on decrypted in-memory models. No plaintext search index exists.
- Exact-content SHA-256 is calculated during bounded streaming, then represented persistently by a separately keyed Keystore HMAC-SHA256 token. Raw hashes are not stored.
- Google Tink Streaming AEAD, AES256_GCM_HKDF_1MB, handles large-file encryption. Fresh per-file keysets are wrapped by a non-exportable Android Keystore AES-GCM key. Metadata and fingerprints use separate Keystore aliases. No app-defined segment/nonce construction is used.
- Per-document maximum: 100 MiB. Per-batch maximum: 300 MiB and 10 documents. One import runs at a time. Unknown provider lengths are bounded by bytes actually consumed; known lengths are checked for unexpected termination.
- Import lifecycle: reserve encrypted metadata rows → encrypt staging files → authenticate/hash every staged file → resolve duplicates → mark committing → rename all approved files → atomically mark the approved batch ready. Only ready or explicitly unavailable committed records enter the UI.
- A crash before the ready transaction rolls back only the tracked, uncommitted batch. Interrupted deletions use database tombstones. Missing committed files retain their records and show an unavailable status. Unreferenced encrypted files are retained in quarantine rather than silently discarded.
- Finalization is a non-cancellable boundary. Startup reconciliation is idempotent. Database/filesystem atomicity is not assumed: explicit lifecycle rows bridge the consistency window.
- Key loss never causes replacement keys, database reset or deletion of existing encrypted content. The vault becomes unavailable with a recovery explanation.

There is no rendering or plaintext export API in Phase 2. Verification drains authenticated decryption into a digest and exposes the result only after end-of-stream authentication succeeds. Phase 3 must preserve that boundary when introducing rendering.

References: [Tink large-file guidance](https://developers.google.com/tink/encrypt-large-files-or-data-streams), [Room releases](https://developer.android.com/jetpack/androidx/releases/room).

## Lifecycle and operational boundaries

The `VaultControl` singleton owns initialization and non-sensitive enum preferences. Collections use indexed parent foreign keys with RESTRICT. Documents reference both their parent collection and import batch. Sensitive values are encrypted before DAO calls; related changes use Room transactions. The exported v1 schema is authoritative. Room preferences intentionally avoid an additional DataStore dependency for four enum values.

Storage uses random canonical UUID filenames. Promotion is an atomic rename within the private filesystem; file data and relevant directories are fsynced. This does not turn two separate persistence systems into one atomic transaction. Import states and startup reconciliation cover the gap. A crash after the Ready transaction preserves the batch even if completion feedback did not reach the UI. Controlled precommit cancellation removes owned uncommitted files; finalization is a short non-cancellable section.

Deletion first writes a Deleting tombstone and updates wallet positions, then deletes ciphertext, then removes its row. Startup retries unfinished deletion. A missing committed file keeps its record. Integrity failures preserve bytes and surface a status. Recovery notices remain visible. Unreferenced ciphertext is moved to quarantine for review; no recovery UI or guarantee is provided, and decrypting it still requires original keys and immutable database identity.

Provider URI grants are used only for the import read and are never persisted. Losing a selection before commitment requires reselecting. Completed files are independent of source providers. Sensitive edits/search text stay in memory and are excluded from Compose saveable state; structural navigation IDs and scroll state may be saved.

Storage statistics sum logical encrypted file lengths (including staging/quarantine), original committed lengths and database/WAL/SHM lengths. Filesystem allocation overhead is excluded. Available bytes use StatFs immediately available space, not a promise that imports will succeed. IO errors remain possible after preflight checks.

See [Phase 2 report](../PHASE_2_REPORT.md) for measured verification rather than interpreting architecture notes as guarantees.

## Phase 3 extension

Room v2 adds only lastViewedPage and previewEnabled via explicit MIGRATION_1_2; v1 export is preserved. Encrypted files and keys remain format v1. A cancellation-safe read lease pins one opened ciphertext source and blocks deletion until released. Fresh complete authentication precedes every native open; Tink authenticated seekable reads then back a read-only Android proxy descriptor. No plaintext disk file/export was introduced. See [rendering architecture](PDF_RENDERING_ARCHITECTURE.md). Phase 2 implementation/history above remains applicable to import and deletion recovery.

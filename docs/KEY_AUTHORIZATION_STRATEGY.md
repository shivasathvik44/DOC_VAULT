# Future key authorization strategy — proposal only

Phase 5 scope decision: portable backup and recovery are deferred indefinitely. The conditions below are prerequisites for a possible future reviewed migration, not a scheduled or approved implementation.

No key migration is implemented in Phase 4. Existing document-wrapping, metadata and HMAC keys remain non-exportable Android Keystore keys without user-authentication requirements. The application authentication gate enforces application authorization; it would not retroactively make these keys authentication-bound. No new cosmetic key should be presented as protecting the existing vault.

Prerequisite: independent portable encrypted backup and recovery, restore testing, documented recovery-key custody and a reviewed rollback procedure. Until then, do not delete or replace existing aliases, change fingerprints or rewrite document bytes.

A future design should version key policy independently from document format. Evaluate authenticated wrapping of document keysets and protected metadata key access, preserving authenticated original PDF bytes. Metadata and duplicate-token keys need explicit migration policies; protecting only a document wrapper leaves metadata and equality-token operations outside that boundary. HMAC changes require versioned tokens and controlled duplicate lookup during coexistence. Authentication timeout/per-use constraints must match streaming and renderer lifetimes and Android runtime support.

Use explicit staged migration records, an immutable manifest of expected IDs, atomic per-record completion and restartable verification. Keep old keys and old ciphertext until independently verified recovery and all-record verification succeed. Never overwrite the sole decryptable copy. Handle process death at every staging, promotion and database commit boundary. Rollback must select a coherent key/metadata/token generation, not combine partially migrated representations. Storage requirements and insufficient-space behavior must be defined before migration begins.

Credential removal and biometric enrollment can invalidate authentication-bound keys. Test actual invalidation policy across API26 and later devices, strong biometrics and credential fallback. Treat invalidation as recovery-required; never silently replace an alias over existing data. Hardware-backed or StrongBox support is optional and must be checked rather than promised. Unsupported hardware must not trigger an undocumented downgrade.

Review rotation, credential changes, enrollment changes, interrupted migration, old-version rollback and restore to another device using synthetic vaults. A portable backup must use an independent recovery mechanism rather than assume device-bound Keystore keys transfer. Independent security assessment is required before making an irreversible policy change.

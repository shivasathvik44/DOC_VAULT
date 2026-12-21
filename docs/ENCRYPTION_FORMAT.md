# Encrypted document format v1

The file is an application envelope around an established Tink Streaming AEAD format. It is not a new cipher or segment/nonce construction.

Binary layout, big endian:

1. Eight ASCII bytes: `VLT2DOC!`.
2. Format version: 32-bit integer `1`.
3. Wrapped-keyset length: 32-bit integer, accepted range 1–8192.
4. Tink encrypted keyset protobuf, exactly that length.
5. Tink AES256_GCM_HKDF_1MB streaming ciphertext through authenticated EOF.

Every document receives a fresh Tink keyset. The keyset is wrapped using Android Keystore AES-256-GCM. Wrapping associated data is `vault.document.v1/<document UUID>/<storage UUID>/key-v1`; streaming associated data is that UTF-8 sequence followed by the exact wrapped-keyset bytes. These values bind immutable identity, format/key version and keyset. Renaming and moving do not require re-encrypting PDF bytes.

The Keystore AEAD blob is version byte 1, a provider-generated 12-byte IV, then AES-GCM ciphertext with a 128-bit authentication tag. It is bounded to 65536 bytes; it only wraps small keysets or metadata. The application never supplies an encryption IV. Tink generates streaming randomness and handles its reviewed segment construction internally.

Metadata uses a separate Keystore AES-GCM key and context AAD `vault.metadata.v1/<record type>/<record ID>`. Collection names and JSON document title/original filename/tags are encrypted before Room insertion. Raw SHA-256 digests stay transient in memory; persisted duplicate tokens are HMAC-SHA256 using a third non-exportable Keystore key.

Import authenticates the complete staged file and compares its decrypted SHA-256 and length with the original streaming result before finalization. Verification returns only a digest/count after authenticated EOF; no plaintext stream or file is exposed to UI, a renderer or external application. Phase 3 must retain this all-file verification boundary before delivering bytes to a consumer.

Unsupported versions, oversized headers, changed identity, wrong keys, truncation and authentication failure are errors. Existing files are retained when verification fails. Structural PDF validation and authenticity/signature validation are outside Phase 2.

The three Keystore aliases have versioned document-wrap, metadata and fingerprint roles. They are not user-authentication-gated in this phase. Hardware backing is not assumed. Losing the original keys makes these files unrecoverable; this format is not a portable backup format.

Reference: [Tink large-file guidance](https://developers.google.com/tink/encrypt-large-files-or-data-streams).

## Phase 3 authenticated consumption

The envelope/key format is unchanged. The new access boundary authenticates the entire source and compares length/HMAC before returning a seekable capability. Subsequent random access remains Tink-authenticated, through an ordinary offset channel view on the same open ciphertext inode. A repository lease prevents normal application deletion while in use. Only a read-only plaintext proxy descriptor reaches the isolated renderer; no keys, unauthenticated streams or persistent plaintext files are passed to it. The earlier digest-only verifier remains available for explicit integrity checks.

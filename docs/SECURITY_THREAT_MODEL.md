# Vault threat model — Phase 4

Development build: use synthetic, replaceable PDFs only. Encryption does not make the application production-secure.

The intended protection is at-rest confidentiality and authenticated file integrity when private storage is copied without usable Android Keystore keys. All persistent PDF representations, including staging, are encrypted. Sensitive text is encrypted before it reaches Room, its journal or WAL. Separate key roles protect metadata, document keysets and duplicate tokens.

Structural metadata remains visible: random IDs, parent relationships, counts, sizes, timestamps, lifecycle state, card styling and pin/order state. Default category IDs can reveal default organizational types. Keyed duplicate tokens reveal equality within this vault. The database as a whole is not encrypted.

Android authentication now gates the entire private application. Cold launches require a new process-only session. Manual lock, screen-off and expired background grace revoke application authorization, discard private navigation/cache ownership and close PDF capabilities. Repository access and delivery require the same current permit; stale UI results and callbacks cannot revive a revoked generation. This reduces casual unauthorized access on an otherwise unlocked phone and accidental exposure through stale routes, Overview and screenshots.

FLAG_SECURE is set before Activity composition; supported Overview suppression is enabled on API33+. Private UI is removed at pause regardless of grace, and native reading resources close. These controls depend on the OS/display and do not guarantee all OEM/external-display behavior. Trusted accessibility inspection can still observe foreground content; obscured touch filtering does not claim to block malicious accessibility services. No independent security assessment or hardware-backed/StrongBox guarantee is implied.

The app does not protect against rooted/compromised operating systems, a hooked or compromised application process, memory inspection, external cameras or all malicious accessibility services. Application-enforced session access is separate from cryptographically user-authentication-bound data keys. Managed objects, bitmap backing and GPU/kernel buffers cannot be guaranteed forensically erased.

Keystore keys are non-exportable and do not require per-use user authentication. Missing, invalidated, unavailable or unsupported keys fail closed without regenerating keys over existing content. Clearing app data, uninstalling, key loss or losing the device may make every imported document irrecoverable. No portable backup exists.

Provider metadata and streams are untrusted. A recognizable PDF header is a type check, not structural parsing, malware detection, password detection or signature validation. Password protection is preserved as opaque bytes; its status is unknown. Vault does not establish document authenticity or legal validity.

No file contents, names, raw exceptions, keys, raw content hashes or URI strings may be logged. Sensitive editable text and searches are memory-only rather than saved-state fields. UI fixtures and captured evidence use synthetic material only.

Private backup-excluded storage and explicit Android backup rules reduce accidental transfer. Flash deletion is not forensic secure erasure. An independent security review and broader device testing remain necessary before storing sensitive or irreplaceable files.

## Native rendering boundary

Every opening authenticates the complete original length and keyed fingerprint before native parsing. A stable opened-inode lease coordinates deletion, and the same Tink seekable channel supplies authenticated reads through a read-only StorageManager proxy. Parsing/rendering runs in a non-exported isolated UID. Only this document descriptor and a transient password enter that process. Keys, storage paths and the database do not. Bounded raw pixel rows return over an anonymous pipe, avoiding large Binder bitmap payloads or image-file decoders in the main process.

The isolated native process can see this one document's plaintext and could misrender it if compromised. Isolation narrows access, not proof of PDF safety or authenticity. Native parser allocations can exceed the RAM bitmap-cache budget; demanding documents may fail safely. No persistent plaintext PDF/image cache or external reader fallback exists. Bitmap, kernel proxy and GPU buffers remain transient memory exposure, without guaranteed forensic erasure.

PDF passwords are operation-scoped, never persisted or logged. Native API 35+ uses LoadParams. Older engines report unsupported protection; extension backports are not enabled without runtime verification. Native SecurityException cannot always separate wrong passwords and unsupported schemes. Managed String copies cannot be reliably erased. The original password protection and signed bytes are never rewritten.

Last page and preview opt-in are additional visible structural database fields. Abstract cards remain default. First-page previews are optional, expanded-card-only, memory-backed and subject to the same secure-window/background rules. Protected-PDF covers, crop editing and portable image caching are not implemented.

Read [viewer security](VIEWER_SECURITY.md), [rendering architecture](PDF_RENDERING_ARCHITECTURE.md) and [Phase 3 evidence](../PHASE_3_REPORT.md) for implementation details, actual measurements and unverified coverage.

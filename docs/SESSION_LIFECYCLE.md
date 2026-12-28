# Session lifecycle — Phase 4

| Event | Authorization and UI | Resource behavior |
|---|---|---|
| Cold launch/process death/reboot | Locked; no repository initialization or private route restoration | No permit survives the process |
| Current genuine OS success | New generation, initially foreground only | Repository prepares asynchronously; real loading skeleton only after authentication |
| Cancel/error/stale callback | Locked; no new permit | Old request cannot deliver into a newer generation |
| Activity pause/top-activity loss | Private tree absent, commands denied | Leases/proxies/renderers/pipes and bitmap-cache references released |
| Configuration recreation | Same valid process session can resume RAM navigation | Viewer must freshly authenticate the PDF and recreate its renderer |
| Stop, default timeout | Immediately revoked | Snapshots, names, imports, UI ownership discarded; uncommitted batch retired |
| Stop with grace | Authorization suspended; UI hidden | PDF resources still close; deadline uses elapsed realtime |
| Return before grace expires | Same valid session; RAM context can resume | No old renderer/proxy may be reused |
| Return after expiry | Locked, next unlock starts Wallet | Old permit cannot be revived |
| Manual lock/screen-off | Immediate revocation regardless of grace | No private result delivery; new OS authentication required |

Supported grace options are immediately (default), 30 seconds, one minute and five minutes. A process-scoped coroutine schedules expiry, and foreground transition checks the monotonic deadline again. Activity callbacks also schedule/check prompt expiry. No foreground inactivity timer interrupts reading. OS authentication is exempted only while its current request is outstanding, bounded to two minutes; success cannot unlock while backgrounded. Screen-off/manual lock cancel that request.

The Activity listens for screen-off while alive. If destroyed while stopped, private UI/resources are already absent and the process expiry job remains; a new Activity checks the OS keyguard/interactive state before showing anything private. A cold process remains locked regardless.

User-leave hints cover Home/Overview; focus regain resumes only an interactive, device-unlocked foreground. Own dialog/keyboard focus loss is not used as a broad background trigger.

The native document picker has no authorization exemption. Opening it normally locks immediately. Its result is held as a bounded, opaque URI selection in Activity RAM for up to five minutes, without reading filenames. After successful authentication the user explicitly selects Continue import. No metadata/import is processed while locked. Manual lock/screen-off discard selections. Lost provider access fails safely; process death or Activity recreation may discard a pending picker selection and require reselection. No persisted URI grant is taken. Organization drafts/precommit work are cancelled and cleared on pause; a valid grace resume refreshes the repository to show any atomic completion. Configuration changes can therefore require selecting an import again.

RAM-only session saveable state preserves configuration changes but never enters the Activity's persisted bundle. Full revocation drops the owner and its ViewModelStore. ViewModel cleanup may be posted to main when expiry runs on IO; permit invalidation and resource revocation happen first. No forensic erasure of managed/GPU memory is promised.

Import precommit work checks authorization at streaming checkpoints and during verification. An already-entered atomic commit/delete completion may finish internally after lock; it cannot publish private state or successful completion into the revoked session. Retirement waits on the repository mutex before closing Room and removes prepared uncommitted batches. The next repository waits for retirement before reconciliation.

Actual tested cases, timing observations, failures retained and unavailable coverage belong in [Phase 4 report](../PHASE_4_REPORT.md), not inferred from this lifecycle table.

API37 native authentication and normal-app Overview are verified separately: instrumentation holds the target resumed during Overview, so the instrumented case explicitly drives stop/resume and restores the owned task. The checked-in external verifier exercises the actual normal-app transition without instrumentation or an authenticator double.

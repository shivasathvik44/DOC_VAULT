# Vault motion system — Phase 5

Motion is centralized in `VaultMotionTokens` and tuned against [125ms reference sequences](phase5-reference/ANALYSIS.md). Timing estimates describe the reference, not exact source parameters or a claim of pixel-perfect reproduction.

| Interaction | Spec | Behavior |
|---|---|---|
| Press | 90ms; card 0.985, add 0.93 | Immediate restrained compression |
| Search expand/collapse | 260ms, `(0.2,0,0,1)` easing | One right-anchored surface changes width; wordmark fades; icon remains connected; field gets focus |
| Card expansion / collapse | 360ms / 300ms | Coordinated content reveal, inset and selected overlap; neighboring cards retain stack geometry |
| Card reveal | 180ms opacity within animated height | One selected ID; interrupted selection redirects existing transitions |
| Destination entrance / exit | 200ms / 110ms; scale 0.98→1 | Indicator responds independently; no artificial loading delay |
| Navigation highlight | spring damping 0.88, stiffness 430 | One continuously mounted indicator follows measured physical coordinates; interruption starts from current position |
| Skeleton reveal | 180ms; scale 0.98→1 | 110ms anti-flicker before genuine loading placeholders; ready data is never held |
| Nested collections | 200ms, ±width/14 + fade | Restrained hierarchy cue |
| Shared document bounds | 360ms | Existing authenticated viewer route and return continuity retained |
| Add rotation / drag lift | existing springs | Plus rotates 45° for the sheet; drag increases scale/shadow and z-order |

The fixed header stays outside each screen's lazy scroll viewport. Search state is separate from list state, so results do not overwrite the original scroll position. Closing restores the captured browse anchor only after the native IME is hidden, avoiding inset-driven scroll clamping. Close/Back clear and collapse; menu-driven keyboard dismissal preserves the active query. A real editor is used, not a cosmetic search animation.

Wallet geometry and action visibility share the same expansion/collapse durations. `MutableTransitionState` reports actual settled visibility before exact-overflow scrolling; no guessed delay is used to wait for expansion. Only the expanded card loses overlap. Constant minimum sizing and removal of conditional spacers prevent first-frame height discontinuities, verified against a failing earlier APK. Lazy placement animation is used for drag mode, avoiding a second placement spring fighting normal expansion geometry. Collapsing and switching cards preserve stable IDs/order.

Drag remains a genuine long-press gesture with lift, pointer following, edge scrolling, animated neighboring placement and one persistence update on drop. Accessible earlier/later controls remain. Cancel restores draft order without a write. Inactive cards have no continuous animation.

The shared navigation shell stays mounted while destination content changes. The navigation graph is installed immediately; loading placeholders live inside each destination, so a tap during initial metadata loading has a valid route and its selection survives Ready. The public theme hint keeps the lock/loading canvas continuous until private preferences arrive. A 200ms horizontal visibility transition keeps the add button at the right edge while the island expands into or yields its space; its gap participates in the same transition. Reduced motion snaps this layout change. One absolute-positioned `Animatable` indicator travels between measured bounds and works in RTL. Already-ready destinations reveal directly. Skeletons represent unavailable content and use restrained neutral pulse (950ms reverse, opacity 0.48–0.86); no per-tab fake delay was introduced.

In-app Reduced motion snaps transitions and stops the skeleton pulse. Compose's system motion duration scale governs ordinary animations; zero system scale is supported. Authentication revocation and private resource cleanup are independent of animation completion. Full lock structurally removes the private subtree immediately, including outgoing search/card/viewer transitions.

Actual normal-animation recordings/frame strips come from the separate `com.vault.visual` synthetic application with all Android animation scales set to 1.0. Its controlled skeleton-release scene is a visual component test, not a measured repository load. The completed reveal was recaptured on API37 with a settled-state tail; primary interactions use API35. Real storage/authentication/renderer regressions run in the normal application. See [Phase 5 report](../PHASE_5_REPORT.md) for achieved timing, frame measurements and limitations.

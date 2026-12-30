# Reference analysis — before implementation

The exact local file `Screencast From 2026-12-31 03-14-20.mp4` was inspected through FFmpeg-extracted frames and 125ms motion sequences. It is 494×974, 18.0248s, with variable frame timestamps. `source.json` records stream metadata and SHA-256. No audio is needed for this visual task.

The stable demonstration canvas is approximately x38–464, y33–953 (426×920). The surrounding black presentation background, rounded device clipping and final desktop zoom-out are not application design requirements. The overview samples one frame per second. Card, navigation and search strips sample eight frames per second; frame order is left-to-right, top-to-bottom.

| Element | Reference observation, relative to the canvas | Native starting point |
|---|---|---|
| Horizontal gutter | about 22px / 426px = 5.2% | 20dp; 14dp on narrow windows |
| Wordmark | bold, about 36px high; compact subtitle immediately below | existing 34sp wordmark, 13sp supporting text |
| Header | remains above scrolling content; right circular search about 54px | fixed shared header, accessible 48dp search target |
| Search | circle grows from right to pill, wordmark fades; expansion approximately 250–375ms | 260ms coordinated width/shape/fade; focus and native IME |
| Cards | full width about 382px (90% canvas); subtly narrower rear cards | full content width; 2.5dp capped inset steps |
| Card strip | category above title, no repeated pin/type icons | readable 82dp exposure, 116dp last-card minimum |
| Expanded card | about 190–210px high, metadata then two compact pill actions | truthful PDF/page/size metadata, Show document + Details |
| Card motion | selected surface persists; neighboring cards retain overlap; switch settles in roughly 300–450ms | coordinated 360ms expansion / 300ms collapse; one expanded ID |
| Depth | soft contact shadow above overlap, broad low-alpha ambient shadow, thin highlight | bounded filled shadow bands; no bitmap blur |
| Recent rows | small colored tile, light rounded row; about 64px tall | 60dp minimum, one concise metadata line |
| Floating shell | pill about 300px, detached add about 70px, gap about 14px | 66dp island, 64dp add, 12dp gap; 48dp targets |
| Indicator | one travelling sage surface; starts before screen reveal | retain measured absolute-coordinate spring and RTL fix |
| Destinations | soft opacity/scale reveal, brief neutral skeletons | genuine loading only; retained 110ms anti-flicker; 0.98→1 scale |
| Library | two columns of softly colored collection tiles | existing reusable hierarchy, counts and accessible context menus |
| Settings | small heading, separate soft rows, short text | compact groups, preserve real security controls |

Estimated timing ranges come from adjacent 125ms frames, not exact source animation parameters. Search contains no typed query in the supplied video; functional result behavior must come from Vault's actual repository.

Deliberate deviations: Android status/navigation insets, 48dp touch targets, larger system fonts, all nine existing root categories and arbitrary user collections; real PDF/page/size metadata instead of masked identifiers; Details instead of unsupported Share. No fake loading delays, expiry reminders or backup controls. Dark theme is a designed equivalent because the reference only demonstrates light. Secure-window capture stays enabled in the normal app; visual evidence will use a separate application ID with an in-memory synthetic UI only.

This analysis establishes the initial implementation targets. Final comparisons and noticeable deviations belong in PHASE_5_REPORT.md; these observations alone do not establish achieved fidelity.

## Tuning from actual side-by-side captures

The first matched-aspect comparisons are preserved under `docs/phase5-verification/pre-tuning-comparisons/`. They showed undersized brand/action typography, short card strips and a smaller floating shell. The final targets were adjusted to a 38sp/44sp wordmark, 16sp actions, 21dp gutter, 52dp search circle, 124dp card minimum with 90dp exposure and 5.5dp depth steps, 69dp island, 67dp add and 14dp gap. Expanded metadata spacing and secondary neutral surfaces were tuned against the stable Aadhaar frame. Repeated Library headings were removed; compact per-tile counts remain. These are reference-derived corrections, not a claim that all final pixels match.

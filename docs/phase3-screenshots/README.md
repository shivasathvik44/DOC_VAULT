# Actual Phase 3 application screenshots

Captured from the running API 35 app using only synthetic PDFs. Normal screenshots use 1080×1920 / 420dpi; narrow captures use 320dp width and font scale 1.5. System animations were enabled during review. Abstract-card and ordinary screens were captured before sensitive pixels entered the Activity.

`viewer-protected.png` is intentionally black because Android FLAG_SECURE blocks ordinary screenshot capture. `recent-apps-protected.png` shows a blank protected recent-app card. Protection was not disabled or bypassed to obtain PDF page screenshots. Actual rendering/page count is corroborated by device tests and the [renderer-ready viewer hierarchy](../phase3-verification/upgraded-viewer-hierarchy.json).

- [abstract-expanded-dark](abstract-expanded-dark.png)
- [education-dark](education-dark.png)
- [library-dark](library-dark.png)
- [library-narrow-large-text](library-narrow-large-text.png)
- [recent-apps-protected](recent-apps-protected.png)
- [settings-dark](settings-dark.png)
- [viewer-protected](viewer-protected.png)
- [viewer-settings-dark](viewer-settings-dark.png)
- [wallet-dark](wallet-dark.png)
- [wallet-light](wallet-light.png)
- [wallet-narrow-large-text](wallet-narrow-large-text.png)

[Phase 3 report](../../PHASE_3_REPORT.md) records measurements, verification and remaining gaps.

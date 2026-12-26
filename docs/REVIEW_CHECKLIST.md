# Device review checklist

Actual current results and outstanding checks are recorded in [PHASE_3_REPORT.md](../PHASE_3_REPORT.md); Phase 2 evidence remains archived. A checklist item is not evidence of a pass. Use synthetic PDFs only.

## Phase 3 viewer follow-up review

- Verify full authentication before parsing, same-inode lease, read-only random access, tampering/identity/truncation/key failures and refusal to delete a leased document.
- Review mixed-size text/scanned PDFs, malformed/oversized pages, true password entry/rejection and original signed-byte preservation. Unsupported native protection must remain qualified.
- Check continuous scroll, counters/go-to-page, pinch/double-tap/pan, explicit alternatives, fit modes, full-screen/Back and page restoration.
- Review normal and reduced motion, deep-stack drag/drop, edge auto-scroll, cancellation and earlier/later controls. Automated native drop coverage does not replace all stationary-edge/cancellation scenarios.
- Verify secure-window protection before pixels, background revocation, recents blanking, memory-pressure eviction and renderer-death retry. Do not disable protection just to capture a viewer screenshot.
- Review 320dp / 1.5× font, TalkBack, landscape/tablet and physical/OEM/API26 behavior. Broader manual coverage remains outstanding unless explicitly recorded.
- Inspect actual resource evidence: native peak RSS can be substantial near 100 MiB. Repeat low-RAM, large/page-heavy and long-running sessions before production use.
- Upgrade the Phase 2 APK in place; compare original rows, files and keys before opening. A fresh install is not an upgrade test.
- Audit private cache/files/staging/preferences/logs and saved-state bundles for synthetic markers without exposing real sensitive documents.

## Archived Phase 2 persistent-runtime checklist

- First launch: empty wallet, nine categories and suggested empty Education hierarchy; repeat initialization preserves customization and optional deletions.
- Import single and multiple local PDFs through the native picker in airplane mode. Confirm original source files are untouched and imports remain usable after the source disappears.
- Verify known/unknown lengths, invalid/empty files, mismatched MIME, over-limit streams, provider errors, revoked access and low storage. Error text must not reveal paths, URIs or exception details.
- Cancel picker, organize step and active slow import. Finalization finishes without cancellation. Check no partial record appears ready.
- Import duplicate bytes with different names; skip, locate or explicitly keep. Import distinct bytes with the same name. Check duplicates inside a batch.
- Rename, move, pin/unpin and reorder; create/move/customize deep collections. Verify persistence after activity recreation, process force-stop and device reboot.
- Check collection-cycle validation and safe non-empty relocation to Other Documents. Never lose committed documents on an import failure.
- Real document details must show truthful storage/integrity state without fictional pages. On-demand verification must reject tampered/truncated/swapped files without deleting them.
- Exercise injected import/deletion boundaries, missing files and orphan retention. Retry reconciliation; unresolved cases must remain visible.
- Review logical ciphertext, original and database byte statistics, and available-storage unknown state.
- Inspect database/WAL/SHM/preferences/staging/final files for synthetic sensitive markers. Confirm only Keystore-wrapped material is persisted; do not log sensitive content.
- Remove a required test Keystore alias; verify unavailable state preserves all ciphertext and does not generate replacement keys.
- Switch light/dark/system, grid/list, sorting and reduced motion; verify restart persistence.
- Review normal animations as well as deterministic tests. Expand a pinned real card and return from details to the same place.
- Review 320dp / 1.5× font, keyboard insets, sheet dismissal, three-button/gesture navigation, landscape and tablets. Run TalkBack manually; automated semantics do not replace it.
- Audit merged debug/release manifests for network/storage permissions and exports. Synthetic provider must exist only in instrumentation APK.
- Verify backup exclusions and truthful key-loss/no-backup warnings. Authentication, recents and screenshot controls must remain clearly planned.
- Test API 26 and target API where environments are available; report gaps and physical-device coverage honestly.

## Archived Phase 1 demo checklist

The following items apply only to isolated in-memory previews/tests, not normal persisted runtime.

- Launch in light and dark mode. Switch appearance while the app is running.
- Open a wallet card, interrupt expansion by tapping again, open the viewer and return.
- Expand a card further down the list and verify that back preserves its location.
- Unpin every sample and confirm the empty-wallet action leads to Library.
- Reorder cards with earlier/later controls. Verify ordering after switching tabs.
- Browse Education → B.Tech → Semester Marks Memos. Switch tabs and return.
- Create a custom category and multiple nested children. Browse each and use breadcrumbs.
- Attempt to move a collection into itself or a descendant: excluded destinations must never be offered.
- Delete an empty collection. Remove a non-empty collection and verify its documents and nested children remain in Other Documents.
- Search a document that is not pinned, rename it, move it and pin it. Confirm Wallet and Library agree.
- Simulate one PDF and three PDFs. Leave pinning off, then explicitly test pinning on.
- Dismiss each sheet with back and an outside tap.
- View all fictional pages, zoom to 250%, pan horizontally and enter/exit full screen.
- Open information and document actions from the viewer.
- Test gesture navigation and three-button navigation, portrait and landscape.
- Test 320dp width, tablet width and font scale of at least 1.5.
- Use TalkBack: verify labels, selected tabs, expandable cards, sheet actions, colour/icon choices and reorder controls.
- Enable the device's Remove animations setting; also test the app's Reduced motion option.
- With the keyboard open, verify search and import forms remain usable.
- Restart the process and confirm fictional seed data returns; no settings should claim persistence or active security.

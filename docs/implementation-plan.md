# Milton Android implementation plan

[Current 0.5 handoff](../HANDOFF.md) · [Code and data map](architecture.md) · [Reproduction](cloud-build.md)

**Start here for planned work.** The reviewed application baseline is [811eb31](https://github.com/3akare/milton/commit/811eb31). Later plans and desktop checks do not add features to that APK. Android is the delivery target. A successful release build establishes packaging, a host preview establishes behavior in the shared UI, and a real device establishes how the app feels.

## Next iteration

For someone who uses Milton daily, the shortest useful sequence is **tap a file → read immediately → leave → come back to the same passage**. Prioritize that sequence before expanding Settings. The next test build should make Markdown and TXT dependable, accommodate larger text and avoid carrying the speech model in every update. These are proposed release goals, not promises that the code already meets them.

1. Establish a repeatable upgrade path with the same test signing identity. Save a disposable 0.5 library with real annotations and already-installed speech data. Check the data model before changing text normalization or moving any files.
2. Start **DOC-1** and **UI-1**. The two most concrete failures are missing first-class Markdown and clipping in the narrow/large-text controls. Use the fixtures and layout checks below. Retain the current gesture tests.
3. Prove offline adoption of the old pack before shipping a smaller APK. Test the first optional install, cancellation, voice switching, another app upgrade and airplane-mode playback. Explicitly select and document the delivery method before publishing.
4. Test the combined build on real devices. Record the results here. Start the positioned PDF work with the [research tracker](research-paper-listening.md#live-implementation-tracker) so that search, selection, highlighting and narration can share page geometry.

## Delivery tracker

This table owns milestone status. The linked documents contain the technical detail. The research tracker owns its individual RP tasks. Update the relevant row on the working branch at start, on a blocker, at handoff and after verification. Keep the ID stable. Record branch or revision, evidence, the last failing or passing check and one next action. Use **Queued**, **Ready**, **In progress**, **Blocked**, **Host verified**, **Device verified** or **Released**. A design, test fixture or downloaded dependency is not a completed feature.

| ID | State | Scope and evidence | Next action or exit check |
| --- | --- | --- | --- |
| BASE-1 | Host verified | 0.5 package, SQLite statements, parser, shared UI and synthetic audio transport. [Verification record](cloud-build.md#verification-record-for-05). | Install over 0.4 with the same certificate. Verify saved content and Android integrations. |
| DATA-1 | Ready | Current library spans private copies, preferences and SQLite. [Data contract](architecture.md#where-data-lives). | Test interrupted imports and removal, restoration after rotation, missing files, revoked grants and versioned migrations. Preserve IDs and record reconciliation outcomes. |
| DOC-1 | Ready | [Markdown, TXT and file detection](documents.md#implementation-sequence). Current 0.5 scanner and manifest omit Markdown. | Add shared type detection and fixture tests. Implement rendered and source views, with stable selection, search, listening and pins. |
| DOC-2 | Ready | [Android Open with and defaults](documents.md#what-a-reader-can-do-today). Six formats have filters. The OS and sender control the chooser. | Test two opens per type, Just once, Always where offered, default clearing, forced chooser, Share and MIME conflicts. Include Markdown after DOC-1. |
| UI-1 | Ready | Layout review reproduced small-width and large-text failures. See below. | Adapt the title, bottom tabs, selection toolbar and speed control. Re-run all 18 captures and TalkBack checks. |
| VOICE-1 | Ready | [Optional voice packs](voice-packs.md). APK size breakdown measured. Linux single-style experiment completed. Android installation remains unimplemented. | Test an existing 0.5 speech directory in airplane mode, then implement verified opt-in install and reuse. Gate on actual transfer and playback evidence. |
| VOICE-2 | Ready | 0.5 has foreground playback, a one-cue buffer and passage highlighting. | Measure sustained rates and interruptions. Test headset changes, focus loss, phone calls, seeks and late callbacks. Plan background playback and media controls after foreground behavior is reliable. |
| LIB-1 | Ready | One linked tree, a full foreground enumeration, digest lookup, local removal and metadata stubs exist. | Migrate to multiple grants. Exercise overlapping folders, changed documents, duplicate bytes and removal markers. Add scoped cache clearing, missing-file repair and total storage reporting. |
| PDF-1 | Ready | [Research listening tasks](research-paper-listening.md#live-implementation-tracker). Current PDF speech uses page strings. | Begin RP-01. Keep selection, search and visual annotations anchored to the same positioned source. Treat OCR as a separate decision. |
| DOC-3 | Queued | [Document coverage matrix](documents.md#format-coverage). EPUB, FB2 and comics have partial support. | Validate a real corpus, add navigation and fidelity, prioritize additional formats with evidence. Do not register unsupported MIME types. |
| DATA-2 | Queued | No backup, restore or annotation export. Android backup is disabled. | Round-trip a versioned archive into an empty profile and a populated one. Resolve conflicts and reauthorize provider grants. Move this ahead of destructive migrations. |
| UX-2 | Queued | Reading options are contextual. No widgets or packaged desktop reader. | Consolidate infrequent settings, add accessible launcher shortcuts and a Continue reading widget. Verify privacy on shared devices and behavior after book removal. |
| PERF-1 | Ready | Host cache checks and a [device measurement procedure](../motion/README.md#device-performance-checks) exist. | Record baseline and candidate traces on 60/120 Hz devices with real documents. Profile memory and time to a usable shelf at scale. |
| REL-1 | In progress | [CI builds and releases](cloud-build.md#ci-builds-and-releases) are defined on `claude/pensive-faraday-812wfc`. CI built and checked commit 70058a2. Pushes now publish a rolling test release. | Add the signing secrets so builds can update each other, and merge to `main`. Then run full lint, verify package contents, signer continuity, rights, privacy disclosures and rollback before distribution. |

### Review findings to reproduce

**Observed in host renders.** From `motion/`, run `MILTON_LAYOUT_REVIEW=1 ./gradlew previewMotion`. The [review harness](../motion/src/desktopMain/kotlin/milton/LayoutReview.kt) produces six PNGs per configuration in `build/layout-review/`. It renders Library, Collections, Reader, selection, Appearance and listening. Inspect them visually. Run ordinary `./gradlew previewMotion` separately for assertions. These host scenes use 1× density and simulated font scaling. Android inset, display-size and font behavior can differ.

| Configuration | Finding at review | Acceptance criterion |
| --- | --- | --- |
| 320 × 640 dp, font scale 1.3 | The last letter of Collections wraps beneath the label in the dock. The selection row loses its trailing close action. | Keep the active destination unambiguous. Use adaptive labels or accessible icons and a wrapping or overflow action group. No isolated letters or unreachable controls. |
| 392 × 844 dp, font scale 2.0 | The selection row clips Listen and Clear. The speed label loses its multiplication sign. Tab labels crowd their fixed-height area. | Keep the whole speed and all actions available at 1×, 1.5× and 2×. Allow height to grow and reserve body space. Do not globally cap font scaling. |
| 844 × 392 dp, font scale 1.0 | The bottom dock covers part of the visible Collections list in the initial frame. The content can scroll. | Confirm last-item reachability, visible keyboard focus and no accidental taps through the dock. Test with gesture and three-button navigation on a phone. |

**Code audit, requiring reproduction.** These are risks, not claims of observed user data loss.

- `openJob` cancels a prior hydration when another stub is chosen. A warm book can open through another path. Ensure a slower earlier request cannot replace the latest book. Simulate cold A → warm B → Back while a folder import runs.
- `incoming.trySend` uses a bounded channel and its return value is ignored. Initial intents are skipped with saved instance state. Stress rapid opens, recreation, process death, ClipData and temporary grants. Ensure every request is acknowledged, deduplicated or reported.
- Startup enumerates private files and loads thumbnails before publishing the list. A failed decode may disappear silently. Measure 10, 1,000 and 5,000-book shelves. Consider paged metadata, lazy thumbnail decoding, indexed search and an actionable recovery row. Check that long folder scans do not starve explicit opens.
- `Pages.extract` reopens PDFBox per page. Measure page boundaries, large multi-column papers and memory before deciding whether to keep a bounded document session. Existing PDF page rendering and text extraction have different lifecycles.
- The current text cue list is built from the entire book. The highlighted cue may change before audio is ready. Measure long EPUBs, seek while preparing, and the last cue. Use an explicit loading indication. Pausing and returning from a sheet must never replay stale speech.
- Android limits folder access and can revoke it. Source stamps can be incomplete. Recheck renamed files, unchanged sizes, stale dates and revoked permissions. Reconcile private copies without deleting an original or discarding annotations.

## Interaction and visual acceptance

- **Library.** Keep the continue card compact, cover grid legible and the three titles aligned. Press releases must not delay navigation. Rapidly reverse Library → Collections → Search → Library while a list is scrolled. Verify retained list position, focus, title placement and reduced motion. Tapping the active Collections tab within a subcollection returns to the collection list first.
- **Reader.** Preserve the cover origin when opening and closing. Test a page turn canceled halfway, repeated arrows, diagonal gestures, pinch while paging, long-press selection, the slider and quick return to another book. Avoid blank frames, competing movement and surprise jumps. Keep the shelf stable beneath a closing book.
- **Sheets.** Pull on the header, scroll the body, dismiss via handle tap, scrim and Back. Verify spring-back, IME, orientation changes, accessible dismissal and short screens. Avoid adding a redundant close icon to the sheet.
- **Legibility.** Keep Newsreader display type, Source Serif 4 prose, the centered M, consistent spacing and restrained translucent controls. Use a sufficient opaque tint where blur hurts readability. Test all themes over busy and nearly white covers, long translated strings, RTL, high contrast and font scales 1.0, 1.3, 1.5 and 2.0. Keep at least [48 dp touch targets](https://developer.android.com/guide/topics/ui/accessibility/apps) for fingers. Provide names, roles, selected states and predictable TalkBack focus. Provide an alternative to every drag.
- **Color evidence.** Calculating relative luminance from the four base palettes in [Milton.kt](../motion/src/commonMain/kotlin/milton/Milton.kt) gave main ink/background ratios of 17.42, 11.90, 13.99 and 18.59 in Light, Sepia, Dark and OLED. Muted ink at 68% opacity over the solid Sepia background measured about 4.62. That narrow margin needs a separate check over glass, images and pressed states. Aim for at least 4.5:1 normal text and 3:1 large text or essential controls. Solid palette values do not establish end-to-end accessibility.
- **Motion evidence.** Use an optimized signed build. Measure cold and warm starts, time to useful content, missed frame deadlines, p95 and p99 frame duration, memory after repeated opens, and audio gaps. Compare at the same device refresh rate and workload. The frame budget is roughly 16.7 ms at 60 Hz and 8.3 ms at 120 Hz. [Android rendering guidance](https://developer.android.com/topic/performance/vitals/render) and the existing frame script are starting points. The script reports p95 and missed deadlines. Use the raw trace for p99. A smooth preview movie is insufficient.

### Settings and recovery

Keep reading actions next to the page. Group less frequent settings under Reading (appearance, page behavior and voices), Library (folders, copies, storage and default-app help), Data (export and restore), Accessibility (motion, haptics and display), and About (version, privacy and notices). Avoid a fourth main tab solely for settings. Give every wait, permission denial, empty state, unsupported format and failed download a specific explanation and a way back to the book.

### Recording evidence

For each delivery row, record the revision, test or fixture, environment and result, plus one open risk and next action. For device measurements include OS, refresh rate, font scale, library size, document type, repeat count and cold/warm distinction. Keep personal book content and device identifiers out of tracked files. Promote a feature to the current [handoff](../HANDOFF.md) only when it exists in the cited app revision. Keep future desktop releases, cloud sync and production distribution separate from Android test readiness.

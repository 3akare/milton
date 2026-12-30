# Milton Android implementation plan

[Handoff](../HANDOFF.md) · [Code and data map](architecture.md) · [Reproduction](cloud-build.md)

Android ships first. v0.7 is the latest numbered release. v0.8 is next and not published.

**Roadmap.** 0.8 answers the owner's feedback on 0.7. The rest was reshaped on 30 December 2026 and is **proposed, awaiting the owner's go-ahead**: 0.9 adds [Google Drive sync](cloud-sync.md) on Android, reliability and formats from the earlier plan; 1.0 is the computer app, continuing where the phone stopped. Licences, upgrades, privacy and release checks are part of every release, not a version of their own.

## Delivery tracker

This table owns milestone status. The linked documents hold technical detail, and the research tracker owns its RP tasks. Update the row on the working branch at start, on a blocker, at handoff and after verification. Keep IDs stable. Record the branch or revision, the evidence and one next action.

States: **Queued**, **Ready**, **In progress**, **Blocked**, **Host verified**, **Device verified**, **Released**. A design, test fixture or downloaded dependency is not a completed feature. Name the kind of evidence: a **host** check runs on a build machine, an **emulator** check runs Android in a virtual device, and only a **physical phone** can make a row Device verified.

### At a glance

| Version | Done | Doing | To do |
| --- | --- | --- | --- |
| 0.8, feedback on 0.7 | Built and host checked, not released: backup, sleep timer, several folders, Word and web pages, links and footnotes | VOICE-1, VOICE-2, LISTEN-1, SAY-1, MARK-1, MARK-2, UX-5 to UX-8, DATA-2 | REL-2, publish |
| 0.9, proposed | UX-3 on host and emulator | RELY-1, LIB-1, PERF-1, PERF-2 | SYNC-1 to SYNC-3, DATA-1, PDF-1 (OCR), DOC-3 (FB2 notes, RTF, ODT) |
| 1.0, proposed | None | None | DESK-1 |
| Every release | MIT licence, permanent signing key in CI | REL-1, REL-3 to REL-6 | The owner's phone test |

No row is Device verified.

### 0.8

| ID | State | Scope and evidence | Exit check and next action |
| --- | --- | --- | --- |
| VOICE-1 | In progress | **One fast bundled voice.** No voice list, phone voice or optional voice file. Credit and licence shown. The branch still has the stopgap: two quick voices and an unpublished Heart and George file. **Chosen: Supertonic v1,** pending its licence and sound checks; not merged ([decision and measurements](voice-packs.md)). No commit on `wt-voice` yet. | The APK holds one voice and the app offers no voice choice. An install updated from 0.7 speaks with it. A voice without permission to redistribute does not ship. |
| VOICE-2 | In progress | **Listening keeps up on the owner’s phone.** Owner’s phone, 0.7: George took 3–5 minutes per sentence. 0.6 and 0.7 added short first clauses, look-ahead, saved speech and screen-off controls ([pipeline](architecture.md#listening-pipeline)). CI emulator on 87f094b: first sound after 17.3 s with one-time setup, 10 sentences started in 40 s with the screen off, headset pause and next worked. Resuming after a call is untested. | On a slow physical phone, a PDF plays with the screen off at every offered speed without waiting between sentences. Record time to first sound, synthesis time per second of speech and battery use. |
| LISTEN-1 | In progress | **The transcript covers the whole document,** and PDF text does not silently vanish. Owner’s report: a nine-page PDF showed ten lines. At c1600d8 the PDF transcript is built one page at a time. [1d65b21](https://github.com/3akare/milton/commit/1d65b21) reads text inside panels, tables and typewriter pages ([shares of words read](research-paper-listening.md#share-of-words-read), host only); no CI run has completed on it. No commit on `wt-listen` yet. | A host check on a multi-page PDF finds every page in the transcript, in order. Anything left out is left out by a stated rule and can be seen. Then the owner’s PDF on a phone. |
| SAY-1 | In progress | **Narration reads like a person.** Owner’s report: a full stop was read aloud as “dot”. Decided: a deterministic text cleanup before the voice, not an LLM, which would slow every sentence on a slow phone and could change the author’s words. Coordinator’s host test (Piper Norman, transcribed by Whisper): a full stop with no space after it added a spoken word; the same sentence with the space did not. Assigned to `speech` on `wt-speech`, no commit yet. | Host checks cover the text sent to the voice: punctuation is not spoken and the author’s words are unchanged. Then the owner listens on their phone. |
| MARK-1 | In progress | **Highlights cover exactly the selected words.** Owner’s report: a whole paragraph was marked. No commit on `wt-marks` yet. | Host checks for PDF and reflowable text: the mark matches the selection, also after a type change and restart. Existing highlights survive. |
| MARK-2 | In progress | **Notes attach to selected words and show on the page.** No page notes. Owner’s report: page notes were invisible. No commit on `wt-marks` yet. | A note is visible on the page without opening anything. No control creates a page note. Notes saved by earlier versions are not lost. |
| UX-5 | In progress | **Page turns do not flash.** Owner’s phone, 0.7: the page went dark, then bright, on every swipe. Two changes are under way: a new page-turn transition, and switching off Android’s automatic dark mode for Milton. That the latter also caused the flash is a guess, not reproduced. Coordinator's host check of every frame of a swipe, on the old code (93bbd3e or later), found a strip of background between pages: brightness 0.0 in OLED, 0.125 in dark and 1.0 in light, against a page of 0.565. That fits the report. The first new transition left a one-pixel bright line (0.765 in light), which the stricter check caught; the fix is being retested and is not committed. | Frame-by-frame captures of swipe and arrow turns show no flash in any theme. The owner confirms on the phone. |
| UX-6 | In progress | **No reading-time estimates.** At c1600d8 `Book.remaining` in [Model.kt](../motion/src/commonMain/kotlin/milton/Model.kt) still shows “min left”. | No “minutes left” anywhere. Page and total, or percentage. |
| UX-7 | In progress | **Arrows only on rows that open another page.** Page arrows beside the slider stay. | Every screen and sheet checked: no arrow on an action, choice or pop-up, and no working control lost. |
| UX-8 | In progress | **Continue reading card:** title centered vertically, one ring with the percentage inside, no book icon. | Layout review at 320 and 392 dp, font scales 1.0 and 2.0, then the owner’s phone. |
| DATA-2 | In progress | **Backup and restore.** Built: one zip with every imported book, notes, highlights, places, collections and settings; merging adds and never removes; damaged, cut-short, foreign and newer files are refused ([format](architecture.md#backup-format)). Host checks pass in CI on 87f094b. The CI emulator restore step failed on 2f0bff4, 9d5562d and 87f094b. When Android’s file picker ignores the test script, the device check now warns **Not checked** and can still pass. | A CI run reports “Backup, uninstall and restore brought back all four books”, or the restore is done by hand on a device. A green run alone is not enough. Later: a large library and a cloud provider on a phone. |
| REL-2 | Queued | **Publish v0.8.** `versionName` 0.8 is already set. The [test link](https://github.com/3akare/milton/releases/download/test/Milton.apk) holds 87f094b, which is not v0.8. No 0.8 commit has a green Android device job. | Every row above is merged. All CI jobs, device included, pass on the released commit. [Publish](cloud-build.md#ci-builds-and-releases) and record the verification. |

### 0.9 (proposed)

| ID | State | Scope and evidence | Exit check and next action |
| --- | --- | --- | --- |
| SYNC-1 | Queued | **Sync engine.** Match books by SHA-256, one state file per device, merge without overwriting ([design](cloud-sync.md#design)). | Host checks merge two devices: nothing is lost, the newest place wins and can be undone, deletions carry over, offline edits merge. |
| SYNC-2 | Queued | **Google sign-in and Drive.** `drive.file` scope, no server ([design](cloud-sync.md)). Needs the owner's Google Cloud project and the `INTERNET` permission. | First [prove the computer can see the phone's files](cloud-sync.md#prove-this-first). Then sign-in, upload, download and a new token after an hour on a phone. |
| SYNC-3 | Queued | **Cloud books in the library.** The reader chooses what to upload; other devices list it, read it or download it. | A book uploaded on one device opens on a second at the same place. Without sign-in the app behaves as before. |
| RELY-1 | In progress | **Reliability.** Rapid opens, rotation, process death, interrupted import or removal, revoked grants and missing files ([findings](#review-findings-to-reproduce)). Assigned to `wt-reliable`, no commit yet. | Each finding has a reproducing check and is fixed or shown not to happen. |
| DATA-1 | Ready | **Data safety.** The library spans private copies, preferences and SQLite ([data contract](architecture.md#where-data-lives)). 0.6 rebuilds purged covers, never drops a queued import and ignores a slow open after a newer one. `onUpgrade` is empty. | Test interrupted imports and removal, restoration after rotation, missing files, revoked grants and versioned migrations. Preserve IDs and locations. |
| LIB-1 | In progress | **Folders and missing files.** 0.8 links any number of folders and lists books whose private copy is gone; importing the same file returns its ID and notes. Saved audio is measured and can be cleared. Folder linking is compiled, not exercised. | Overlapping folders, changed documents and a returned book with real providers. |
| PERF-1 | In progress | **Large libraries and frame time.** [1d65b21](https://github.com/3akare/milton/commit/1d65b21) reads the catalog in one query and adds a host check comparing 60 and 5,000 books ([ScaleChecks](../motion/src/desktopMain/kotlin/milton/ScaleChecks.kt)). No CI run has completed on it. A [device procedure](../motion/README.md#device-performance-checks) exists. | On a phone: time to a usable shelf with a large library and covers, and frame traces at 60 and 120 Hz with real documents. |
| PERF-2 | In progress | **Battery and memory.** Nothing measured on a phone. Assigned to `wt-reliable`, no commit yet. | Record battery use over a long screen-off listen and memory with long PDFs and repeated opens. Fix what the numbers show. |
| UX-3 | Host verified | **Swipe to turn.** The page follows the finger and settles on a spring; quick swipes all count; an edge tap no longer turns. Arrows beside the slider stay. 6 of 6 quick swipes turned a page on the CI emulator (87f094b). The flash seen on a phone is UX-5. | Record frame timing at 60 and 120 Hz on a phone. |
| PDF-1 | Host verified | Built: positioned text now serves [narration](research-paper-listening.md#live-implementation-tracker), search, selection, copy and highlights. Pinch follows the fingers, sharp tiles load after it settles, and a double tap fits the column. Pages can match the theme. | Try rotated, cropped, encrypted and very long PDFs on a phone. Proposed for 0.9: read scanned PDFs aloud (OCR). Queued. |
| DOC-3 | In progress | [Document coverage matrix](documents.md#format-coverage). 0.8 adds Word (.docx) and saved web pages (.html, .htm, .xhtml), links and in-place footnotes for EPUB, Word, web and Markdown, the publisher’s EPUB contents, mended EPUB chapters, right-to-left page turns, and RAR5 and solid comics. Links leave Milton only after a confirmation. Host checks cover each with synthetic files. A Word file and a saved web page opened on the CI emulator (87f094b). | Try a real corpus on a phone. Proposed for 0.9: FB2 notes, .fb2.zip, RTF and ODT, then a Markdown Rendered / Source toggle. Do not register unsupported MIME types. |

### 1.0 (proposed)

| ID | State | Scope and evidence | Exit check and next action |
| --- | --- | --- | --- |
| DESK-1 | Queued | **Computer app that continues where the phone stopped.** The desktop target runs the shared UI for development and cannot import or render real documents ([cost](cloud-sync.md#computer-app)). | On a computer: sign in, see the uploaded books, open a PDF at the phone's place and carry a note back. |

### Every release

The licence is MIT. The owner tests on their phone and reports back.

| ID | State | Scope and evidence | Exit check and next action |
| --- | --- | --- | --- |
| REL-1 | In progress | **CI and signing.** [Workflow](cloud-build.md#ci-builds-and-releases) signs with the owner’s permanent key and refreshes a rolling test release after the checks, package and emulator jobs pass. It now runs only for changes under `motion/` other than Markdown, and a new push no longer cancels a running build. About 20 earlier failed or cancelled runs emailed the owner. v0.5 and v0.7 are published as prereleases. All work since 0.5 is on `claude/pensive-faraday-812wfc`, not `main`. | Merge to `main`. Run full lint. Confirm the signer is unchanged and the key has a private backup. |
| REL-3 | In progress | **Rights and licences.** The owner: open source, not for sale, credit everyone; the licence is MIT, committed as [LICENSE](../LICENSE) ([0a41521](https://github.com/3akare/milton/commit/0a41521)). MIT covers Milton's own code; bundled parts keep their own terms. [Notices](../motion/src/androidMain/assets/notices/) exist. Open: eSpeak NG GPL obligations for a distributed APK, Junrar restrictions, sample rights and model terms. Assigned to `wt-release`, no commit yet. | Terms that allow everything bundled to ship together, and a licence and credit for each component, readable in the app. Nothing ships without permission. |
| REL-4 | In progress | **Upgrades.** The CI emulator installed v0.7, updated to 87f094b and kept the book and page. Notes, highlights, pins and settings are not covered. Assigned to `wt-release`, no commit yet. | An update from the last release keeps books, places, notes, highlights, pins and settings. Rollback is documented. |
| REL-5 | In progress | **Privacy.** No account, server, analytics or Internet permission; the package check enforces permissions. Assigned to `wt-release`, no commit yet. | A short privacy statement that matches the manifest, including what Define and document providers can do. |
| REL-6 | In progress | **Release checks and publishing.** Publish as a GitHub release; the owner tests on their phone and reports back. Assigned to `wt-release`, no commit yet. | A written release checklist. Run `checks/device.py` on a local emulator before pushing app changes. |

### Built earlier, with open checks

| ID | State | Scope and evidence | Exit check and next action |
| --- | --- | --- | --- |
| BASE-1 | Host verified | 0.5 package, SQLite statements, parser, shared UI and synthetic audio transport ([record](cloud-build.md#verification-record-for-05)). | Upgrades are now tracked in REL-4. |
| DOC-1 | Host verified | 0.6 reads .md and .markdown as formatted books, with headings, lists, tasks, tables as rows, code and inert HTML. One [format registry](../motion/src/jvmShared/kotlin/milton/Markdown.kt) serves the picker, folder scan and importer, and a test compares it with the manifest. TXT keeps line breaks and indentation, and reads UTF-8, UTF-16 with BOM and Windows-1252. [Checks](../motion/src/desktopMain/kotlin/milton/TextChecks.kt). | 0.8 added link opening. Add a Rendered / Source toggle and a visible notice when Windows-1252 was guessed. Anchors use rendered offsets, so a parser change needs a map. |
| DOC-2 | Ready | [Android Open with and defaults](documents.md#what-a-reader-can-do-today). The manifest filters PDF, EPUB, TXT, Markdown, FB2, CBZ, CBR, Word and web pages. The OS and sender control the chooser. | Test two opens per type, Just once, Always where offered, default clearing, forced chooser, Share and MIME conflicts. Include Markdown, Word and web pages. |
| UI-1 | Host verified | All 18 captures re-run. The dock switches to icons when labels do not fit. The selection row is icon-only. The title, theme names, steppers and speed label stay whole at font scale 2.0. | Run TalkBack and switch access on a phone. The landscape dock still covers part of the first frame. |
| UX-2 | In progress | Settings is on the library header. The theme follows Android until one is picked. The library background no longer takes the current book’s color. Predictive Back leans the page out. 0.8 adds a Continue reading widget and launcher shortcut. The widget is redrawn when Milton leaves the screen, from a small saved copy. | Look at the widget on real launchers at several sizes and after the book is removed. |
| UX-4 | Host verified | Owner request: a splash screen. 0.7 shows the centered M on the light or dark background until the library draws, on every supported Android version. Recorded on an Android 11 emulator in dark mode. It holds for at most 1.5 s while the saved shelf loads, so the samples no longer flash first. | Check the hand-over on a phone, and with a themed launcher icon. |

### Review findings to reproduce

**Observed in host renders.** From `motion/`, run `MILTON_LAYOUT_REVIEW=1 ./gradlew previewMotion`. The [review harness](../motion/src/desktopMain/kotlin/milton/LayoutReview.kt) produces six PNGs per configuration in `build/layout-review/`. It renders Library, Collections, Reader, selection, Appearance and listening. Inspect them visually. Run ordinary `./gradlew previewMotion` separately for assertions. The table records the 0.5 review; UI-1 has since addressed the clipping in host renders. These host scenes use 1× density and simulated font scaling. Android inset, display-size and font behavior can differ.

| Configuration | Finding at review | Acceptance criterion |
| --- | --- | --- |
| 320 × 640 dp, font scale 1.3 | The last letter of Collections wraps beneath the label in the dock. The selection row loses its trailing close action. | Keep the active destination unambiguous. Use adaptive labels or accessible icons and a wrapping or overflow action group. No isolated letters or unreachable controls. |
| 392 × 844 dp, font scale 2.0 | The selection row clips Listen and Clear. The speed label loses its multiplication sign. Tab labels crowd their fixed-height area. | Keep the whole speed and all actions available at 1×, 1.5× and 2×. Allow height to grow and reserve body space. Do not globally cap font scaling. |
| 844 × 392 dp, font scale 1.0 | The bottom dock covers part of the visible Collections list in the initial frame. The content can scroll. | Confirm last-item reachability, visible keyboard focus and no accidental taps through the dock. Test with gesture and three-button navigation on a phone. |

**Code audit, requiring reproduction.** These are risks, not observed data loss. Checked against c1600d8.

- A newer open or Back now wins over a slow decode. Simulate cold A, warm B, Back while a folder import runs.
- Incoming files queue on an unlimited channel. Initial intents are skipped when saved instance state exists. Stress rapid opens, recreation, process death, ClipData and temporary grants. Every request is acknowledged, deduplicated or reported.
- A file that fails to decode at startup may disappear from the shelf. Measure 10, 1,000 and 5,000-book shelves and add an actionable recovery row. Long folder scans must not starve explicit opens.
- Measure long EPUBs, seeking while speech is being prepared and the last cue. Pausing and returning from a sheet must never replay stale speech.
- Android limits folder access and can revoke it. Source stamps can be incomplete. Recheck renamed files, unchanged sizes, stale dates and revoked permissions. Never delete an original or discard annotations.

## Interaction and visual acceptance

- **Library.** Keep the continue card compact, cover grid legible and the three titles aligned. Press releases must not delay navigation. Rapidly reverse Library → Collections → Search → Library while a list is scrolled. Verify retained list position, focus, title placement and reduced motion. Tapping the active Collections tab within a subcollection returns to the collection list first.
- **Reader.** Preserve the cover origin when opening and closing. Test a page turn canceled halfway, repeated arrows, diagonal gestures, pinch while paging, long-press selection, the slider and quick return to another book. Avoid flashes, blank frames, competing movement and surprise jumps. Keep the shelf stable beneath a closing book.
- **Sheets.** Pull on the header, scroll the body, dismiss via handle tap, scrim and Back. Verify spring-back, IME, orientation changes, accessible dismissal and short screens. Avoid adding a redundant close icon to the sheet.
- **Legibility.** Keep Newsreader display type, Source Serif 4 prose, the centered M, consistent spacing and restrained translucent controls. Use a sufficient opaque tint where blur hurts readability. Test all themes over busy and nearly white covers, long translated strings, RTL, high contrast and font scales 1.0, 1.3, 1.5 and 2.0. Keep at least [48 dp touch targets](https://developer.android.com/guide/topics/ui/accessibility/apps) for fingers. Provide names, roles, selected states and predictable TalkBack focus. Provide an alternative to every drag.
- **Color evidence.** Calculating relative luminance from the four base palettes in [Milton.kt](../motion/src/commonMain/kotlin/milton/Milton.kt) gave main ink/background ratios of 17.42, 11.90, 13.99 and 18.59 in Light, Sepia, Dark and OLED. Muted ink at 68% opacity over the solid Sepia background measured about 4.62. That narrow margin needs a separate check over glass, images and pressed states. Aim for at least 4.5:1 normal text and 3:1 large text or essential controls. Solid palette values do not establish end-to-end accessibility.
- **Motion evidence.** Use an optimized signed build. Measure cold and warm starts, time to useful content, missed frame deadlines, p95 and p99 frame duration, memory after repeated opens, and audio gaps. Compare at the same device refresh rate and workload. The frame budget is roughly 16.7 ms at 60 Hz and 8.3 ms at 120 Hz. [Android rendering guidance](https://developer.android.com/topic/performance/vitals/render) and the existing frame script are starting points. The script reports p95 and missed deadlines. Use the raw trace for p99. A smooth preview movie is insufficient.

### Settings and recovery

Keep reading actions next to the page. Group less frequent settings under Reading (appearance and page behavior), Library (folders, copies, storage and default-app help), Data (export and restore), Accessibility (motion, haptics and display), and About (version, privacy and notices). Avoid a fourth main tab solely for settings. Give every wait, permission denial, empty state, unsupported format a specific explanation and a way back to the book.

### Recording evidence

For each delivery row, record the revision, test or fixture, environment and result, plus one open risk and next action. For device measurements include OS, refresh rate, font scale, library size, document type, repeat count and cold/warm distinction. Keep personal book content and device identifiers out of tracked files. Promote a feature to the current [handoff](../HANDOFF.md) only when it exists in the cited app revision. Keep future desktop releases, cloud sync and production distribution separate from Android test readiness.

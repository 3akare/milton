# Milton Android handoff

**Current build** — 0.8 on `claude/pensive-faraday-812wfc`, a **test build** for Android 9 and newer. [Download the latest](https://github.com/3akare/milton/releases/download/test/Milton.apk). The previous baseline is [0.5, commit 811eb31](https://github.com/3akare/milton/commit/811eb31fcdf2ee4f2352fe73b5a923beda1356ec). CI has signed with the owner's permanent key since 30 December 2026 ([signing](docs/cloud-build.md#ci-builds-and-releases)), so later builds can update these. Earlier builds must be uninstalled once. Production signing, phone validation and distribution are open.

| If you need to… | Start here |
| --- | --- |
| Choose the next task and record progress | [Delivery tracker and UX review](docs/implementation-plan.md#delivery-tracker) |
| Handle Markdown, TXT and Android defaults | [Format coverage and opening behavior](docs/documents.md) |
| The optional natural voice file and voice measurements | [Optional voice packs and upgrade tests](docs/voice-packs.md) |
| Download a CI build or publish a release | [CI builds and releases](docs/cloud-build.md#ci-builds-and-releases) |
| Build or test on a fresh cloud machine | [Cloud build and verification](docs/cloud-build.md) |
| Trace an import, page turn, annotation or narration callback | [Architecture and persisted data](docs/architecture.md) |
| Find the actual controls, file limits or device checklist | [Android reading guide](motion/README.md) |
| Understand motion, typography and dependencies | [Design and dependency sources](motion/SOURCES.md), [visual studies](concepts/README.md), [identity](README.md#identity) |

## What the owner chose

Milton should feel like a quiet personal library. Take the quick access and clarity of Apple Books and use translucent controls where they help. Keep covers and text dominant. Favor consistent spacing, readable type, restrained press feedback and gestures that immediately follow the finger. Keep commonly used actions easy to find without permanently adding controls to the reading page.

- Ship Android first. There is no current iOS deliverable. The macOS, Windows and Linux concepts are exploratory. The desktop target exercises shared code and has a basic TXT picker. It has no equivalent Android storage or speech backend.
- Blood was explored early. The checked-in app uses Kotlin Multiplatform and Compose Multiplatform, with Android APIs for files, rendering and audio. A Blood checkout is unnecessary.
- Use the black, geometrically centered Newsreader **M** on white. The earlier Bodoni and optical-offset studies are historical. In the app, Newsreader is the display face and Source Serif 4 is the default prose face. See [launcher artwork](icons/Newsreader/) and [the alignment comparison](Milton-comparison.png).
- Keep books local. The app has no account, server, analytics or Internet permission. A user-selected document provider or dictionary can have its own network behavior.

## What works and where it stops

| Area | Current implementation | Boundaries |
| --- | --- | --- |
| Library | Continue reading, cover grid, collections, favorites, history, elapsed time, sort and title/author/format search | Search filters the in-memory book list. History time includes foreground idle time. Large libraries need measurement. |
| Android entry points | System picker, Open with, Share, multiple attachments, linked folders, a Continue reading widget and a launcher shortcut | All routes import private copies. There is no temporary open-in-place mode or whole-device scan. Providers must supply readable URIs. |
| Folder management | Persistent read grant, recursive checks on foreground entry, manual refresh, duplicate detection, unlink and confirmed removal, for any number of folders | No continuous background watcher. Changes can create a new edition. No missing-file repair or full cache manager. |
| Reading | PDF with pinch zoom, sharp tiles, column fit, search, selection, highlights and outline. Continuous or swiped pages. Reflowable EPUB, Markdown, TXT and FB2, image-based CBZ and limited CBR | EPUB styling is partial. Scans have no OCR. No editing or form filling. |
| Annotations | Page bookmarks, notes, highlights in text and PDF, saved passages in the transcript. Backup and restore of the whole library, and notes shared as text | Stored locally outside the source document. Backups are made by hand. Uninstalling without one loses everything. No cloud sync. |
| Listening | Clara and Miles in the app, Heart and George as an optional file, and the phone’s own voice. Column-aware PDF order, about three minutes prepared ahead, finished speech saved, screen-off playback with lock-screen controls, follow mode, seek, 1×, 1.5× and 2×, passage pinning, sleep timer | Kokoro may be slower than playback on some phones. No word timestamps. |
| Appearance | Follows Android light or dark. Light, sepia, dark and OLED themes, optional PDF tint, text size, spacing, margins, sans serif, motion and haptic preferences | The widget has not been seen on a real launcher. |

## What the owner asked for

This is the standing brief. Add to it when the owner says something new, and check work against it before publishing.

- The reader should feel as polished and fluid as an Apple app. Gestures follow the finger, and nothing waits visibly.
- Keep working down the [delivery tracker](docs/implementation-plan.md#delivery-tracker). Do not stop after each item to report. Keep the tracker and guides current so another agent can take over.
- Swiping should turn the page, very fluidly, in addition to the arrows beside the slider. Do not remove working controls unless the owner asks.
- Listening must continue with the screen off. The app needs a splash screen.
- Listening stayed on “Preparing audio”. Send small chunks, never the whole book, and save what was made.
- The library background must be plain. The tinted Continue reading card is fine as it is.
- Follow the system theme, and make settings easy to find.
- **Listening to documents is the main purpose.** The owner puts a PDF on, puts in an earpiece and stops looking at the phone. If this does not work on their phone, nothing else matters.
- **One voice.** Not a list, not the phone's own voice (“phone voices are trash”), not optional files to download. The voice must keep up with playback on a slow phone. They liked how George sounds.
- **The transcript covers the whole document**, not one page. A nine-page PDF once showed ten lines.
- **Every symbol must mean something.** An arrow means “this opens another page”. Never put one on an action, a choice or a pop-up. No decoration without a job.
- **Continue reading card:** the title centered vertically, and one ring with the percentage inside it. No book icon.
- **Highlights cover exactly the selected words**, never a page or paragraph. A note belongs to selected words and must be visible on the page without opening anything. No page notes.
- **Be minimalist.** “We just want something that is good, clean, and works as intended.” Do not add features, options or variants that nobody asked for. If a request can be met with one thing, build one. Write the plan down first and check it against this list.
- **No reading-time estimates.** Do not show “minutes left” anywhere. Show the page and total, or the percentage.
- **Page turns must not flash.** In 0.7 the owner saw the page go dark, then bright, on every swipe, and wants a better transition.
- **Use the best voice, and credit it.** Milton is open source and not for sale, so give full credit and include the licence wherever it is due. A voice marked “all rights reserved” (Piper’s Alan) still cannot ship, because credit alone does not grant permission.
- **Working method:** run about three agents in parallel, each on Opus 5.6 at high effort, with one coordinator merging their work. Write down every preference the owner states here, on the day they state it.
- Give builds as GitHub release links, never as files in the chat. Keep updates short and plain.

## What changed after the 0.4 test

The owner reported uneven title transitions, a sheet handle that did nothing, and stutter when navigating between books and pages. Preserve these specific behaviors in regression tests.

1. Library, Collections and Search share the same fixed title alignment and transition. Each list retains its own scroll position. Tapping the active tab returns to the top or exits a nested collection first.
2. A sheet tracks a downward pull from its header in stationary coordinates. Short pulls spring back. A longer pull or fling dismisses it. The handle also accepts a tap. The scrim and Android Back still work. The redundant sheet X is gone. The reader retains its own close control.
3. Paginated reading moves the visible leaf and neighbor together. Direction reversal, zoom, selection, continuous scrolling and reduced motion need to coexist. Opening and closing should preserve the shelf location and the last reading position.
4. Listening replaces the normal dock. The reader should be able to pause inside a sentence, tap another passage to resume there and return to a saved passage paused.

## Research-paper listening

The owner wants a two-column paper read in the sequence a human would follow, without hearing code syntax, raw formulas or graph labels. 0.6 orders and filters each page this way. The [plan](docs/research-paper-listening.md) lists what remains.

Use the [live task table](docs/research-paper-listening.md#live-implementation-tracker) to pick up this work and record progress. It is the source of truth for this feature. The [synthetic two-column example](motion/checks/fixtures/research-columns.json) specifies expected reading order, spoken text and intentional omissions. The host checks run it.

## Recommended next work

Use the [delivery tracker](docs/implementation-plan.md#delivery-tracker) as the current work queue. In order:

1. **VOICE-2.** Ask the owner how listening behaves on their phone. Ask which voice they prefer as the default. Check the 0.8 sleep timer with the screen off.
2. **UX-3 and PERF-1.** Measure frame timing on a phone.
3. **DOC-3.** EPUB and comics fidelity, then further formats.
4. **LIB-1.** Repair of missing files and scoped cache clearing.

The storage work still includes multiple folder grants, repair, safe removal, indexed library performance and a round-trip backup. Do not treat a clean-install success as proof of a safe upgrade. The provider, performance and audio device checks remain open.

### Longer-term direction

| Milestone | Intended scope |
| --- | --- |
| 0.7 | EPUB fidelity, navigation, format coverage and reading customization. |
| 0.8 | Backup and restore, annotation export, accessibility, widgets and shortcuts. Bring data protection forward if storage changes require it. |
| 0.9 | Reliability, device profiling, large libraries, battery and memory pressure tests. |
| 1.0 | Resolve distribution rights, production signing, upgrade strategy, release checks and distribution. |

Cloud sync and desktop distribution have no committed implementation. Android has no generic document-reader role. Milton registers for compatible intents and the user can choose Always when Android offers it. See [default-handler limitations](docs/documents.md#what-a-reader-can-do-today).

## Evidence and history

- [Identity decision](https://github.com/3akare/milton/commit/8b5383d) → [library studies](https://github.com/3akare/milton/commit/65f81fb) → [first Android prototype](https://github.com/3akare/milton/commit/c1b3eb8) → [measured pagination](https://github.com/3akare/milton/commit/0cf70e3) → [bounded prefetch](https://github.com/3akare/milton/commit/bc02005) → [0.4](https://github.com/3akare/milton/commit/a2a8cc6) → [0.5 changes](https://github.com/3akare/milton/compare/a2a8cc6...811eb31).
- The [verification record](docs/cloud-build.md#verification-record-for-05) separates package checks, host tests and unverified phone behavior. The APK, recordings, sample audio, local test key and downloaded model files are outside Git. A fresh agent can work from the repository and the documented public build dependencies.

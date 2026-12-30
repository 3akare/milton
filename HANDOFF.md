# Milton Android handoff

**Current baseline** — [0.5, commit 811eb31](https://github.com/3akare/milton/commit/811eb31fcdf2ee4f2352fe73b5a923beda1356ec) on [3akare/milton](https://github.com/3akare/milton). This is a signed **test build** for Android 9 and newer. The original test APK used the same debug certificate as 0.4. Production signing, device validation and distribution are open.

| If you need to… | Start here |
| --- | --- |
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

| Area | 0.5 implementation | Boundaries |
| --- | --- | --- |
| Library | Continue reading, cover grid, collections, favorites, history, elapsed time, sort and title/author/format search | Search filters the in-memory book list. History time includes foreground idle time. Large libraries need measurement. |
| Android entry points | System picker, Open with, Share, multiple attachments and one linked folder | All routes import private copies. There is no temporary open-in-place mode or whole-device scan. Providers must supply readable URIs. |
| Folder management | Persistent read grant, recursive checks on foreground entry, manual refresh, duplicate detection, unlink and confirmed removal | One tree. No continuous background watcher. Changes can create a new edition. No missing-file repair or full cache manager. |
| Reading | PDF rendering, thumbnails, zoom, continuous or paginated navigation, reflowable EPUB, TXT and FB2, image-based CBZ and limited CBR | EPUB styling is partial. Scans have no OCR. PDF text extraction serves listening. Native page text selection, visual PDF highlighting and PDF search remain open. |
| Annotations | Page bookmarks, notes, highlights and selection actions on reflowable text, saved passages in the transcript | Stored locally outside the source document. No export, cloud sync, backup or restore. Uninstalling can lose all of it. |
| Listening | Two bundled English Kokoro voices, follow mode, tap to seek, pause/resume, previous/next, 1×, 1.5× and 2×, passage pinning | Passage-level highlighting. No word timestamps, background player, lock-screen controls or guaranteed gapless playback. |
| Appearance | Light, sepia, dark and OLED themes, text size, spacing, margins, sans serif, motion and haptic preferences | Controls live in context. A consolidated Settings screen, widgets and launcher shortcuts are future work. |

## What changed after the 0.4 test

The owner reported uneven title transitions, a sheet handle that did nothing, and stutter when navigating between books and pages. Preserve these specific behaviors in regression tests.

1. Library, Collections and Search share the same fixed title alignment and transition. Each list retains its own scroll position. Tapping the active tab returns to the top.
2. A sheet tracks a downward pull from its header in stationary coordinates. Short pulls spring back. A longer pull or fling dismisses it. The handle also accepts a tap. The scrim and Android Back still work. The redundant sheet X is gone. The reader retains its own close control.
3. Paginated reading moves the visible leaf and neighbor together. Direction reversal, zoom, selection, continuous scrolling and reduced motion need to coexist. Opening and closing should preserve the shelf location and the last reading position.
4. Listening replaces the normal dock. The reader should be able to pause inside a sentence, tap another passage to resume there and return to a saved passage paused.

## Research-paper listening

The owner wants a two-column paper read in the sequence a human would follow, without hearing code syntax, raw formulas or graph labels. In 0.5 the PDF extractor flattens each page before narration. The [implementation plan](docs/research-paper-listening.md) covers layout recovery, what to speak, how to inspect skipped blocks and how to keep existing passage bookmarks valid.

Use the [live task table](docs/research-paper-listening.md#live-implementation-tracker) to pick up this work and record progress. It is the source of truth for this feature. The [synthetic two-column example](motion/checks/fixtures/research-columns.json) specifies expected reading order, spoken text and intentional omissions. It is a test specification, separate from the current app.

## Recommended next work

**First, finish the Android foundations.** The following sequence is a proposal based on the owner's roadmap. It avoids coupling another feature release to an untested storage migration.

1. **Validate the upgrade and reconcile data.** Start with a disposable 0.4 library. Test 0.5 with the matching signing key, or build both revisions with a common test key on an isolated device. Check every old book, progress position, note and collection. Interrupt an import and a removal. Test missing private files, revoked permissions and low storage. Report inconsistencies without silently removing user data.
2. **Support several connected folders.** Read [the current storage contract](docs/architecture.md#where-data-lives). Introduce a versioned migration from the single tree preference and catalog v1. Preserve the existing grant, source links, removal markers and IDs. Give each folder refresh, status and unlink controls. Test overlapping trees, renamed documents, inaccessible providers and two sources with identical bytes. Unlinking one folder must leave other grants, existing copies and annotations usable.
3. **Measure library startup and transfers.** Compare small and thousand-book libraries, cold and warm starts, memory after repeated switches and time to first usable shelf. Prioritize paged metadata reads and on-demand covers if startup data warrants them. Measure on a phone before claiming fluidity.
4. **Validate listening end to end.** Measure first-use extraction, tap-to-first-audio, gaps at all speeds, audio focus loss and seek during synthesis. Use the [research-paper acceptance set](docs/research-paper-listening.md#acceptance-set) for multi-column PDFs, skipped content and transitions through empty pages. Decide whether to add a foreground playback service and media session after this baseline.
5. **Protect reading data.** Design a versioned export and restore format with a round-trip test before destructive migrations. Include books or a reliable way to reconnect them, progress, notes, pins, highlights, history and collection membership. Local file paths and persisted Android URI grants cannot simply be copied to a second device.

### Longer-term direction

| Milestone | Intended scope |
| --- | --- |
| 0.6 | Research-paper narration and shared page geometry for PDF search, selection, highlights and annotations. Decide OCR scope separately. |
| 0.7 | EPUB fidelity, navigation, format coverage and reading customization. |
| 0.8 | Backup and restore, annotation export, accessibility, widgets and shortcuts. Bring data protection forward if storage changes require it. |
| 0.9 | Reliability, device profiling, large libraries, battery and memory pressure tests. |
| 1.0 | Resolve distribution rights, production signing, upgrade strategy, release checks and distribution. |

Cloud sync, desktop distribution and a default-reader role have no committed implementation. Android determines available handlers and the user chooses defaults.

## Evidence and history

- [Identity decision](https://github.com/3akare/milton/commit/8b5383d) → [library studies](https://github.com/3akare/milton/commit/65f81fb) → [first Android prototype](https://github.com/3akare/milton/commit/c1b3eb8) → [measured pagination](https://github.com/3akare/milton/commit/0cf70e3) → [bounded prefetch](https://github.com/3akare/milton/commit/bc02005) → [0.4](https://github.com/3akare/milton/commit/a2a8cc6) → [0.5 changes](https://github.com/3akare/milton/compare/a2a8cc6...811eb31).
- The [verification record](docs/cloud-build.md#verification-record-for-05) separates package checks, host tests and unverified phone behavior. The APK, recordings, sample audio, local test key and downloaded model files are outside Git. A fresh agent can work from the repository and the documented public build dependencies.

# Milton Android handoff

Read this, then the [delivery tracker](docs/implementation-plan.md#delivery-tracker), which lists done, doing and to do for every version. State as of 30 December 2026.


**Latest: [v0.8](https://github.com/3akare/milton/releases/tag/v0.8) is published** from dc04c96, with every CI job green. The owner tried it on their phone: it looks good, but the audio is slow to start, stops between sentences and does not flow. **Next: [the plan for v0.9](docs/v0.9-plan.md). Approved and in progress: everything in 0.9 except the cloud and the computer app.** Older notes below that call 0.8 unpublished, and the agent table, are out of date. No agents are running.

To continue with a new agent, give it [this prompt](docs/next-agent-prompt.md). Work that never reached the app is saved in [docs/unmerged](docs/unmerged/README.md).

## Where things stand

- **Latest numbered release:** [v0.7](https://github.com/3akare/milton/releases/tag/v0.7), commit [d20afa5](https://github.com/3akare/milton/commit/d20afa5). The owner tried 0.7 on their phone, and their feedback sets the work for 0.8.
- **Next release:** v0.8. It is not published, and the owner asked for it to be finished now. Work started on 0.9 and 1.0 is paused until then.
- **Focus:** finish 0.8 now, and get the Android app running perfectly. Work for later versions is paused until 0.8 is out. [Books in the cloud](docs/cloud-sync.md) and the computer app are parked until about 3 January 2027; do not ask about them before then. Licences, upgrades, privacy and release checks belong to every release.
- **The [rolling test link](https://github.com/3akare/milton/releases/download/test/Milton.apk) is not v0.8.** It holds an early 0.8 snapshot from [87f094b](https://github.com/3akare/milton/commit/87f094b) with none of the fixes from the 0.7 feedback. Its emulator check failed at the restore step.
- **Integration branch:** `claude/pensive-faraday-812wfc`. At [7b3f2e3](https://github.com/3akare/milton/commit/7b3f2e3) no app build has completed since 87f094b’s. It holds a stopgap with two quick voices and a Heart and George file that was never published, so that file cannot be downloaded. `main` is behind and holds nothing after the 0.5 era plans.
- **Licence:** MIT ([LICENSE](LICENSE)). Bundled parts keep their own terms (REL-3). The chosen voice, not yet merged, is under Open RAIL-M, which restricts some uses and is not an open-source licence; the owner has to be told.
- **Before pushing app changes:** run [device.py](motion/checks/device.py) on a local Android emulator. One without hardware acceleration boots on the build machine, slowly; in 0.6 it was too slow to finish speech synthesis, so note which steps did not finish.
- **Signing:** CI has signed with the owner's permanent key since 30 December 2026 ([signing](docs/cloud-build.md#ci-builds-and-releases)). v0.7 was the first release with it. Builds older than that must be uninstalled once. The owner should keep an offline copy of the key; losing it ends updates for every installed copy. [Upgrade facts and the release checklist](docs/cloud-build.md#upgrades).
- **Phone evidence:** the only physical phone results are the owner's own reports. Everything else is host or emulator checks.

## Who is doing what

| Agent | Branch | Work |
| --- | --- | --- |
| main (coordinator) | `claude/pensive-faraday-812wfc` | No page-turn flash (including Android’s automatic dark mode), no reading-time estimates, arrows only where they open a page, Continue reading ring. Merges, runs CI and publishes. |
| voice | `wt-voice` | One fast bundled voice. Removes the voice list, phone voice and optional voice files. Committed as `f334260` (Supertonic 2), not merged. |
| listen | `wt-listen` | Transcript of the whole document. No silently missing PDF text. |
| marks | `wt-marks` | Highlights of exactly the selected words, and notes on them. |
| speech | `wt-speech` | Narration that reads like a person: text cleanup before the voice. |
| reliable | `wt-reliable` | 0.9: reliability, large libraries, battery, memory, device measurement. Paused until 0.8 is out. |
| release | `wt-release` | 1.0: rights, signing, upgrades, release checks, privacy, distribution. |
| docs | `wt-docs` | This handoff and the tracker. |

reliable and release review each other's work. The `wt-` branches were local to the session and not pushed. If they are gone, check the integration branch for merges and redo what is missing from the tracker.

| If you need to… | Start here |
| --- | --- |
| Choose the next task and record progress | [Delivery tracker](docs/implementation-plan.md#delivery-tracker) |
| Handle Markdown, TXT and Android defaults | [Format coverage and opening behavior](docs/documents.md) |
| The voice chosen, the others and the timings | [Voice decision](docs/voice-packs.md) |
| Books in the cloud and the computer app (parked) | [Cloud design](docs/cloud-sync.md) |
| Download a CI build or publish a release | [CI builds and releases](docs/cloud-build.md#ci-builds-and-releases) |
| Build or test on a fresh cloud machine | [Cloud build and verification](docs/cloud-build.md) |
| Trace an import, page turn, annotation or narration callback | [Architecture and persisted data](docs/architecture.md) |
| Find the actual controls, file limits or device checklist | [Android reading guide](motion/README.md) |
| Understand motion, typography and dependencies | [Design and dependency sources](motion/SOURCES.md), [visual studies](concepts/README.md), [identity](README.md#identity) |

## What the owner chose

Milton should feel like a quiet personal library. Take the quick access and clarity of Apple Books and use translucent controls where they help. Keep covers and text dominant. Favor consistent spacing, readable type, restrained press feedback and gestures that immediately follow the finger. Keep commonly used actions easy to find without permanently adding controls to the reading page.

- Ship Android first. A computer app comes later. There is no current iOS deliverable. The desktop target exercises shared code and has a basic TXT picker. It has no equivalent Android storage or speech backend.
- Blood was explored early. The checked-in app uses Kotlin Multiplatform and Compose Multiplatform, with Android APIs for files, rendering and audio. A Blood checkout is unnecessary.
- Use the black, geometrically centered Newsreader **M** on white. The earlier Bodoni and optical-offset studies are historical. In the app, Newsreader is the display face and Source Serif 4 is the default prose face. See [launcher artwork](icons/Newsreader/) and [the alignment comparison](Milton-comparison.png).
- Books stay local unless the reader chooses to upload them. v0.7 and 0.8 have no account, server, analytics or Internet permission. [Cloud upload](docs/cloud-sync.md), when built, adds a Google sign-in and the Internet permission, with no server of ours. Users are never asked about that permission and the owner has no objection to it. A user-selected document provider or dictionary can have its own network behavior.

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
- **No reading-time estimates.** Do not show “minutes left” anywhere. Show the page and total, or the percentage. The owner asked why Milton seems to avoid pages, then said it may be because the samples they were given were not PDFs.
- **Page turns must not flash.** In 0.7 the owner saw the page go dark, then bright, on every swipe, and wants a better transition.
- **Use the best voice, and credit it.** Milton is open source and not for sale, so give full credit and include the licence wherever it is due. A voice marked “all rights reserved” (Piper’s Alan) still cannot ship, because credit alone does not grant permission. The owner wants it shipped and said “give me the best”.
- **Working method:** run about three agents in parallel, each on Opus 5.6 at high effort, with one coordinator merging their work. Write down every preference the owner states here, on the day they state it. Do not waste time.
- **0.9 and 1.0 ran alongside 0.8:** three more agents, two that work and cross-check each other and one (the owner suggested Sonnet) that documents. Paused later the same day until 0.8 is out (below).
- Give builds as GitHub release links, never as files in the chat. Keep updates short and plain.
- **2026-12-30:** “Pipelines must not keep failing: the owner gets an email for each failed or cancelled run.”
- **2026-12-30:** “Narration must read like a person, as Google’s does. It read a full stop aloud as ‘dot’. Do not add an LLM unless it is the best approach.”
- **2026-12-30:** “Give regular, plain progress updates: what is done, what is being worked on, what is next. The owner should not have to ask.” Give them as a list of done, doing and to do, **for all versions**, not only the next one.
- **2026-12-30:** Licensing, testing and publishing are not a version of their own. **The licence is MIT.** The owner tests on their phone and reports back if it is bad.
- **2026-12-30:** **Books in the cloud,** the way Apple Books does it. “Save the book on the cloud, and then when I open the app I should be able to download it.” A book is imported and stays local; the reader can choose to upload it, and any other signed-in device sees it and can download it. **Books only:** no syncing of reading place, notes, highlights, bookmarks or collections; the reader will remember the page. The local database stays. Call the action “Upload to Cloud” or something as calm, not “Upload to Drive”. It goes to a folder for Milton in the reader's own Google Drive, with no server for the owner to run, and Milton goes online only to sign in, upload, list and download. Don't over-engineer it. ([Design](docs/cloud-sync.md).)
- **2026-12-30:** Sync and the computer app are for later, within about four days. Until then, focus only on getting the Android app running perfectly.
- **2026-12-30:** The owner heard a sample of the new voice (Supertonic 2, speaker 6) and approved it: “It sounds really good.” They have not heard it in the app.
- **2026-12-30:** **Any phone must play speech well.** Do not answer with “if your phone can’t keep up”; solve it. Prepare speech before Play is pressed and keep it saved, so coming back plays at once without making it again. *(Being built, VOICE-1.)*
- **2026-12-30:** **No status words on the listening screen.** “Preparing speech…” at the bottom left felt lame. The pause button curls into a circle, joins, spins while loading, then parts back into pause when sound starts. *(Being built, UX-9.)*
- **2026-12-30:** Declutter the whole app: very minimalist, with features that feel fluid.
- **2026-12-30:** Finish 0.8 now. Work for later versions is paused until it is out.
- **2026-12-30:** Talk in plain, simple English, like a person. Be explicit and give the details; do not summarize them away or use jargon.
- **2026-12-30:** Raise known gaps with the owner; do not leave them in a document. Do not narrow the owner's scope in the name of minimalism. Plans already discussed stay in the plan unless the owner drops them.
- **2026-12-30:** Write up all findings and plans, and push them to GitHub where they belong.
- **2026-12-31:** **Write the plan and push it before building.** Do not build or fix anything until the owner says so.
- **2026-12-31:** The voice must carry meaning from one sentence into the next. Speech must start at once and never stop between sentences.
- **2026-12-31:** Search belongs in the library, in place, not on its own page. No repeated lists, no button without a clear use, and an arrow only where a page opens.
- **2026-12-31:** Decide design questions from Apple’s design sense and what the owner has already said. Do not hand small choices back as questions.

## Mistakes not to repeat

Earlier agents did each of these. Plans were not written down, so check this list and the one above before building.

| What happened | Rule |
| --- | --- |
| A heavy voice shipped as the default without a test on a slow phone. The owner waited 3–5 minutes per sentence with George. | Measure speed on the slowest target before anything becomes the default. A server or emulator timing does not count as a phone. |
| Voices nobody asked for were added. | Build only what was asked. One thing where one will do. |
| The transcript covered one page only. | Test listening on a real multi-page document, start to end. |
| Arrows were used as decoration. | Every symbol has a job. An arrow means “this opens another page”. |
| A highlight marked a whole paragraph. | Mark exactly the selected words. |
| Page notes could not be seen. | What the reader saves must show where they saved it, without opening anything. A note belongs to selected words. |
| 0.6 removed the working page arrows without being asked. 0.7 restored them. | Never remove a working control unless the owner asks. |
| A request to upload a book and download it elsewhere was turned into a full state-sync design and explained in jargon. | Build what was asked, explain it in plain words and offer extras separately. |
| Sync sat in the docs as “no committed implementation” and was never raised with the owner. | Raise known gaps with the owner. A line in a document is not raising it. |
| Planned work was dropped or deferred as something nobody had asked for. | Minimalism limits extra UI and variants. It never removes the owner's scope. |
| GitHub was used for trial and error, which sent the owner about 20 failure and cancellation emails. | Check locally. Push only finished batches. Never push experiments. Never cancel runs to tidy up. See [before you push](docs/cloud-build.md#before-you-push). |

## What works and where it stops

This describes the app code on the integration branch at 7b3f2e3. It changes as the 0.8 work is merged.

| Area | Current implementation | Boundaries |
| --- | --- | --- |
| Library | Continue reading, cover grid, collections, favorites, history, elapsed time, sort and title/author/format search | Search filters the in-memory book list. History time includes foreground idle time. Large libraries are not measured on a phone. |
| Android entry points | System picker, Open with, Share, multiple attachments, linked folders, a Continue reading widget and a launcher shortcut | All routes import private copies. There is no temporary open-in-place mode or whole-device scan. Providers must supply readable URIs. |
| Folder management | Persistent read grant, recursive checks on foreground entry, manual refresh, duplicate detection, unlink and confirmed removal, for any number of folders | No continuous background watcher. Changes can create a new edition. A book whose private copy is gone is listed, not repaired. No full cache manager. |
| Reading | PDF with pinch zoom, sharp tiles, column fit, search, selection, highlights and outline. Continuous or swiped pages. Reflowable EPUB, Markdown, TXT, FB2, Word and web pages, image-based CBZ and limited CBR | The owner saw page turns flash in 0.7. “Minutes left” still shows in text books. EPUB styling is partial. Scans have no OCR. No editing or form filling. |
| Annotations | Page bookmarks, notes, highlights in text and PDF, saved passages in the transcript. Backup and restore of the whole library, and notes shared as text | The owner reports highlights covering a paragraph and page notes that cannot be seen. Restore has not passed an emulator check. Backups are made by hand. Uninstalling without one loses everything. No cloud sync. |
| Listening | Stopgap voice list (see above). Column-aware PDF order, about three minutes prepared ahead, finished speech saved, screen-off playback with lock-screen controls, follow mode, seek, 1×, 1.5× and 2×, passage pinning, sleep timer | The PDF transcript shows one page at a time. Speed on a slow phone is the main failure reported. The owner heard a full stop read as “dot”. No word timestamps. |
| Appearance | Follows Android light or dark. Light, sepia, dark and OLED themes, optional PDF tint, text size, spacing, margins, sans serif, motion and haptic preferences | The widget has not been seen on a real launcher. |

## What changed after the 0.4 test

The owner reported uneven title transitions, a sheet handle that did nothing, and stutter when navigating between books and pages. Preserve these specific behaviors in regression tests.

1. Library, Collections and Search share the same fixed title alignment and transition. Each list retains its own scroll position. Tapping the active tab returns to the top or exits a nested collection first.
2. A sheet tracks a downward pull from its header in stationary coordinates. Short pulls spring back. A longer pull or fling dismisses it. The handle also accepts a tap. The scrim and Android Back still work. The redundant sheet X is gone. The reader retains its own close control.
3. Paginated reading moves the visible leaf and neighbor together. Direction reversal, zoom, selection, continuous scrolling and reduced motion need to coexist. Opening and closing should preserve the shelf location and the last reading position.
4. Listening replaces the normal dock. The reader should be able to pause inside a sentence, tap another passage to resume there and return to a saved passage paused.

## Research-paper listening

The owner wants a two-column paper read in the sequence a human would follow, without hearing code syntax, raw formulas or graph labels. 0.6 orders and filters each page this way. What is left out on purpose must stay distinct from text lost by mistake, which must not happen. The [plan and task table](docs/research-paper-listening.md#live-implementation-tracker) track this feature. The [synthetic two-column example](motion/checks/fixtures/research-columns.json) specifies expected reading order, spoken text and intentional omissions. The host checks run it.

## Next work

The [delivery tracker](docs/implementation-plan.md#delivery-tracker) is the work queue, with exit checks.

1. Finish and merge the 0.8 rows. Run the checks locally, including `device.py` on an emulator, then get a green CI run, device job included, on the commit to be released.
2. Publish v0.8 ([how](docs/cloud-build.md#ci-builds-and-releases)) and ask the owner to try it on their phone. Listening comes first.
3. Keep to the Android app. Cloud upload and the computer app wait until the owner returns to them.

Do not treat a clean-install success as proof of a safe upgrade. Cloud upload and the computer app are not built. Android has no generic document-reader role. Milton registers for compatible intents and the user can choose Always when Android offers it. See [default-handler limitations](docs/documents.md#what-a-reader-can-do-today).

## Evidence and history

- [Identity decision](https://github.com/3akare/milton/commit/8b5383d) → [library studies](https://github.com/3akare/milton/commit/65f81fb) → [first Android prototype](https://github.com/3akare/milton/commit/c1b3eb8) → [measured pagination](https://github.com/3akare/milton/commit/0cf70e3) → [bounded prefetch](https://github.com/3akare/milton/commit/bc02005) → [0.4](https://github.com/3akare/milton/commit/a2a8cc6) → [0.5 changes](https://github.com/3akare/milton/compare/a2a8cc6...811eb31) → [0.5 to 0.7](https://github.com/3akare/milton/compare/811eb31...d20afa5).
- The verification records for [0.8](docs/cloud-build.md#verification-record-for-08), [0.7](docs/cloud-build.md#verification-record-for-07), [0.6](docs/cloud-build.md#verification-record-for-06) and [0.5](docs/cloud-build.md#verification-record-for-05) separate package checks, host tests, emulator runs and unverified phone behavior. The APKs, recordings, sample audio, keys and downloaded model files are outside Git. A fresh agent can work from the repository and the documented public build dependencies.

## Working within the owner's budget

30 December 2026: agents used up most of the owner's allowance. Stop each agent as soon as it is done, keep few running, and avoid long measurements. The owner asked that GitHub carry the Android device test instead of a local emulator. Pictures sent to the owner must be real Android screens: the desktop drawing uses a wide font and looked squeezed.

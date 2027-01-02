# Milton Android handoff

Read this, then the [delivery tracker](docs/implementation-plan.md#delivery-tracker), which lists done, doing and to do for every version. State as of 1 January 2027.


**Latest: [v0.9](https://github.com/3akare/milton/releases/tag/v0.9),** published 31 December 2026. It answers the owner’s feedback on 0.8 and holds everything planned except the cloud and the computer app. Every CI job passed ([record](docs/cloud-build.md#verification-record-for-09)). **The owner tried it on their phone with a large PDF:** the app and the audio are “really good”. Two faults: the first pages took long to appear, and the voice sounded muffled at the start, then cleared.

## Where things stand

- **Branch:** everything is on `main`, at the owner’s request of 1 January 2027: v0.9, the plain words and README from `claude/gallant-ramanujan-g1uhri`, the computer app, and the design review (UX-19). Work continues on `claude/pensive-faraday-812wfc`.
- **Rolling test build:** [Milton.apk](https://github.com/3akare/milton/releases/download/test/Milton.apk), refreshed by each push whose checks pass.
- **Computer app:** [published](https://github.com/3akare/milton/releases/tag/computer-v0.9) on 2 January 2027, after the owner’s yes. [How it is built](docs/computer.md), DESK-1. Waiting for the owner to try it on their own computer.
- **Next:** 0.9.1 (PERF-3, VOICE-5, LIB-2), then [books in the cloud](docs/cloud-sync.md).
- **Licence:** MIT ([LICENSE](LICENSE)). Bundled parts keep their own terms. The voice is under Open RAIL-M, which restricts some uses.
- **Signing:** CI signs with the owner's permanent key ([signing](docs/cloud-build.md#ci-builds-and-releases)). v0.7 was the first release with it. The owner should keep an offline copy. Losing it ends updates for every installed copy.
- **Phone evidence:** the only physical phone results are the owner's own reports. Everything else is host or emulator checks. The speed of the owner's phone is still unknown.

| If you need to… | Start here |
| --- | --- |
| Choose the next task and record progress | [Delivery tracker](docs/implementation-plan.md#delivery-tracker) |
| Handle Markdown, TXT and Android defaults | [Format coverage and opening behavior](docs/documents.md) |
| The voice chosen, the others and the timings | [Voice decision](docs/voice-packs.md) |
| The computer app: how it is built, checked and published | [Computer app](docs/computer.md) |
| Books in the cloud, not built | [Cloud design](docs/cloud-sync.md) |
| Download a CI build or publish a release | [CI builds and releases](docs/cloud-build.md#ci-builds-and-releases) |
| Build or test on a fresh cloud machine | [Cloud build and verification](docs/cloud-build.md) |
| Trace an import, page turn, annotation or narration callback | [Architecture and persisted data](docs/architecture.md) |
| Find the actual controls, file limits or device checklist | [Android reading guide](motion/README.md) |
| Understand motion, typography and dependencies | [Design and dependency sources](motion/SOURCES.md), [visual studies](concepts/README.md), [identity](CONTRIBUTING.md#identity) |

## What the owner chose

Milton should feel like a quiet personal library. Take the quick access and clarity of Apple Books and use translucent controls where they help. Keep covers and text dominant. Favor consistent spacing, readable type, restrained press feedback and gestures that immediately follow the finger. Keep commonly used actions easy to find without permanently adding controls to the reading page.

- Android is the first product. The [computer app](docs/computer.md) shares its screens, readers, storage keys and voice, for Windows, Macs with an Apple chip, and Linux. There is no current iOS deliverable.
- Blood was explored early. The checked-in app uses Kotlin Multiplatform and Compose Multiplatform, with Android APIs for files, rendering and audio. A Blood checkout is unnecessary.
- Use the black, geometrically centered Newsreader **M** on white. The earlier Bodoni and optical-offset studies are historical. In the app, Newsreader is the display face and Source Serif 4 is the default prose face. See [launcher artwork](icons/Newsreader/) and [the alignment comparison](Milton-comparison.png).
- Books stay local unless the reader chooses to upload them. v0.7 to 0.9 have no account, server, analytics or Internet permission. [Cloud upload](docs/cloud-sync.md), when built, adds a Google sign-in and the Internet permission, with no server of ours. Users are never asked about that permission and the owner has no objection to it. A user-selected document provider or dictionary can have its own network behavior.

## What the owner asked for

This is the standing brief. Add to it when the owner says something new, and check work against it before publishing.

- The reader should feel as polished and fluid as an Apple app. Gestures follow the finger, and nothing waits visibly.
- Settings is a page of its own, opened from the dock, with room for linked folders and, later, the cloud drive. Recordings for the owner go on a page they can play in the chat, not as downloads.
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
- Give builds as GitHub release links, never as files in the chat. Keep updates short and plain.
- **2026-12-30:** “Pipelines must not keep failing: the owner gets an email for each failed or cancelled run.”
- **2026-12-30:** “Narration must read like a person, as Google’s does. It read a full stop aloud as ‘dot’. Do not add an LLM unless it is the best approach.”
- **2026-12-30:** “Give regular, plain progress updates: what is done, what is being worked on, what is next. The owner should not have to ask.” Give them as a list of done, doing and to do, **for all versions**, not only the next one.
- **2026-12-30:** Licensing, testing and publishing are not a version of their own. **The licence is MIT.** The owner tests on their phone and reports back if it is bad.
- **2026-12-30:** **Books in the cloud,** the way Apple Books does it. “Save the book on the cloud, and then when I open the app I should be able to download it.” A book is imported and stays local; the reader can choose to upload it, and any other signed-in device sees it and can download it. **Books only:** no syncing of reading place, notes, highlights, bookmarks or collections; the reader will remember the page. The local database stays. Call the action “Upload to Cloud” or something as calm, not “Upload to Drive”. It goes to a folder for Milton in the reader's own Google Drive, with no server for the owner to run, and Milton goes online only to sign in, upload, list and download. Don't over-engineer it. ([Design](docs/cloud-sync.md).)
- **2026-12-30:** Sync and the computer app are for later, within about four days. Until then, focus only on getting the Android app running perfectly. **Changed 2027-01-01:** “Build the desktop app first.”
- **2027-01-01:** “Imagine you are the chief product and UI UX engineer at Apple.” Both the phone and the computer have to be the best looking and the easiest to use. See UX-19 for what that review changed.
- **2027-01-01:** The computer app needs a sidebar like Apple Books, as in the [agreed design](concepts/Milton-Desktop-hybrid.png), and never the phone’s dock. Look for an agreed design in `concepts/` before drawing anything.
- **2026-12-30:** The owner heard a sample of the new voice (Supertonic 2, speaker 6) and approved it: “It sounds really good.” They have not heard it in the app.
- **2026-12-30:** **Any phone must play speech well.** Do not answer with “if your phone can’t keep up”; solve it. Prepare speech before Play is pressed and keep it saved, so coming back plays at once without making it again. 
- **2026-12-30:** **No status words on the listening screen.** “Preparing speech…” at the bottom left felt lame. The pause button curls into a circle, joins, spins while loading, then parts back into pause when sound starts. 
- **2026-12-30:** Declutter the whole app: very minimalist, with features that feel fluid.
- **2026-12-30:** Talk in plain, simple English, like a person. Be explicit and give the details; do not summarize them away or use jargon.
- **2026-12-30:** Raise known gaps with the owner; do not leave them in a document. Do not narrow the owner's scope in the name of minimalism. Plans already discussed stay in the plan unless the owner drops them.
- **2026-12-30:** Write up all findings and plans, and push them to GitHub where they belong.
- **2026-12-31:** **Write the plan and push it before building.** Do not build or fix anything until the owner says so.
- **2026-12-31:** The voice must carry meaning from one sentence into the next. Speech must start at once and never stop between sentences.
- **2026-12-31:** Search belongs in the library, in place, not on its own page. No repeated lists, no button without a clear use, and an arrow only where a page opens.
- **2026-12-30:** The owner heard the paragraph reading beside v0.8’s and prefers it.
- **2026-12-30:** The notification must show the Newsreader M, not another letter shape.
- **2026-12-30:** **Nothing in the app that Apple would not put there.** No licence page, legal line, diagnostic readout or long explanation. “We’re building a fucking app.” “Would Apple put all that slop?” But “minimalist without removing partly important info”: keep one short sentence where the reader would otherwise have to guess, such as what a restore does. An agent had added all four. Licence texts stay inside the APK and on GitHub.
- **2026-12-31:** **Settings is the third button in the dock,** with no back arrow. The owner had suggested it after 0.8 and the plan ignored it. A percentage shows as few digits as it needs: 0%, 1%, 42%.
- **2026-12-31:** Decide design questions from Apple’s design sense and what the owner has already said. Do not hand small choices back as questions.
- **2027-01-01:** The owner likes how folders are linked, and suggested that Milton also make a folder of its own to keep its books in. They were not sure whether an imported PDF stays, so the app does not make that clear.

- **2026-12-31:** **All words must be simple, easy to read and short enough to carry the message, at a grade 4 level.** This covers the app, the README and chat.
- **2027-01-01:** **Do not explain what people can already see.** “Tap ⋯ on a book, then…” was “really dumb”. The symbol is enough. An empty list just says it is empty.
- **2027-01-01:** **The README is for people who use Milton,** with a short moving picture near the top. Nobody cares that it uses Kotlin. Notes for builders live in [CONTRIBUTING.md](CONTRIBUTING.md).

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

This describes v0.9.

| Area | Current implementation | Boundaries |
| --- | --- | --- |
| Library | Continue reading, cover grid, search in place, sort, favorites, collections that can be renamed, emptied and deleted | Not measured on a phone. The emulator opened 5,000 books in about 5 seconds. |
| Settings | A page of its own in the dock: linked folders, appearance, reading, backup and storage | The cloud drive will join the folders there. |
| Android entry points | System picker, Open with, Share, several attachments, linked folders, a widget and a launcher shortcut | Every route imports a private copy. No whole-device scan. |
| Folders | Any number, with subfolders. Checked when Milton returns to the front. Changed files are read again | No background watcher. Untested with real cloud providers. |
| Reading | PDF with pinch zoom, search, selection, highlights and outline. EPUB, Word, RTF, OpenDocument, FB2, Markdown with its source, TXT, web pages, CBZ and CBR | EPUB styling is partial. No editing or form filling. |
| Scanned pages | Read on the phone, then listened to, searched and highlighted like any page | Latin alphabet. Not sideways pages or handwriting. |
| Annotations | Highlights and notes on exact words, bookmarks, saved passages, backup and restore, notes shared as text | Backups are made by hand. Uninstalling without one loses everything. |
| Listening | One voice, whole paragraphs, the whole document, speech made ahead and saved, screen-off playback, sleep timer, 1×, 1.5× and 2× | Not timed on the owner’s phone. English only. No word timestamps. |
| Appearance | Follows Android’s theme, or light, sepia, dark and black. PDF tint, text size, spacing, margins, sans serif, motion and vibration | The widget has not been seen on a real launcher. |

## What changed after the 0.4 test

The owner reported uneven title transitions, a sheet handle that did nothing, and stutter when navigating between books and pages. Preserve these specific behaviors in regression tests.

1. Library, Collections and Settings share the same fixed title alignment and transition. Each list keeps its own scroll position. Tapping the active tab returns to the top.
2. A sheet tracks a downward pull from its header in stationary coordinates. Short pulls spring back. A longer pull or fling dismisses it. The handle also accepts a tap. The scrim and Android Back still work. The redundant sheet X is gone. The reader retains its own close control.
3. Paginated reading moves the visible leaf and neighbor together. Direction reversal, zoom, selection, continuous scrolling and reduced motion need to coexist. Opening and closing should preserve the shelf location and the last reading position.
4. Listening replaces the normal dock. The reader should be able to pause inside a sentence, tap another passage to resume there and return to a saved passage paused.

## Research-paper listening

The owner wants a two-column paper read in the sequence a human would follow, without hearing code syntax, raw formulas or graph labels. 0.6 orders and filters each page this way. What is left out on purpose must stay distinct from text lost by mistake, which must not happen. The [plan and task table](docs/research-paper-listening.md#live-implementation-tracker) track this feature. The [synthetic two-column example](motion/checks/fixtures/research-columns.json) specifies expected reading order, spoken text and intentional omissions. The host checks run it.

## Next work

The [delivery tracker](docs/implementation-plan.md#delivery-tracker) is the work queue, with exit checks.

1. v0.9.1, after the computer app: the two faults above, PERF-3 and VOICE-5 in the tracker, and the Milton folder, LIB-2.
2. Books in the cloud, SYNC-1 to SYNC-3, on the phone and the computer. First check that one client sees the files of the other.

Do not treat a clean-install success as proof of a safe upgrade. Cloud upload is not built. Android has no generic document-reader role. Milton registers for compatible intents and the user can choose Always when Android offers it. See [default-handler limitations](docs/documents.md#what-a-reader-can-do-today).

## Evidence and history

- [Identity decision](https://github.com/3akare/milton/commit/8b5383d) → [library studies](https://github.com/3akare/milton/commit/65f81fb) → [first Android prototype](https://github.com/3akare/milton/commit/c1b3eb8) → [measured pagination](https://github.com/3akare/milton/commit/0cf70e3) → [bounded prefetch](https://github.com/3akare/milton/commit/bc02005) → [0.4](https://github.com/3akare/milton/commit/a2a8cc6) → [0.5 changes](https://github.com/3akare/milton/compare/a2a8cc6...811eb31) → [0.5 to 0.7](https://github.com/3akare/milton/compare/811eb31...d20afa5).
- The verification records for [0.9](docs/cloud-build.md#verification-record-for-09), [0.8](docs/cloud-build.md#verification-record-for-08), [0.7](docs/cloud-build.md#verification-record-for-07), [0.6](docs/cloud-build.md#verification-record-for-06) and [0.5](docs/cloud-build.md#verification-record-for-05) separate package checks, host tests, emulator runs and unverified phone behavior. The APKs, recordings, sample audio, keys and downloaded model files are outside Git. A fresh agent can work from the repository and the documented public build dependencies.

## Working within the owner's budget

30 December 2026: agents used up most of the owner's allowance. Stop each agent as soon as it is done, keep few running, and avoid long measurements. The owner asked that GitHub carry the Android device test instead of a local emulator. Pictures sent to the owner must be real Android screens: the desktop drawing uses a wide font and looked squeezed.

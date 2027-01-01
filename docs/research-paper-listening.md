# Listening to research papers

Since 0.6 Milton orders columns and filters technical blocks page by page; the table below tracks what remains. The later sections are the original design and describe 0.5 as the starting point. [Project handoff](../HANDOFF.md) · [Current architecture](architecture.md) · [Build and tests](cloud-build.md)

## What the reader should hear

On an English paper, read the title and abstract once, finish the left column, then continue at the top of the right column. If a sentence crosses that boundary, say it as one sentence. A full-width section heading can start a new layout halfway down the page. Re-evaluate the columns below it. Do not jump between adjacent lines just because they share a baseline.

For example, a left column ends with “We recorded” and the right column starts with “the time to the first match.” The listener should hear **“We recorded the time to the first match.”** When a graph follows, read its short caption once, skip the axis ticks and return to the argument. Never invent a description of the trend. Keep the figure available to inspect.

**The owner's priorities** are correct reading order, fluent prose, no recitation of code or mathematical punctuation, and simple control over playback. The defaults below are proposals to test. Keep the original document intact, keep processing offline and let the reader recover anything omitted from speech.

## Live implementation tracker

Update this table in place. Each row has a stable ID. Keep the current status here so other guides can link to it without maintaining another copy.

| ID | State | Deliverable and exit check | Next action or evidence |
| --- | --- | --- | --- |
| RP-01 | Host verified | Executable layout tests. A known-correct order passes in four input orders, with single-column, three-column and table controls. | [PageChecks.kt](../motion/src/desktopMain/kotlin/milton/PageChecks.kt). Add a rotated page. |
| RP-02 | In progress | Positioned extraction. [PdfDocument.kt](../motion/src/androidMain/kotlin/milton/PdfDocument.kt) reads glyph boxes and figures with PDFBox. A generated two-column PDF produced the right order on an Android 11 emulator. | Compare boxes with rendered pages for crop, rotation and unusual fonts. |
| RP-03 | Host verified | Reading order in [PageText.kt](../motion/src/commonMain/kotlin/milton/PageText.kt): gutter detection, then recursive columns. | Sentences that cross a page are joined, and a box beside a column is read by itself. A sentence interrupted by a footnote at the foot of the page is still read in two parts. |
| RP-04 | Host verified | Code, display math, figures, references, running headers and citation markers are silent. Numbers, percentages, units and intervals are spoken. Shaded panels, sidebars, tables, forms, slides and typewriter pages are read. | [PageChecks.kt](../motion/src/desktopMain/kotlin/milton/PageChecks.kt). A PDF whose fonts have no letter codes (TAMReview) needs OCR. Its garbled lines are silent. |
| RP-05 | Host verified | The transcript covers the whole document. Tapping, following, pausing and seeking work across pages, and silent, blank or damaged pages are passed over. A 500-page file keeps at most 81 pages. | The listening section of [Preview.kt](../motion/src/desktopMain/kotlin/milton/Preview.kt). Time the first sentence and scroll a long paper on a phone. |
| RP-06 | Host verified | 0.5 pins are matched by their saved words. New pins use offsets from 1,000,000 up, so the two never mix. A pin with no match opens paused. | Test a real 0.5 to 0.6 upgrade. |
| RP-07 | Ready | Phone validation. Measure ordering, false omissions, buffering and memory on real PDFs in airplane mode. | Run the acceptance set below and record device results. |

### How to continue

1. Pick a ready row. At the start of work set it to **In progress** and note the working branch, current step and next check. If blocked, record the specific failure and the smallest step that would unblock it.
2. When handing off, update that same row with the last passing check, outstanding risk and exact next action. Link a test file, issue, PR or existing commit. Use **Host verified** or **Device verified** to distinguish the evidence. Do not call a layout simulation a phone test.
3. Move newly unblocked work to **Ready**. Update the [handoff](../HANDOFF.md) and [architecture](architecture.md) when behavior actually changes. Preserve a short history below for decisions that affect later work. Never add private documents, their contents or device identifiers to Git.

| Revision or work item | Change and evidence | Remaining work |
| --- | --- | --- |
| [0.5 baseline](https://github.com/3akare/milton/commit/811eb31) | Existing synthetic PDF tests cover transport, page advance, empty text and passage return. | They supply page strings and cannot detect scrambled columns. |
| Planning | Validated the example by accounting for all 19 input lines, 11 spoken cues, 7 silent lines and one inline omission. This checks the specification only. | RP-01 is the first implementation task. |

## Share of words read

Coordinator's host measurement on sample PDFs after [1d65b21](https://github.com/3akare/milton/commit/1d65b21), which reads text inside panels, tables and typewriter pages. It counts the share of each document's words that reach the voice. Not measured on a phone, and code, formulas and references are meant to be left out, so 100% is not the target for every paper.

| Sample | Before | After |
| --- | ---: | ---: |
| WARN report | 0% | 100% |
| nics table | 0% | 99% |
| senate table | 0% | 100% |
| typewriter page | 0% | 100% |
| 001003ED | 1% | 96% |
| TAMReview | 75% | 75% |
| bitcoin | not recorded | 90% |
| tracemonkey | 87% | 93% |
| freeculture | 75% | 89% |

Next: check that each missing word is left out by a stated rule, under LISTEN-1.

## What changes in the code

[Pages.extract](../motion/src/androidMain/kotlin/milton/MainActivity.kt) currently runs PDFBox with position sorting, converts the page to a string and removes some line-ending hyphens. [Listening.kt](../motion/src/commonMain/kotlin/milton/Listening.kt) splits that string into cues and sends the words to [Voice.kt](../motion/src/androidMain/kotlin/milton/Voice.kt). At that point the voice cannot see columns, fonts or graphs. Fix the input to speech before considering a different voice model.

### 1. Retain the page structure

- Add a positioned extraction path alongside [Pdf.extract](../motion/src/commonMain/kotlin/milton/Model.kt). Keep the current text path available for legacy pins and fallback. Respect document extraction permissions. Leave EPUB, TXT and FB2 on their existing source-offset path.
- In the Android adapter, collect PDFBox text positions before flattening. Record raw text, stable span IDs, page index, baseline, font metrics and bounds. Normalize coordinates against the visible crop box with rotation applied once. Preserve the transform back to the rendered page. Use trustworthy document tags, marked content, image regions and captions when available. Test whether the Android library exposes each signal. Missing structure is common.
- Keep geometry, ordering and content rules in shared Kotlin. Give the analyzer immutable pages, not an Android renderer. Keep source text and speech text separate. A cue can refer to several source ranges across lines, columns or pages. A line can contribute to two cues. Save the ordered source ranges, the spoken text, a content type, confidence and the reason for each omission.

### 2. Recover the argument in order

1. Group glyphs by baseline, writing direction and spacing relative to local font size. Deduplicate overlaid text. Identify recurring headers and footers using similar positions and repetition across nearby pages. A repeated scientific term alone is weak evidence.
2. Use validated tagged reading order when it agrees with the visible content. Otherwise detect sustained vertical gutters and aligned paragraph edges. Split into bands around spanning headings, abstracts, figures and tables. Recompute gutters in each band. A horizontal gap in a single equation does not establish two columns.
3. Read the columns in document language order, top to bottom within each. Start with English left-to-right. Keep a one-column figure within its column. A spanning figure belongs at a nearby paragraph boundary. Keep each caption with its object even when the PDF drawing order separates them.
4. Join wrapped lines conservatively. Dehyphenate only likely word breaks. Preserve compounds, negative signs, decimals, units and equation identifiers. Cross a column or page without an artificial pause when grammar and block type support a continuation. Do not join across a heading, footnote or unrelated paragraph.
5. If the order is uncertain, keep the text available and offer **Reading order → Auto / One column / Two columns / Original** for the current page. Remember overrides locally. Confirm low-confidence layouts with the reader instead of silently dropping paragraphs. Support mixed layouts without forcing a whole paper into the same mode.

### 3. Decide what reaches the voice

Use layout, typography, nearby language, labels and symbol patterns together. A single regex for brackets, short lines or digits risks deleting the result of a study.

| Content | Proposed default | Preserve or offer |
| --- | --- | --- |
| Titles, section headings, abstract, prose, lists and conclusions | Read once with natural pauses. Keep negation, qualifications and comparisons. | Keep section navigation. Avoid repeating running titles. |
| Code and pseudocode | Skip high-confidence blocks identified by indentation, alignment, syntax and style. Keep the sentence that introduces the listing. | An unobtrusive **Code** row opens the original. Speak a short inline identifier when it matters to the sentence. |
| Display equations, matrices and derivations | Skip raw notation. If prose points to a numbered equation, retain “equation three” once. | Show the exact formula and label on demand. Use a neutral “equation” cue only if silence would break the sentence. Never infer the formula's meaning. |
| Inline math, statistics and quantities | Speak unambiguous expressions naturally. Keep signs, units, inequalities and uncertainty. For example, “p < 0.05” becomes “p less than zero point zero five.” | Distinguish intervals such as “[2, 5] ms” from citations. Preserve ambiguous expressions for inspection. Do not guess an expansion. |
| Graphs, diagrams and images | Suppress tick values, legends and labels inside the graphic. Read a concise author caption once at a natural break. | Use author-supplied alternative text when useful and nonduplicative. For an unlabeled graphic, offer **View figure**. Never fabricate a conclusion. |
| Tables | Read the table title or short caption once. Skip the matrix of raw cells. | Offer the original. Only read selected rows with headers and units when associations are reliable. |
| Citations, footnotes, references and metadata | Omit high-confidence citation clusters, running page numbers and repetitive boilerplate. Keep meaningful author names, dates and prose references. | Leave notes and references accessible. Skip a recognized bibliography as a section, then resume at subsequent substantive material such as an appendix. |
| Scans, corrupted text or restricted extraction | Distinguish missing text, extraction failure and denied access. Avoid reading garbage. | Explain briefly, offer the page and Next. OCR is separate work. Never bypass document restrictions. |

For uncertain body text, prefer preserving it over deleting it. For isolated symbol-heavy material that cannot be spoken safely, offer a visible inspection row. Keep a reason for both classification and suppression. Preserve a route to the original even when filtering is enabled.

### 4. Maintain the reader's place

- Keep the same compact listening dock and two offline voices. Put reading-order and optional inclusion controls in a small listening sheet. Default to prose and concise captions. A user can inspect a skipped object without hearing “skipped” at every interruption.
- Tapping a spoken passage seeks immediately. Tapping a skipped block pauses, opens the original region and returns to the previous playback position on dismissal. Offer **Read once** for available text. Retain the previous paused or playing state. Provide accessible labels and tap alternatives.
- Follow audio that actually starts. Keep the current cue highlighted while the next cue is being synthesized. Preserve pause within a sentence, speed, voice selection and previous/next. Discard stale callbacks after seeks. Never replay a cross-page cue when loading its second page.
- Make anchors independent of the filtered transcript index. Preserve the 0.5 page and extracted offset, then add versioned source bounds and text context for new anchors. Map old offsets against the legacy extractor first. If the match is ambiguous, open the original page paused and offer a choice. Avoid destructive rewrites. Share this geometry with future PDF search and visual highlights.
- Analyze the current page on a worker and prepare at most the next page initially. Reuse nearby results with a bounded cache keyed by book identity, page, extraction version and layout override. Separate analysis from speech settings. Cancel stale requests, release PDF resources and avoid competing with visible page rendering. Do not wait for analysis of the whole paper to start listening.
- A page containing only intentionally omitted blocks should advance once without creating an empty utterance or an infinite loop. A true scan or failed extraction needs a clear state. Stop cleanly at the end of the paper.

## Acceptance set

[The fixture](../motion/checks/fixtures/research-columns.json) is original, synthetic test input and expected output. [PageChecks.kt](../motion/src/desktopMain/kotlin/milton/PageChecks.kt) reads it. Feed only the page, lines and regions to the analyzer. Reserve `expected` for assertions. Input line order deliberately alternates columns. Test again with shuffled input and renamed IDs. No algorithm should depend on the fixture's names.

- **Order and coverage.** Assert the expected source order, cue text and source relationships. Each substantive span appears once. Each omission has an identified reason. The caption appears once, the cross-column sentence stays intact, the citation is silent and the bracketed interval still reaches the voice.
- **Failure cases.** Add one-column text, unequal columns, a full-width abstract followed by two columns, a mid-page heading, code beside prose, a rotated crop, a table, an uncaptioned plot, a figure-only page, a scanned page, duplicate OCR layers, unreliable tags, references followed by an appendix and a sentence spanning pages. Include meaningful brackets, percentages, scientific notation, hyphenated words and negative values.
- **Interactions.** Extend [Preview.kt](../motion/src/desktopMain/kotlin/milton/Preview.kt) with positioned fake pages. Check tap-to-seek, previous/next across omissions, view-and-return while paused and playing, pin restoration after an override, rapid seeks during preparation and blank-page termination. Keep existing book and playback checks green.
- **Real extraction and audio.** Use redistributable PDFs or local private samples outside Git. Compare the on-device extracted regions with the visible page and a human-annotated transcript. Count order errors, missed or repeated prose, false omissions, leaked code or labels and wrong anchor returns. Record cold and warm first-audio time, between-cue gaps at all speeds, peak memory and frame deadlines alongside the 0.5 baseline. Report the sample count and device details. Fix meaning-changing omissions before enabling by default.

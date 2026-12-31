# Milton copy audit: user-facing strings and the facts copy must respect

**Method.** Every Kotlin file in `motion/src/commonMain`, `androidMain` and `jvmShared`, the Android manifest and the project docs were read in full at commit `f445b94` (30 Dec 2026). String literals were also extracted by script and compared with the inventory. Each quoted string was checked against its cited line. The app was not run. Nothing was tested on a phone or with TalkBack, so statements about what a screen reader says are **inferences from the code**.

**Wording rule for suggestions.** The user asked for simple text at about US grade 4 level, only as long as needed. Suggestions use short words and one idea per sentence, and keep every consequence and next step. All rewrites are suggestions, not decisions in the repository.

**Paths.** `Library.kt`, `Reader.kt`, `Listening.kt`, `Sheets.kt`, `Model.kt`, `Milton.kt`, `ReadingSurface.kt`, `Flow.kt`, `Samples.kt`: `motion/src/commonMain/kotlin/milton/`. `MainActivity.kt`, `Voice.kt`, `Catalog.kt`, `Comics.kt`: `motion/src/androidMain/kotlin/milton/`. `EpubText.kt`, `Formats.kt`: `motion/src/jvmShared/kotlin/milton/`. `AndroidManifest.xml`: `motion/src/androidMain/`. Docs are relative to ``.

## 1. What is every user-visible or screen-reader string?

### Takeaway
The inventory has 166 entries. All text is hard-coded English in Kotlin except the manifest label "Milton". Three entries cannot appear on Android. Four collection names are also program logic, so changing one place alone would break filtering.

### Cited Findings
Kind: V = visible, SR = screen reader only, V+SR = both, — = cannot appear on Android. Text is as written in code, including `$` expressions.

**System and platform**

| Where | Exact text in code | Kind | Surface | When it appears / note |
| --- | --- | --- | --- | --- |
| AndroidManifest.xml:2 | `Milton` | V | App name | Launcher, app info, Open with and Share sheets (the activity has no label of its own) |
| MainActivity.kt:351 | `Look up` | V | Android chooser title | Define, when no app handles ACTION_DEFINE |

**Library, Collections and Search**

| Where | Exact text in code | Kind | Surface | When it appears / note |
| --- | --- | --- | --- | --- |
| Library.kt:43 | `Library` / `Collections` / `Search` | V+SR | Screen title and dock tab | Always; reused at Library.kt:74 (title) and Library.kt:200/210 (tab label + text) |
| Library.kt:78 | `Library options` | SR | Filter icon, header | Always |
| Library.kt:79 | `Import a file` | SR | + icon, header | Always |
| Library.kt:92 | `Continue reading ` | SR | Resume card, + current.title | Library tab. Replaces the card's visible title, author and progress for screen readers |
| Library.kt:104 | `Continue reading` | V | Resume card | Library tab, including first launch before any book was opened |
| Library.kt:114 | `Title, author or format` | V | Search field placeholder | Search tab, empty field. Field has no label |
| Library.kt:118 | `Reading history` | V+SR | Collections row | Collections root |
| Library.kt:119 | `Favorites` / `In progress` / `Bookmarks & notes` / `My imports` | V+SR | Collections rows, then heading of the opened collection (Library.kt:132) | Also used as logic keys at Library.kt:142-144 and 165 |
| Library.kt:124 | `My collections` | V | Heading | Collections root |
| Library.kt:125 | `Hold a book cover to create a collection.` | V | Empty state | No user collections |
| Library.kt:131 | `Back` | SR | Arrow icon | Inside a collection |
| Library.kt:132 | `More books` / `Results` | V | Section heading | Library tab / Search tab. "Results" shows even with an empty query, over all books |
| Library.kt:133 | `Sort` | SR | Sort control | Overrides the visible value for screen readers; opens the sheet titled "Library options" |
| Library.kt:134 | `Recent` / `Title` / `Author` | V | Sort control value | Current sort |
| Library.kt:155 | `Books in this collection will appear here.` / `No matching books` | V | Empty state | Any empty collection / search with no match |
| Library.kt:171 | `Options for ` | SR | Ellipsis icon, + b.title | Every book |
| Milton.kt:110 | `$n%` | V | Progress figure | Book opened at least once |
| Model.kt:70 | `Sample` | V | Format tag under cover and in Options | Bundled excerpts. Imports show the uppercased extension: PDF, EPUB, FB2, CBZ, CBR, TXT |
| MainActivity.kt:192 | `On this device` | V | Author position | Import without author metadata (always for PDF, TXT, comics). Stored in the catalog as the author |
| MainActivity.kt:238 | `Imported book` | V | Title | File provider gives no display name |

**Book options, collections, removal**

| Where | Exact text in code | Kind | Surface | When it appears / note |
| --- | --- | --- | --- | --- |
| Sheets.kt:161 | `b?.title.orEmpty()` | V | Sheet title = book title | Options |
| Sheets.kt:242 | `b.author+"  ·  "+b.kind` | V | Detail line | Options, e.g. "On this device  ·  PDF" |
| Sheets.kt:243 | `Read` | V+SR | Row | Options |
| Sheets.kt:244 | `Add to collection` | V+SR | Row | Options |
| Sheets.kt:247 | `Remove from favorites` / `Add to favorites` | V+SR | Row | Options, by state |
| Sheets.kt:248 | `Bookmarks & notes` | V+SR | Row | Options |
| Sheets.kt:249 | `Remove from Milton` | V+SR | Row | Options, imports only |
| Sheets.kt:165 | `Add to collection` | V | Sheet title | Collection picker |
| Sheets.kt:232 | `New collection name` | V | Placeholder | Collection picker. No field label; input silently cut at 40 characters (Sheets.kt:231) |
| Sheets.kt:233 | `Create and add book` | V+SR | Row | Once a name is typed |
| Sheets.kt:234 | `Added to collection` | V | Message | After creating a collection. Ticking an existing one shows no message (Sheets.kt:238) |
| Sheets.kt:163 | `Remove local copy?` | V | Confirm title | Remove |
| Sheets.kt:206 | `Remove “${b.title}” and its reading data from Milton? The original file will stay untouched.` | V | Confirm body | Remove |
| Sheets.kt:207 | `Remove from Milton` | V+SR | Destructive row | Remove |
| Sheets.kt:208 | `Keep book` | V+SR | Cancel row | Remove |
| MainActivity.kt:318 | `Couldn’t remove this copy` | V | Message | File deletion returned false |
| MainActivity.kt:330 | `Local copy removed` | V | Message | Removal finished |

**Library options, appearance, storage, history**

| Where | Exact text in code | Kind | Surface | When it appears / note |
| --- | --- | --- | --- | --- |
| Sheets.kt:164 | `Library options` | V | Sheet title | — |
| Sheets.kt:179 | `Sort by` | V | Caption | — |
| Sheets.kt:180 | `Recent` / `Title` / `Author` | V+SR | Rows with a check mark | Selected state is only a visual tick |
| Sheets.kt:182 | `Files & storage` | V+SR | Row | Android only (addFolder set) |
| Sheets.kt:183 | `Appearance & motion` | V+SR | Row | Opens a sheet titled "Appearance" |
| Sheets.kt:160 | `Appearance` | V | Sheet title | From library and reader |
| Sheets.kt:62 | `Light` / `Sepia` / `Dark` / `OLED` | V+SR | Theme tiles | — |
| Sheets.kt:69 | `Aa` | V | Theme tile sample | — |
| Sheets.kt:75 | `Text size` | V | Stepper | Reflowable book open |
| Sheets.kt:76 | `Line spacing` | V | Stepper | Reflowable book open |
| Sheets.kt:77 | `Margins` | V | Stepper | Reflowable book open |
| Sheets.kt:54 | `Decrease $label` | SR | Minus icon | Reads "Decrease Text size", "Decrease Line spacing", "Decrease Margins" |
| Sheets.kt:56 | `Increase $label` | SR | Plus icon | Same pattern |
| Sheets.kt:78 | `Sans serif` | V+SR | Switch | Reflowable book open |
| Sheets.kt:80 | `Continuous scrolling` | V+SR | Switch | Any book open |
| Sheets.kt:83 | `Reduce motion` | V+SR | Switch | Always |
| Sheets.kt:84 | `Animations are disabled in system settings.` | V | Help text | Android animations are off |
| Sheets.kt:85 | `Haptic feedback` | V+SR | Switch | Always |
| Sheets.kt:40 | `On` / `Off` | SR | stateDescription | All switches |
| Sheets.kt:162 | `Files & storage` | V | Sheet title | — |
| Sheets.kt:187 | `$imported imported  ·  ${s.bytes/1048576} MB of book files` | V | Summary | Files & storage |
| Sheets.kt:189 | `Milton keeps a private copy of each import. Originals stay where they are.` | V | Explanation | Files & storage |
| Sheets.kt:193 | `Link a folder` | V+SR | Row | No folder linked |
| Sheets.kt:194 | `Milton checks the folder and its subfolders when you return to the app.` | V | Help text | No folder linked |
| Sheets.kt:196 | `s.folderName` | V | Raw Android document ID, e.g. "primary:Books" (MainActivity.kt:374, 387) | Folder linked |
| Sheets.kt:199 | `Check for new books` | V+SR | Row | Folder linked, not scanning |
| Sheets.kt:200 | `Stop checking this folder` | V+SR | Row | Folder linked, not scanning. Runs unlink |
| Sheets.kt:203 | `View imported books` | V+SR | Row | Files & storage |
| MainActivity.kt:287 | `Checking folder…` | V | Folder status | Scan running |
| MainActivity.kt:303 | `${files.size} checked · $added added` / ` · $failed skipped` | V | Folder status | Scan finished; suffix only when failures > 0 |
| MainActivity.kt:306 | `Can’t access the folder. Unlink and choose it again.` | V | Folder status | Any exception while listing or scanning |
| MainActivity.kt:304 | `$added added to your library` | V | Message | Scan added at least one book |
| MainActivity.kt:376 | `This provider didn’t grant folder access` | V | Message | Persistent folder permission refused |
| Sheets.kt:166 | `Reading history` | V | Sheet title | — |
| Sheets.kt:214 | `${list.size} books  ·  ${seconds/3600} hr ${seconds/60%60} min read` | V | Summary | History, including "0 books  ·  0 hr 0 min read" |
| Sheets.kt:215 | `Books will appear here when you open them.` | V | Empty state | History |
| Sheets.kt:223 | `${s.progress(book)}%  ·  ` / `$time sec` / `${time/60} min` | V | Row detail | History. Never uses hours |

**Opening and importing**

| Where | Exact text in code | Kind | Surface | When it appears / note |
| --- | --- | --- | --- | --- |
| MainActivity.kt:427 | `Opening file…` | V | Message | Each picked, shared or Open with file |
| MainActivity.kt:392 | `Opening book…` | V | Message | Decoding a saved book that is not in memory |
| MainActivity.kt:435 | `Already in your library` | V | Message | Single file whose bytes match a saved book |
| MainActivity.kt:439 | `Couldn’t open this file. Check its format, size or encryption.` | V | Message | Any import or decode exception |
| MainActivity.kt:441 | `$added added · $errors skipped · ${batch.size-errors-added} already saved` | V | Message | Several files shared together |
| MainActivity.kt:212 | `Share a book file as an attachment` | V | Message | Share without a content:// attachment |
| MainActivity.kt:402 | `Can’t open this copy. Try importing the original.` | V | Message | Saved copy fails to decode |

**Reader**

| Where | Exact text in code | Kind | Surface | When it appears / note |
| --- | --- | --- | --- | --- |
| Reader.kt:181 | `Close book` | SR | X icon | — |
| Reader.kt:182 | `b.title` | V | Toolbar title | — |
| Reader.kt:183 | `Listen` | SR | Headphones icon | Not for CBZ or CBR |
| Reader.kt:190 | `Remove bookmark` / `Bookmark page` | SR | Bookmark icon | By state |
| Reader.kt:200 | `Previous page` | SR | Arrow icon | — |
| Reader.kt:224 | `Next page` | SR | Arrow icon | — |
| Reader.kt:210 | `Page` | SR | Slider | All formats, although text books are measured in characters/percent |
| Reader.kt:223 | `" ${(target+.5f).toInt()+1}/${b.count}"` | V | Position | PDF/comic. Text books use Model.kt:68 |
| Reader.kt:177 | `${pos+1}  /  ${b.count}` | V | Footer, controls hidden | PDF/comic |
| Model.kt:68 | `Page ${position+1}` / `${position*100/length}%` | V | Position label | Used in reader, notes, transcript, "Edit note for …" |
| Model.kt:84 | `≈ $minutes min left` / ` in chapter` | V | Footer, controls hidden | Text books |
| Model.kt:81 | `${count-at} pages left` | — | Unreachable | Only caller (Reader.kt:177) excludes PDFs |
| Reader.kt:227 | `Contents` | SR | List icon | For PDFs the sheet title is "Pages" |
| Reader.kt:229 | `Find text` | SR | Magnifier icon | Text books |
| Reader.kt:230 | `Appearance` / `Aa` | V+SR | Aa button (SR: Appearance) | Text books |
| Reader.kt:243 | `Appearance` | SR | Gear icon | PDF/comic |
| Reader.kt:232 | `Highlight text` | SR | Highlighter icon | Text books. Label does not change when the tap will remove a highlight |
| Reader.kt:244 | `Zoom out` | SR | Icon | PDF/comic |
| Reader.kt:245 | `Zoom in` | SR | Icon | PDF/comic |
| Reader.kt:247 | `Notes` | SR | Notebook icon | Opens "Bookmarks & notes" |
| Reader.kt:238 | `First paragraph highlighted` / `Highlight removed` | V | Message | Highlighter tapped without a selection |
| Reader.kt:111 | `End of book` / `End of sample` | V | Message | Next on the last page |
| Reader.kt:254 | `Remove` / `Highlight` / `Highlight selection` | V+SR | Selection bar | SR label stays "Highlight selection" when the visible word is "Remove" |
| Reader.kt:255 | `Define` / `Define selected word` | V+SR | Selection bar | Sends up to 120 characters, not one word (Reader.kt:256) |
| Reader.kt:258 | `Save passage` | SR | Selection bar bookmark icon | Toggles: removes if a passage already starts there (Model.kt:136-140) |
| Reader.kt:262 | `Listen from selection` | SR | Selection bar | — |
| Reader.kt:263 | `Clear selection` | SR | Selection bar | — |
| Model.kt:185 | `Highlight removed` / `Highlighted` | V | Message | Selection highlighted or cleared |
| MainActivity.kt:352 | `No dictionary available` | V | Message | No dictionary or text processor (see error table) |
| Model.kt:171 | `No dictionary available` | — | Default callback | Replaced on Android at MainActivity.kt:345 |
| Reader.kt:41 | `Page ${index+1}` | SR | PDF/comic page image | — |
| Reader.kt:42 | `Page unavailable` | V | In place of page | Render or image decode failed |
| ReadingSurface.kt:57 | `Book illustration` | SR | EPUB picture | No alt text. Otherwise the book's own alt text |
| ReadingSurface.kt:58 | `pic.description` | V | In place of picture | While loading and after failure; blank when no alt text |
| Flow.kt:91 | `CHAPTER 47` | V | Opening of Moby Dick sample | Other samples show their title in capitals |

**Contents, find, notes**

| Where | Exact text in code | Kind | Surface | When it appears / note |
| --- | --- | --- | --- | --- |
| Sheets.kt:168 | `Pages` / `Contents` | V | Sheet title | PDF/comic / text |
| Sheets.kt:167 | `Find in book` | V | Sheet title | Find |
| Sheets.kt:170 | `Bookmarks & notes` | V | Sheet title | Notes |
| Sheets.kt:169 | `Page note` | V | Sheet title | Note editor, all formats |
| Sheets.kt:155 | `Dismiss sheet` | SR | Click action on the handle | All sheets. It is an action hint, not a name |
| Sheets.kt:253 | `Search text` | V | Placeholder | Find |
| Sheets.kt:255 | `Edit note for ${b.label(s.position)}` | V+SR | Row | Notes, even when no note exists |
| Sheets.kt:257 | `Saved passages` | V | Caption | At least one passage |
| Sheets.kt:260 | `Return to passage` | SR | Saved passage row | Overrides the passage text; opens listening, paused |
| Sheets.kt:266 | `Remove passage` | SR | Icon | — |
| Sheets.kt:269 | `Saved pages` | V | Caption | Always in Notes, even above the empty state; list also holds notes and highlights |
| Sheets.kt:270 | `Bookmarks & notes` | V+SR | Row | Contents |
| Sheets.kt:288 | `Bookmark a page or add a note to save it here.` / `Enter a word or phrase.` / `No matches` | V | Empty states | Notes / Find before typing / Find without hits |
| Sheets.kt:293 | `Earlier thumbnails` | SR | Arrow icon | PDF/comic |
| Sheets.kt:295 | `Later thumbnails` | SR | Arrow icon | PDF/comic |
| Sheets.kt:294 | `${first+1} – ${minOf(first+9,b.count)} of ${b.count}` | V | Range | PDF/comic |
| Sheets.kt:300 | `Page ${n+1}` | SR | Thumbnail | PDF/comic |
| Sheets.kt:302 | `Page ${n+1}` | V | Thumbnail caption | PDF/comic |
| Sheets.kt:311 | `Previous results` | SR | Arrow icon | More than 40 entries; also in Contents and Notes |
| Sheets.kt:313 | `Next results` | SR | Arrow icon | Same |
| Sheets.kt:312 | `${batch*40+1} – ${minOf(hits.size,batch*40+40)} of ${hits.size}` | V | Range | Find stops at 1,000 hits (Sheets.kt:277) but shows "of 1000" as a total |
| Sheets.kt:318 | `Beginning` | V+SR | Contents row | Position 0 without a heading |
| Sheets.kt:332 | `Write a thought…` | V | Placeholder | Note editor. Input silently cut at 2,000 characters |
| Sheets.kt:333 | `Save note` | V+SR | Row | Note editor |
| Sheets.kt:334 | `Delete note` | V+SR | Row | Note editor, even when no note exists |
| Model.kt:140 | `Passage saved` / `Passage removed` | V | Message | Passage bookmark |

**Listening**

| Where | Exact text in code | Kind | Surface | When it appears / note |
| --- | --- | --- | --- | --- |
| Listening.kt:135 | `Return to book` | SR | Chevron icon | — |
| Listening.kt:137 | `Remove passage` / `Save passage` | SR | Bookmark icon | By state |
| Listening.kt:142 | `Finding text…` | V | Transcript area | Extracting text |
| Listening.kt:98 | `No readable text here. Scanned pages need OCR.` | V | Transcript area | Page yields no letters or digits |
| Listening.kt:102 | `Couldn’t extract text from this page.` | V | Transcript area | Extraction threw |
| Listening.kt:119 | `Audio is unavailable in this preview.` | — | Not reachable on Android | Narrator is null only in desktop builds; Android sets it at MainActivity.kt:357 |
| Listening.kt:123 | `Audio unavailable. Check free space and tap play to retry.` | V | Under transcript | Model, synthesis, file or player failure |
| Listening.kt:148 | `Read from here` | SR | Click action, transcript passage | Plays audio |
| Listening.kt:156 | `Heart  ⇄` / `George  ⇄` / `Switch voice` | V+SR | Voice control | SR label hides the current voice |
| Listening.kt:159 | `Preparing audio…` | V | Status | Audio not ready. Replaced by position when ready |
| Listening.kt:162 | `Change speed` | SR | Speed control | Hides the current speed |
| Listening.kt:163 | `1×` / `1.5×` / `2×` | V | Speed control | — |
| Listening.kt:165 | `Previous sentence` | SR | Icon | — |
| Listening.kt:168 | `Pause` / `Play` | SR | Icon | By state |
| Listening.kt:175 | `Next sentence` | SR | Icon | Also moves to the next PDF page |
| Listening.kt:176 | `Follow current sentence` | SR | List icon | Scrolls the transcript to the current passage once |

**Bundled sample metadata**

| Where | Exact text in code | Kind | Surface | When it appears / note |
| --- | --- | --- | --- | --- |
| Samples.kt:5 | `Moby Dick` / `Herman Melville` / `The Mat-Maker` | V | Title, author, chapter | — |
| Samples.kt:6 | `The Great Gatsby` / `F. Scott Fitzgerald` / `Chapter I` | V | Title, author, chapter | — |
| Samples.kt:7 | `Pride and Prejudice` / `Jane Austen` / `Chapter I` | V | Title, author, chapter | — |
| Samples.kt:8 | `The Time Machine` / `H. G. Wells` / `Introduction` | V | Title, author, chapter | — |
| Samples.kt:9 | `Alice’s Adventures in Wonderland` / `Lewis Carroll` / `Down the Rabbit-Hole` | V | Title, author, chapter | — |
| Samples.kt:10 | `Frankenstein` / `Mary Shelley` / `Letter I` | V | Title, author, chapter | — |

- No strings resource exists: no `strings*.xml` and no `stringResource` call under `motion/` (searched).
- `Favorites`, `In progress`, `Bookmarks & notes` and `My imports` are shown at Library.kt:119 and compared as keys at Library.kt:142-144 and 165. Sheets.kt:203 also sets `My imports` as a filter. Change every site together, or separate label from key.
- `On this device` is saved to the catalog as the author at import (MainActivity.kt:192, 223; Catalog.kt:25-28). New wording would not reach books already imported.
- Floating messages share one slot and vanish after 2.1 seconds (Milton.kt:231-233).

### Inferences
- New wording should not break the automated UI checks: `motion/src/desktopMain/kotlin/milton/Preview.kt` contains none of these labels (literal search; the preview was not run).

### Gaps
- Android's own file picker, chooser and permission text is not in the repository.
- Licence notices ship in `motion/src/androidMain/assets/notices/`, but no Kotlin code refers to them. Users have no in-app way to read them.

## 2. Which controls have no accessible label, or a misleading one?

### Takeaway
Only the sheet handle is an icon-like control without a name. The bigger problem is the reverse: some labels replace more useful visible text.

### Cited Findings
- `Tap(icon, label)` requires a label and passes it to `contentDescription` (Milton.kt:77-79, 71). Icons inside labelled rows are silent by design (Milton.kt:75).
- **Sheet handle: no name.** It has a button role and the action hint `Dismiss sheet`, but no text or `contentDescription` (Sheets.kt:153-158). A `dismiss` action is also offered (Sheets.kt:154).
- **Dimmed background: no name, role or action hint** (Sheets.kt:100).
- **Loading spinner: no label** (Reader.kt:42).
- **Text fields have placeholders but no labels:** search (Library.kt:114), collection name (Sheets.kt:231-232), find (Sheets.kt:253), note (Sheets.kt:332).
- **Floating messages are not marked for announcement:** no `liveRegion` in `motion/src/commonMain` (searched).
- The tick in `Line` has no state description (Sheets.kt:29-36). This affects sort (Sheets.kt:180), collection membership (Sheets.kt:238) and current location (Sheets.kt:324).
- `press()` puts `contentDescription` on the same clickable element that holds the visible text (Milton.kt:71):

| Control | Visible text | Label supplied |
| --- | --- | --- |
| Saved passage row, Sheets.kt:260-264 | the passage and its location | `Return to passage` on every row |
| Voice, Listening.kt:156 | `Heart  ⇄` or `George  ⇄` | `Switch voice` |
| Speed, Listening.kt:162-163 | `1×`, `1.5×`, `2×` | `Change speed` |
| Sort, Library.kt:133-134 | `Recent`, `Title` or `Author` | `Sort` |
| Resume card, Library.kt:92-108 | title, author or progress | `Continue reading ` + title |
| History row, Sheets.kt:217-223 | title, progress, time | title only |
| Highlight toggle, Reader.kt:254 | `Remove` | `Highlight selection` |

### Inferences
- TalkBack normally prefers a content description over text inside the element. If so, every saved passage sounds the same. Confirm on a device.
- The slider is called `Page` even in text books, where the visible position is a percentage (Reader.kt:210, 223).

### Gaps
- The project lists accessibility as unverified on Android (docs/cloud-build.md, "Still unverified on Android").

## 3. Where are the inconsistencies?

### Takeaway
The main problem is vocabulary. One thing has several names, and "page", "passage" and "bookmark" overlap. The visible plural bug is "1 books".

### Cited Findings
| Concept | Wording in use | Where |
| --- | --- | --- |
| Imported item | file, book, import, copy, local copy, private copy | Library.kt:79; MainActivity.kt:392, 402, 427, 330; Sheets.kt:163, 189, 208 |
| Removing | "Remove from Milton" → "Remove local copy?" → "Remove “…” and its reading data" → "Keep book" → "Local copy removed" | Sheets.kt:249, 163, 206-208; MainActivity.kt:330 |
| Folder link | Error says "Unlink". The button says "Stop checking this folder". The opposite is "Link a folder" | MainActivity.kt:306; Sheets.kt:200, 193 |
| Failed import | Called "skipped" | MainActivity.kt:300-303, 439-441 |
| Saved places | "Bookmark page" goes to "Saved pages". "Save passage" has the same bookmark icon and goes to "Saved passages" | Reader.kt:190, 258; Sheets.kt:257, 269 |
| Notes | "Notes" button, "Bookmarks & notes" sheet, "Page note" editor, "Write a thought…" prompt | Reader.kt:247; Sheets.kt:170, 169, 332 |
| Page | "Page note", "Bookmark page", "Saved pages" and the "Page" slider also apply to books that show percentages | Sheets.kt:169, 269, 288; Reader.kt:190, 210; Model.kt:68 |
| Find | "Find text", "Find in book", "Search text" for one feature | Reader.kt:229; Sheets.kt:167, 253 |
| No result | "No matches", "No matching books" | Sheets.kt:288; Library.kt:155 |
| Listening unit | "Previous sentence", "Next sentence", "Follow current sentence" against "Save passage" and "Return to passage". Text is also cut at about 128 characters, so a unit can be part of a sentence | Listening.kt:165, 175-176, 137, 26-53 |
| Read or listen | "Read from here" plays audio. "Read" opens the book | Listening.kt:148; Sheets.kt:243 |
| Appearance | "Appearance & motion" opens "Appearance" | Sheets.kt:183, 160 |
| Sort | "Sort" and "Library options" open the same sheet | Library.kt:78, 133; Sheets.kt:164 |
| Owner | "My imports", "My collections", but "your library" | Library.kt:119, 124; MainActivity.kt:304, 435 |

- **Plurals.** `${list.size} books` gives "1 books" after one book is opened, which every new user passes through (Sheets.kt:214). `${count-at} pages left` would give "1 pages left" (Model.kt:81), but its only caller excludes PDFs (Reader.kt:177), so it never appears.
- **Capitals.** Sentence case is consistent. The exception is built labels such as "Decrease Text size" (Sheets.kt:54, 75).
- **Full stops.** Present on errors at MainActivity.kt:306, 402, 439 and Listening.kt:98, 102, 123. Missing at MainActivity.kt:212, 318, 352, 376 and Reader.kt:42. Empty states at Library.kt:125, Library.kt:155 (first string), Sheets.kt:215 and Sheets.kt:288 (first two) have them; "No matching books" and "No matches" do not.
- **Contractions.** Used throughout, with curly apostrophes. "Can’t open" (MainActivity.kt:402) and "Couldn’t open" (MainActivity.kt:439) describe similar failures.
- **Error shape.** Problem plus remedy: MainActivity.kt:306, 402, 439; Listening.kt:123. Problem only: MainActivity.kt:318, 352, 376; Listening.kt:102; Reader.kt:42. Remedy only: MainActivity.kt:212.
- **Separators.** `"  ·  "` with double spaces in shared UI (Sheets.kt:187, 214, 223, 242) and `" · "` in Android messages (MainActivity.kt:303, 441). PDF position is `3  /  20` in the footer and `3/20` in the toolbar (Reader.kt:177, 223).
- **Units.** "MB" divides by 1,048,576 and rounds down, so a small import can show "0 MB" (Sheets.kt:187). The history total uses hours; rows do not, so a row can say "130 min" (Sheets.kt:214, 223).

### Inferences
- *Suggested words:* **file** for the original outside Milton, **book** for anything in the library, **copy** only when explaining storage, **add** and **remove** for the two actions.

### Gaps
- No glossary or style guide exists in the repository.

## 4. For each error or destructive message, what happens, is it true, and what can the user do?

### Takeaway
Most messages are true but vague. Two give advice that does not fit the app: "Try importing the original" often cannot repair the copy, and "Unlink" names no visible button. Every floating error vanishes after 2.1 seconds.

### Cited Findings
| Message | What the code does | True? | Next step? |
| --- | --- | --- | --- |
| `Couldn’t open this file. Check its format, size or encryption.` MainActivity.kt:439 | Any exception: unknown type (248), size cap (251, 263), unreadable source (254), parser failure, over 5,000 pages or sections (194), over 2.5 million characters (EpubText.kt:154; Formats.kt:65), encrypted or solid CBR (Comics.kt:27). The partial copy is deleted (277). | Partly. The cause may also be an unreadable source or full storage. | Weak. No limit or file type is given, though caps are fixed: TXT 1, FB2 11, EPUB 32, PDF/CBZ/CBR 128 MiB. |
| `Can’t open this copy. Try importing the original.` MainActivity.kt:402 | Decoding the private copy failed. A re-import is hashed and matched to the old entry. If the private file still exists, the new copy is deleted and the old one reused (159-160, 268-272). | First sentence yes. **The advice is unreliable:** it returns to the same bad copy. It works if the private file is missing, but the book gets a new ID, so old notes do not follow. | Misleading. Remove, then import, does work. It **deletes notes and progress**. |
| `$added added · $errors skipped · ${batch.size-errors-added} already saved` MainActivity.kt:441 | Several files were shared. `errors` counts exceptions. | Counts are right. "Skipped" hides failure. | No names or reasons. |
| ` · $failed skipped` MainActivity.kt:303 | A failed file is not remembered (success path only, 274), so it is tried and fails again at each return to the app. | Same. | No. |
| `Can’t access the folder. Unlink and choose it again.` MainActivity.kt:306 | Any exception while scanning. Saved copies are untouched. | Yes in substance. | The action exists, but its button says "Stop checking this folder" (Sheets.kt:200). Shown only inside Files & storage. |
| `This provider didn’t grant folder access` MainActivity.kt:376 | Android refused lasting permission. No folder is linked. | Yes. | No. |
| `Share a book file as an attachment` MainActivity.kt:212 | A share had no usable file, such as text or a link. Nothing is added. | Yes. | Partly. |
| `Already in your library` MainActivity.kt:435 | The bytes match a saved book, which then opens. If it must be decoded, "Opening book…" replaces this almost at once (Model.kt:253; MainActivity.kt:392). | Yes. | None needed. |
| `Remove “${b.title}” and its reading data from Milton? The original file will stay untouched.` Sheets.kt:206 | Deletes the private file, cover, catalog row and every preference with the book ID (MainActivity.kt:310-331): progress, bookmarks, notes, highlights, passages, favorite, collections, time. No undo. | Yes. | "Reading data" does not say that **notes and highlights** go too, or that the loss is permanent. |
| `Local copy removed` MainActivity.kt:330 | As above. A linked-folder book stays removed until its source changes (Catalog.kt:32-39). | True but incomplete. | Adding it by hand brings the book back (motion/README.md:21), without its notes. |
| `Couldn’t remove this copy` MainActivity.kt:318 | File deletion failed. The function stops before touching reading data. | Yes. | No. It does not say the book and notes are still there. |
| `Delete note` Sheets.kt:334 | Clears the note at once: no confirmation, undo or message. Also shown when no note exists. | Yes. | — |
| `Page unavailable` Reader.kt:42 | The page failed to render. | Yes. | No. Leaving and returning tries again (Reader.kt:29-38). |
| `No readable text here. Scanned pages need OCR.` Listening.kt:98 | The page has no letters or digits. Playback stops. Milton has no OCR. | Yes, but a blank or picture page gives the same text. | No. **Next works** and opens the next PDF page (Listening.kt:104-114, 175). |
| `Couldn’t extract text from this page.` Listening.kt:102 | Extraction failed, including when the PDF forbids it (MainActivity.kt:64). | Yes, though a restriction covers the whole file. | No. Next works. |
| `Audio unavailable. Check free space and tap play to retry.` Listening.kt:123 | Any failure in unpacking the model, making speech or playing it (Voice.kt:88, 91, 100). Play tries again (Listening.kt:170). | Retry is true. Space is one possible cause: first use unpacks about 153 MiB (docs/voice-packs.md:19). | Yes. This is the best-built error in the app. |
| `No dictionary available` MainActivity.kt:352 | Both the define action and the chooser failed. | Yes. | No. |
| `Animations are disabled in system settings.` Sheets.kt:84 | The system setting wins. Tapping the switch does nothing (Sheets.kt:83). | Yes. | Implied. |

**Failures with no message**
- Android refuses audio focus: playback returns to paused (Voice.kt:107-108; MainActivity.kt:85).
- A saved book cannot be read at startup: it is left off the shelf (MainActivity.kt:411-415).
- A half-written note is lost when the sheet is dismissed (Sheets.kt:100, 255).
- Notes stop at 2,000 characters and collection names at 40 without notice (Sheets.kt:332, 231).

### Inferences
- `No dictionary available` may never appear, because an Android chooser usually opens even with nothing to list. Not tested.
- 2.1 seconds is short for a two-sentence error. Shorter words help, but errors also need more time on screen.

### Gaps
- How often each failure happens is unknown. The app has no analytics.

## 5. What can truthfully be claimed?

### Takeaway
Safe: an on-device reader for Android 9+ with no account or internet permission, six file types and two offline English voices. Not safe: backup, sync, full PDF tools, Markdown, small size, proven speed, proven accessibility or public availability.

### Cited Findings
**Supported**

| Claim | Evidence and limit |
| --- | --- |
| No internet permission | No `uses-permission` in AndroidManifest.xml. The package check rejects INTERNET and broad storage permissions (motion/checks/verify_package.py:43-45). |
| No account, server or analytics | HANDOFF.md:22; motion/README.md:3. |
| Android 9 or newer | minSdk 28 (motion/build.gradle.kts:39). |
| Opens PDF, EPUB, FB2, CBZ, CBR and TXT | MainActivity.kt:240. Files must be unlocked and within limits. CBR must be non-solid RAR4 (motion/README.md:75). EPUB styling is partial (HANDOFF.md:31). |
| Never changes your original | The importer only reads it (MainActivity.kt:254) and asks for read-only folder access (372). motion/README.md:76. |
| Keeps its own copy | MainActivity.kt:252-265; motion/README.md:19. |
| Two offline English voices at 1×, 1.5× and 2× | Voice.kt; Listening.kt:59, 156; motion/README.md:25. Not for comics (Reader.kt:183). |
| Bookmarks and notes in every format; highlights and find in text books | Reader.kt:190, 228-248. |
| Keeps your place when you change text size | Position is a source offset (Flow.kt:9; motion/README.md:41). |
| One linked folder, checked when you return | MainActivity.kt:283-308, 333-336. Each supported book is **copied**. The link screen does not say so (Sheets.kt:194). |

**Tempting but false or unverified**

| Claim | Why not |
| --- | --- |
| "Backed up", "safe", "synced" | Android backup is off (AndroidManifest.xml:2). No export, sync, backup or restore. Uninstalling can lose everything (HANDOFF.md:32). |
| "Supports Markdown", "all formats" | No Markdown reader (motion/README.md:9). docs/documents.md:35 forbids "all formats". |
| "Search or highlight PDFs" | Still open work (HANDOFF.md:31). |
| "Reads scans", "great for research papers" | No OCR. Column order is not recovered (HANDOFF.md:31, 47). |
| "Listen with the screen off" | Leaving the app pauses playback (MainActivity.kt:104-107; motion/README.md:29). |
| "Natural voices", "gapless", "instant" | Unverified on Android. Slow phones can have gaps (docs/cloud-build.md; motion/README.md:29). |
| "Follows word by word" | Passage-level only (HANDOFF.md:33). |
| "Small", "lightweight" | The test APK is about 160 MiB. First listen unpacks about 153 MiB more (docs/voice-packs.md:13, 19). The in-app storage figure leaves this out (docs/architecture.md:51). |
| "Fast", "smooth", "saves battery" | No device measurements (docs/cloud-build.md; docs/implementation-plan.md:34). |
| "Fully accessible" | Unverified. Controls clip at large text sizes in host renders (docs/implementation-plan.md:43-44). |
| "Six free classics" | Excerpts of about 900-1,000 words each (Samples.kt:5-10; motion/README.md:73). |
| "Nothing ever leaves your phone" | Define passes selected text to another app. A cloud file provider may use its own connection (motion/README.md:3, 17). |
| "Finds every book on your phone" | One chosen folder, no device scan (HANDOFF.md:29-30). |
| "Make Milton your default reader" as a promise | Android and the sending app decide (docs/documents.md:9, 15). |
| "On Google Play", "free", "open source", iOS, desktop app | A test build; distribution, signing and rights are open (HANDOFF.md:3, 19, 65). No licence file at the repository root. |
| "Opens DRM books" | No DRM support (docs/documents.md:28). |
| "Exact reading time" | The timer includes idle time (HANDOFF.md:28). |

### Inferences
- "Works offline" is fair for reading and listening. Do not say "tested offline": the airplane-mode test is only a checklist item (motion/README.md:109).
- No screen tells users that uninstalling loses books and notes. *Suggested:* "Your books and notes are only on this phone. If you delete Milton, they are gone. Your own files stay."

### Gaps
- No statement on price, launch date or audience was found. The design study notes there is "no usability study yet" (Milton.html:40).

## 6. What do the docs say about character, voice or wording?

### Takeaway
There is no voice guide. The steady direction is quiet, clear and factual: a calm personal library that explains copying once, states limits and always gives a way back to the book. This fits the user's request for simple, short text.

### Cited Findings
- "Milton should feel like a quiet personal library." (HANDOFF.md:17).
- Keep "the library easy to scan, and reading controls quiet" (AGENTS.md).
- "An Android library for your own books." (Milton.html:20). "The library answers “what should I read?” The open book answers “where was I?”" (Milton.html:30).
- "Give every wait, permission denial, empty state, unsupported format and failed download a specific explanation and a way back to the book." (docs/implementation-plan.md:67). Current errors do not fully meet this.
- "Keep the limits visible in errors." (docs/documents.md:33). Not met by MainActivity.kt:439.
- "Preserve private copies by default and explain this once." (docs/documents.md:46).
- "Explain when a scan lacks searchable text." (Milton.html:100).
- Show a Continue row "once someone has begun a book" (Milton.html:36). The build shows it on first launch.
- "Name the specific book in TalkBack." and "Announce state." (Milton.html:85-86).
- Planned voice-download wording: **Download & listen** and **Not now** (docs/voice-packs.md:28). Not in the app.
- Do not add a simulated "Make default" switch (docs/documents.md:9).

### Inferences
- *Suggested voice:* calm, plain and exact. One idea per sentence. No jokes in errors.

### Gaps
- Milton.html is an early study. Where it conflicts with HANDOFF.md or AGENTS.md, prefer those.

## 7. Which strings are weakest, and which words are too hard?

### Takeaway
Fix first the messages that mislead or hide loss: the damaged-copy advice, the removal warning and the folder link that does not mention copying. About 25 current words or phrases are above the requested grade 4 level.

### Cited Findings
**Weakest strings**

| # | Current | User's problem | Suggested rewrite |
| --- | --- | --- | --- |
| 1 | `Can’t open this copy. Try importing the original.` MainActivity.kt:402 | Importing usually reopens the same broken copy. The user goes in a circle. | "Milton can’t open this book. To fix it, remove the book and add it again. Your notes and place will be lost." |
| 2 | `Remove “${b.title}” and its reading data from Milton? The original file will stay untouched.` Sheets.kt:206 | "Reading data" does not warn that notes are gone for good. | "This deletes Milton’s copy of “{title}”. You will lose your notes, highlights, bookmarks and place. You can’t undo this. Your own file will stay." |
| 3 | `Remove local copy?` Sheets.kt:163 | Sounds like something you can download again. Does not match the button. | "Remove this book?" |
| 4 | `Couldn’t open this file. Check its format, size or encryption.` MainActivity.kt:439 | The user must guess the cause and is not told the limits. | One message now: "Milton can’t open this file. It may be broken, locked or too big." If the code separates causes: "This file is too big. Text files must be 1 MB or less." / "Milton can’t open this kind of file. Try a PDF, EPUB, FB2, CBZ, CBR or TXT file." |
| 5 | `Milton checks the folder and its subfolders when you return to the app.` Sheets.kt:194 | Linking a big folder copies every supported book. The user is not told first. | "Milton will copy the books in this folder and the folders inside it. It looks for new books each time you come back." |
| 6 | `Can’t access the folder. Unlink and choose it again.` MainActivity.kt:306 | No button says "Unlink". | "Milton can’t open this folder. Tap “Stop checking this folder”. Then link it again." |
| 7 | `$errors skipped` MainActivity.kt:441, `$failed skipped` MainActivity.kt:303 | Sounds planned. The user does not know a book failed. | "3 added. 1 did not open. 2 were already here." |
| 8 | `No readable text here. Scanned pages need OCR.` Listening.kt:98 | "OCR" is jargon for something Milton does not have. The listener is not told that Next works. | "Milton can’t find words on this page. It may be a picture. Tap Next to go on." |
| 9 | `Couldn’t extract text from this page.` Listening.kt:102 | "Extract" is a technical word. No way forward. | "Milton can’t read this page out loud. Tap Next to try the next page." |
| 10 | `Continue reading` Library.kt:104 on first launch (default book, Model.kt:144) | Says the user has begun Moby Dick when nothing has been opened. | "Try this sample" until a book has been opened. |
| 11 | `${list.size} books` Sheets.kt:214 | "1 books" looks broken. "12 min read" can also mean how long a book takes. | "1 book. You have read for 12 minutes." |
| 12 | `Return to passage` Sheets.kt:260 | Screen-reader users may hear the same words on every row. It also opens the listening screen, unannounced. | "Go to: {saved words}. {place}. Opens in Listen." |
| 13 | `Highlight selection` Reader.kt:254 while the visible word is `Remove` | The label says the opposite of what the tap does. | "Remove highlight" or "Highlight these words", by state |
| 14 | `This provider didn’t grant folder access` MainActivity.kt:376 | "Provider" and "grant" are unclear. No other way is offered. | "Milton can’t use this folder. Pick a new folder, or tap + to add one book." |
| 15 | `Hold a book cover to create a collection.` Library.kt:125 | Holding opens a menu, not a collection. It skips the visible … button. | "Tap … under a book. Then tap “Add to collection”." |
| 16 | `Couldn’t remove this copy` MainActivity.kt:318 | The user cannot tell if notes are gone. | "Milton can’t remove this book right now. Your book and notes are still here. Try again." |
| 17 | `On this device` MainActivity.kt:192, shown as the author | A place appears where a name belongs. Books are sorted by it. | "No author listed" |

**Hard words**

| Hard word | Current string | Plain replacement (true to the code) |
| --- | --- | --- |
| provider, grant, access | `This provider didn’t grant folder access` MainActivity.kt:376 | See 14: "can’t use this folder" |
| format, encryption | `Check its format, size or encryption.` MainActivity.kt:439 | kind of file; locked |
| format | `Title, author or format` Library.kt:114 | "Title, author or type", for example "PDF" |
| access, unlink | `Can’t access the folder. Unlink and choose it again.` MainActivity.kt:306 | open; stop checking |
| extract | `Couldn’t extract text from this page.` Listening.kt:102 | read this page |
| OCR, scanned | `Scanned pages need OCR.` Listening.kt:98 | "It may be a picture." |
| audio, unavailable, retry | `Audio unavailable. Check free space and tap play to retry.` Listening.kt:123 | "The voice did not start. Check that your phone has free space. Then tap Play to try again." |
| preparing audio | `Preparing audio…` Listening.kt:159 | "Getting the voice ready…" |
| unavailable | `Page unavailable` Reader.kt:42 | "This page did not open. Go to another page, then come back." |
| available | `No dictionary available` MainActivity.kt:352 | "No dictionary app found. You can add one to look up words." |
| attachment | `Share a book file as an attachment` MainActivity.kt:212 | "Milton needs a file. Share the book file, not a link or text." |
| disabled, animations, system settings | `Animations are disabled in system settings.` Sheets.kt:84 | "Your phone’s settings have turned off motion." |
| import | `Import a file` Library.kt:79, `View imported books` Sheets.kt:203, `My imports` Library.kt:119 | "Add a book"; "See books you added"; "Books I added". `My imports` is also a key |
| private copy, originals | `Milton keeps a private copy of each import. Originals stay where they are.` Sheets.kt:189 | "Milton makes its own copy of each book you add. Your own files stay where they are." |
| storage | `Files & storage` Sheets.kt:162, 182 | "Files and space" |
| subfolders | `Milton checks the folder and its subfolders when you return to the app.` Sheets.kt:194 | "folders inside it" |
| reading data, untouched | `its reading data` Sheets.kt:206 | Name what is lost; "will stay" |
| local copy | `Local copy removed` MainActivity.kt:330 | "Book removed. Your own file is still there." |
| skipped | `$errors skipped` MainActivity.kt:441 | did not open |
| passage | `Saved passages` Sheets.kt:257, `Passage saved` Model.kt:140 | "Saved parts"; "Saved" |
| appearance | `Appearance` Sheets.kt:160 | "How it looks" or "Look" |
| haptic feedback | `Haptic feedback` Sheets.kt:85 | "Buzz when I tap". Too broad, since only some actions buzz; "Small buzzes" is safer |
| sans serif | `Sans serif` Sheets.kt:78 | "Plain letters" |
| continuous scrolling | `Continuous scrolling` Sheets.kt:80 | "Scroll, don’t flip pages" |
| OLED, sepia | `OLED` Sheets.kt:62, `Sepia` Sheets.kt:62 | "Black"; "Tan" |
| thumbnails | `Earlier thumbnails` Sheets.kt:293, `Later thumbnails` Sheets.kt:295 | "Pages before these"; "Pages after these" |
| decrease, increase | `Decrease $label` Sheets.kt:54, `Increase $label` Sheets.kt:56 | "Smaller text", "Bigger text"; "Less line space", "More line space"; "Thinner margins", "Wider margins" |
| dismiss | `Dismiss sheet` Sheets.kt:155 | "Close" |
| approximately sign | `≈ $minutes min left` Model.kt:84 | "About 5 min left" |

### Inferences
- Items 1, 2, 4, 5 and 6 matter most. They involve lost work, repeated failure or surprise storage use.
- Items 1, 4, 7, 10, 11, 12, 13 and 17 need small code changes too. Item 1 is best fixed in code by repairing the copy on re-import.
- Longer errors (1, 4, 14, 16) need more than 2.1 seconds on screen. Keep the lost-notes warning rather than cutting it to fit.
- Trade-offs: "Reduce motion", "Sepia", "Sans serif" and "EPUB" are familiar terms in other apps. AGENTS.md names the feature "Reduce motion". File type names should stay because users see them on their files.
- Grade level is judged by plain-word choice and sentence length. Automatic scores are unreliable on strings this short.

### Gaps
- Suggestions were not tested with readers, translated, or checked for fit on small screens. The selection bar already clips at large text (docs/implementation-plan.md:43-44).

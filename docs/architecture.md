# Milton 0.9 code and data map

[Project handoff](../HANDOFF.md) · [Build and test](cloud-build.md) · [Controls and supported files](../motion/README.md)

The Gradle project is [motion](../motion/build.gradle.kts). Android supplies the persistent library, URI handling, PDF renderer and audio output. Shared Compose code owns the visible state. The JVM source folder is compiled into Android and desktop by explicit source directory entries in Gradle.

## Find the implementation

| Area | Source and responsibilities |
| --- | --- |
| Android lifecycle | [Manifest](../motion/src/androidMain/AndroidManifest.xml) and [MainActivity.kt](../motion/src/androidMain/kotlin/milton/MainActivity.kt) register the launcher and intents, attach platform callbacks to `State`, handle power and memory changes, and coordinate imports, lazy loading, removal, PDF drawing and extraction. |
| Library storage | [Catalog.kt](../motion/src/androidMain/kotlin/milton/Catalog.kt) contains the SQLite schema and queries, document-tree traversal and provider change detection. |
| Shared state | [Model.kt](../motion/src/commonMain/kotlin/milton/Model.kt) defines `Book`, `TextSource`, `Pdf`, `State`, stable locations, panels and preferences. [Samples.kt](../motion/src/commonMain/kotlin/milton/Samples.kt) supplies six built-in excerpts. |
| Shell and navigation | [Milton.kt](../motion/src/commonMain/kotlin/milton/Milton.kt) provides the palette, fonts, reusable press feedback, cover transitions, reader dismissal, warm-up and reading timer. [Settings.kt](../motion/src/commonMain/kotlin/milton/Settings.kt) is the settings page. [Library.kt](../motion/src/commonMain/kotlin/milton/Library.kt) owns tabs, lists, filters, search, sorting and the dock. [Sheets.kt](../motion/src/commonMain/kotlin/milton/Sheets.kt) owns panel gestures and content. |
| Text layout | [Flow.kt](../motion/src/commonMain/kotlin/milton/Flow.kt) measures a leaf, maps its displayed text back to source offsets and retains recently measured leaves. [ReadingSurface.kt](../motion/src/commonMain/kotlin/milton/ReadingSurface.kt) handles text selection, illustrations, continuous reading, zoom and tap behavior. |
| Reader | [Reader.kt](../motion/src/commonMain/kotlin/milton/Reader.kt) builds the layout, renders PDF bitmaps and text, drives page turns, scrubbing, toolbars and adjacent-page preparation. |
| EPUB, FB2 and comics | [EpubText.kt](../motion/src/jvmShared/kotlin/milton/EpubText.kt) parses EPUB metadata, spine order, XHTML, headings and supported styling. [Formats.kt](../motion/src/jvmShared/kotlin/milton/Formats.kt) handles FB2, bounded archive reads and comic ordering. [Comics.kt](../motion/src/jvmShared/kotlin/milton/Comics.kt) decodes Android images and reads CBZ and CBR. |
| PDF pages | [PdfDocument.kt](../motion/src/androidMain/kotlin/milton/PdfDocument.kt) renders pages and sharp tiles, and collects positioned glyphs. [PageText.kt](../motion/src/commonMain/kotlin/milton/PageText.kt) orders and classifies them. [Zoom.kt](../motion/src/commonMain/kotlin/milton/Zoom.kt) owns pinch, pan and page tint. [Marks.kt](../motion/src/commonMain/kotlin/milton/Marks.kt) owns selection, highlights, their notes and the Highlights & notes list. [PdfPanels.kt](../motion/src/commonMain/kotlin/milton/PdfPanels.kt) owns search, outline and thumbnails. |
| Markdown and text | [Markdown.kt](../motion/src/jvmShared/kotlin/milton/Markdown.kt) holds the format registry, text decoding and the Markdown layout. |
| Bitmap memory | [PagePool.kt](../motion/src/jvmShared/kotlin/milton/PagePool.kt) shares one byte-limited LRU and renderer mutex across document IDs, pages and widths. |
| Narration | [Listening.kt](../motion/src/commonMain/kotlin/milton/Listening.kt) defines the transcript, cue boundaries, `Pin`, `Narrator` interface and transport controls. [Voice.kt](../motion/src/androidMain/kotlin/milton/Voice.kt) implements offline synthesis, buffering, audio focus and playback. |
| Computer | [Desktop.kt](../motion/src/desktopMain/kotlin/milton/Desktop.kt) is the window, and [Bench.kt](../motion/src/commonMain/kotlin/milton/Bench.kt) the library, menus and pop-overs. [Computer app](computer.md) names the other files. [Preview.kt](../motion/src/desktopMain/kotlin/milton/Preview.kt) runs headless interaction checks of the phone layout with controlled input, a fake narrator and synthetic fixed pages. |

The common and desktop packages use `milton`. Android classes use `app.readmilton.study`. Check each JVM-shared file's package before importing it. Shared fonts and artwork are in [composeResources](../motion/src/commonMain/composeResources/). Android launcher resources are in [res](../motion/src/androidMain/res/).

## Import and reopening

1. The picker and Android `VIEW`, `SEND` and `SEND_MULTIPLE` enter through `MainActivity`. Initial intents and `onNewIntent` feed a URI channel. Shared attachments need a readable content URI. A single file opens after import. Multi-file batches populate the library. Android advertises the MIME types listed in the manifest.
2. `importFile` copies through the content resolver on an IO dispatcher. It selects a supported extension or MIME fallback, enforces a size cap and assigns a UUID filename. A process-wide mutex serializes work against the shelf. See [format limits](../motion/README.md#scope) before extending a decoder.
3. `duplicate` compares the SHA-256 of the copied bytes against the catalog, with a size and preference fallback for older imports. Identical bytes reuse a local ID. A changed file can create a second edition. Deleting an original does not invalidate its copy.
4. `index` calls `decode`, records metadata, saves the title and digest in preferences and attempts to cache the cover. On startup, the app enumerates private files with a corresponding title preference. A catalog hit with matching size yields a lightweight book. A miss can require full decoding. A failed decode can leave a book absent from the visible shelf.
5. A lightweight book has `indexedCount > 0` and no decoded pages. `State.open` calls the platform `hydrate` callback, which decodes it, replaces its list entry and opens the full book. Use the stored count and extent for summaries. A stub's empty pages or null PDF field cannot tell you what kind of reader to open.
6. When the reader changes, imported books outside the three most recent history entries can revert to stubs. Startup still enumerates files and loads available cover images before publishing the stored list. A large collection can therefore cost startup time and memory despite lazy document decoding.

### Linked folder

The Android tree picker obtains a persistable **read** grant. `findBooks` traverses subfolders with a visited set. `onResume` and explicit refresh signal a conflated channel. `scan` compares the URI and a stamp composed of display name, size and modification time. Unchanged entries with an existing local file are skipped. Discovery is incremental at import time, but the directory tree is still enumerated.

`Catalog.forget` sets matching source records to an empty book ID. This records a deliberate removal so an unchanged document stays removed on the next scan. A changed stamp or URI can reintroduce it. Unlinking releases the tree grant and clears the active tree preference. Private copies remain. Providers with incomplete metadata may require manual import to detect changes.

## Where data lives

Paths below are relative to the Android app sandbox. Use Android's directory APIs because paths differ by device and user profile.

| Store | Contents | Recovery implications |
| --- | --- | --- |
| `filesDir/books/<uuid>.<ext>` | Imported book bytes. The filename is `Book.id`. | Preserve IDs across migrations or remap every dependent record. Built-in sample IDs are separate. |
| `catalog.db` version 1 | `library(id, title, author, hash, bytes, units, extent)` and `sources(uri, stamp, book)`. Index on hash. | `SQLiteOpenHelper.onUpgrade` is empty in 0.5. Add migration tests before changing the schema. Losing source records also loses intentional removal markers. |
| SharedPreferences `milton` | Book registration, reading data, preferences and the linked tree URI. | Required for restoration. The URI string alone cannot restore an Android read grant. |
| `filesDir/arriving/` | Copies still being made, and an empty `<id>.new` for a book that is half added or half removed. | The next start finishes or clears them. |
| `filesDir/pictures/<id>/` | Pictures that a Markdown file in a linked folder shows. | Deleted with the book. Not in a backup. |
| `cacheDir/scan-<id>/` | Words read from scanned pages. | Disposable. |
| `cacheDir/cover-<id>.webp` and `cacheDir/speech/` | Cover thumbnails and generated speech. | Disposable. There is no persistent rendered PDF page cache. |

Android backup is disabled in the manifest. The storage figure in the UI sums files under the books directory. It excludes the APK, caches and database.

### Documents, links and notes

[Documents.kt](../motion/src/jvmShared/kotlin/milton/Documents.kt) turns Word files and web pages into the same `TextSource` as EPUB and Markdown. `TextSource.links` holds source ranges with a place in the book or a web address. `ReadText` colors them. A touch reaches `pageTaps` first, then the text records `State.under`, and on release `pageTaps` follows the link or toggles the controls. `State.follow` shows a short mark such as 12 or [3] in a card and jumps for anything else. Only http, https and mailto addresses are kept.

Right-to-left books mirror the drag and the page offsets in Reader.kt. All turning logic stays in reading order. `rtl:<id>` overrides what the file says.

### Widget and shortcut

`ShelfWidget` reads only the `widget` preferences and `filesDir/widget.webp`, which `MainActivity` saves on pause. The widget and the launcher shortcut both send `app.readmilton.study.CONTINUE`, which opens `recent` once the shelf has loaded.

### Backup format

[Backup.kt](../motion/src/jvmShared/kotlin/milton/Backup.kt) writes a zip with `books/<id>` for each import, then `milton.properties`. That file holds `format=1`, a `sum.<id>` digest per book and `data.<key>` for each preference that can travel. It comes last, so a file that was cut short is recognized. Folder links are left out, because Android's permission cannot be copied. A new kind of preference must be added to `prefixes` or `whole` there, or it will be missing from backups.

Restoring unpacks to `filesDir/restore/`, checks every digest, then moves books to the shelf and commits preferences together. A book that is already present keeps its ID, and keys from the backup are renamed to it. Lists are joined, differing notes are kept one after the other, and the current phone wins for places and settings. The catalog and covers are rebuilt from the files. Raise `BackupFormat` only for a change an older Milton could not read safely.

### Preference keys and location units

All keys below are literal templates. Replace `<id>` with the stable book ID. `State.put` updates a Compose cache and delegates persistence. Android batches ordinary string writes for about 180 ms and flushes pending writes on pause. Direct preference writes, SQL updates and filesystem changes are separate operations.

| Keys | Meaning |
| --- | --- |
| `title:<id>`, `sha:<id>`, `trees` | Import registration, digest and newline-separated tree URIs. `tree` is the single link from 0.7 and earlier. It is read when `trees` is absent and removed at the next change. |
| `pos:<id>`, `p<id>`, `done:<id>` | Current position, legacy section or page, and completion. The legacy key has no colon after the p. |
| `recent`, `history`, `seconds:<id>` | Resume ID, comma-separated history of up to 500 IDs and foreground reading seconds. |
| `favorite<id>`, `shelves`, `shelf:<label>:<id>` | Favorite flag, newline-separated collection names and membership. |
| `bookmark<key>`, `anchors:<id>` | Page bookmarks keyed by `Book.key`, plus an index of off-boundary anchors. |
| `highlight<key>`, `note<key>` | Paragraph highlights and page notes from earlier builds. Milton no longer makes them. It still draws, lists, exports and restores them, and changes them only when the reader removes one. |
| `ranges:<id>` | Comma-separated source text ranges written as `start-end`. The end is exclusive. |
| `quads:<id>` | PDF highlights, one per line, as `page\|l,t,r,b;…\|text`. Boxes are fractions of the page. Lines on the same page are inserted in reading order. |
| `note<id>#<start>-<end>`, `note<id>#<page>\|<boxes>` | The note on one highlight. The part after `#` repeats the range or the page and boxes exactly as stored in `ranges` or `quads`. |
| `pins:<id>`, `speech:<id>` | Newline-separated `at:start:label` passage pins. A PDF `start` of 1,000,000 or more counts in column-aware text, and a smaller one is a 0.5 pin matched by its label. Also and the last PDF speech location as `page:offset`. Pin labels can contain colons. |
| `size`, `spacing`, `margin`, `theme`, `auto`, `tint`, `sans`, `continuous`, `feedback`, `reduce`, `speed` | Appearance, behavior and listening choices. Speed uses a list index. A `voice` value from 0.8 or earlier is ignored. `auto` follows Android’s light or dark setting. When it is absent, a stored nonzero `theme` counts as a choice. |

Text positions use Kotlin string offsets in the parsed source. Fixed pages use zero-based page indices. For text, `splitPages` and `Book.starts` retain older section locations even though the visible page depends on width and typography. At a section boundary `Book.key` is `<id>:<section>`. Elsewhere it is `<id>:@<offset>`. Changing parsing whitespace or section splitting can move saved locations. Preserve fixtures before editing either.

Text pins use the source offset. PDF pins use the page index plus an offset into the text extracted for that page. They have no page geometry. A future PDF annotation engine will need a mapping between extracted text and page coordinates, including rotation and zoom.

### Highlights and their notes

`State.highlight` marks exactly the selected words, and `State.unmark` removes a highlight together with its note. Both edit only their own entry and leave every other saved entry as it was. A changed `Quad.toString` or a rewritten range would separate notes from their highlights, so treat both as stored formats. The note prefix already travels in backups. When both sides have a note on the same words, `merge` keeps one after the other.

`ReadText` and `pageMarks` draw a small speech bubble for a highlight that has a note. In text it sits in the space above the end of the passage and adds nothing to the text, so source offsets and page breaks do not move. On a PDF, `noteSpots` puts it in the first gap after the passage that no line of text uses, or in the margin before it when another column is in the way.

`State.entries` is the single source for the Highlights & notes list and the Markdown export.

### Data integrity risks to test

- Import, indexing and preference writes can be interrupted independently. A file without its title preference is skipped at startup. Design reconciliation before any automated cleanup.
- Removal deletes the private copy, cover, catalog entry and related preferences. The preference cleanup currently matches keys containing the ID. Audit this when adding new keys or changing ID formats.
- Opening an indexed book is asynchronous. Exercise rapid switching between a cold book and an already loaded one, rotation during hydration and delivery of a new intent while scanning.
- The SQL checks cover statements in isolation. They do not exercise Android provider permissions, process death or a schema upgrade.

## Reader performance and interaction

`State.open` captures cover bounds and restores location. `Milton` retains the library while animating the reader and delays reordering the resume card until the transition settles. The sheet header handles vertical input before the scrolling body. The reader separately arbitrates horizontal turns, pinch zoom, text selection and pull-to-close.

`readingLayout` keeps up to three text layouts for the current geometry and typography. Each `Layout` caches up to 16 measured leaves. A leaf carries offsets into the original text for selection and highlighting. Avoid doing new disk IO or layout measurement on every drag frame.

For PDF rendering, `Pages` wraps Android `PdfRenderer`. A single active renderer is protected by the pool mutex. The bitmap budget is the smaller of 36 MiB and one eighth of the app heap. Keys include file, page and width. The cache rechecks after locking to coalesce work. Clearing it advances a generation so old renders cannot repopulate the cleared cache. Visible images, covers and native allocations can exceed this budget.

At normal zoom, after a 90 ms delay the reader requests the next page in the current direction, then the other neighbor if the current page remains cached. A further 220 ms pause can trigger another page ahead. Battery saver or inactivity suppresses speculative work. The pool clears on low memory and stop. Pending jobs can cancel before decoding, but an in-progress native decode may still finish.

## Listening pipeline

`State.listen` selects the starting point. `Talk` in Listening.kt owns the queue. It runs on a coroutine scope and must never depend on recomposition or frames, because Android stops both when the screen turns off. `Listening` only draws it. Splitting into cues is a text operation. Only the current cue and about 2,700 following characters go to the voice, or 450 with battery saver.

A book is one list of cues. A PDF is one list too, read page by page. `Script` turns a page into cues, and each `Cue` carries its page. A sentence broken by a page turn is one cue on the page where it starts, so a page's cues depend on its neighbors but not on the order of loading. The one exception is the page where listening began: if it starts with a capital letter it is spoken at once, and never joined to the page above. `Talk.step` then adds pages on both sides, at least eight beyond the voice and beyond what is on screen (`Talk.look`), and drops pages more than 40 from the voice. `above` counts lines added at the front, so the list can hold its place. When the next page is not ready, `owed` remembers the request and a pause still holds. Pages that are blank, unreadable or have only silent content are passed over. The error appears only when the whole document has no words. `beginning` gives the first sentences for a place, so speech can be made before Play.

`Voice` makes a `Take` at a time on a serial worker: a paragraph, up to 290 characters. When sound is due sooner than that, the first sentences are made alone. A `.s` file beside a recording says where its sentences begin, so the transcript follows them. Each clip is named by a hash of voice and text and written under that name only when complete, so repeats and rereading cost nothing. Speech is stored as 64 kbps AAC in `cacheDir/speech`, up to 400 MB. Android may clear it. When a sentence is not saved, `opening` splits it at an early clause so sound can start sooner. A running native synthesis cannot be cancelled, and its clip is still kept.

The one [voice](voice-packs.md) is Supertonic 2, read in place from `assets/voice/` in the APK. When a readable book has been still for about a second, `Reader` passes the first minute of sentences from `beginning` to `Voice.early`, which makes them at low priority. A page turn drops the ones not yet started. Battery saver or low memory turns this off. The model leaves memory after two minutes without new work. `rest` gives its memory back and is safe while paused, because speech already made does not need the model. The thread count follows the number of fast cores, from 2 to 4. `Voice` compares recent synthesis time with playback time. When making speech takes more than 0.7 of the time it takes to play, it uses three model steps instead of five. If that is still too slow and the next sentence is not ready, it collects a head start (`headStart`), then plays for about a minute instead of stopping after every sentence. `loading` is true while playback waits for speech, and the listening screen has no status text. Saved speech is found by the exact spoken text, whole or in its two opening `pieces`, whatever the number of steps.

The main thread owns `MediaPlayer` and audio focus. Moving to the next sentence keeps focus. Pause retains the current player. A transient focus loss, such as a call, pauses and then resumes. A permanent loss or unplugged headphones stop playback. A wake lock is held only while playing, with a ten-minute limit renewed for each sentence.

**Scanned pages.** `Pages.layer` calls a page a scan when it has fewer than 16 characters and pictures fill nearly half of it. `Eyes` then finds the lines and reads them with two PaddleOCR models, on the ONNX Runtime inside the speech library. Its result goes through `analyze` like any other page, so listening, search, selection and highlights need nothing special. One page is read at a time on half the processor. The models leave memory after a minute.

[Playback.kt](../motion/src/androidMain/kotlin/milton/Playback.kt) is a media foreground service with a platform `MediaSession`. `State.announce` sends it the current book and state, and it calls `Talk` back for each control. It starts when playback starts, stops when listening ends, when the app is swiped away, or after 15 minutes paused. It needs the foreground service and wake lock permissions, and no notification permission. The model is released when Android asks for memory in the background.

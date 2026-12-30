# Milton 0.5 code and data map

[Project handoff](../HANDOFF.md) · [Build and test](cloud-build.md) · [Controls and supported files](../motion/README.md)

The Gradle project is [motion](../motion/build.gradle.kts). Android supplies the persistent library, URI handling, PDF renderer and audio output. Shared Compose code owns the visible state. The JVM source folder is compiled into Android and desktop by explicit source directory entries in Gradle.

## Find the implementation

| Area | Source and responsibilities |
| --- | --- |
| Android lifecycle | [Manifest](../motion/src/androidMain/AndroidManifest.xml) and [MainActivity.kt](../motion/src/androidMain/kotlin/milton/MainActivity.kt) register the launcher and intents, attach platform callbacks to `State`, handle power and memory changes, and coordinate imports, lazy loading, removal, PDF drawing and extraction. |
| Library storage | [Catalog.kt](../motion/src/androidMain/kotlin/milton/Catalog.kt) contains the SQLite schema and queries, document-tree traversal and provider change detection. |
| Shared state | [Model.kt](../motion/src/commonMain/kotlin/milton/Model.kt) defines `Book`, `TextSource`, `Pdf`, `State`, stable locations, panels and preferences. [Samples.kt](../motion/src/commonMain/kotlin/milton/Samples.kt) supplies six built-in excerpts. |
| Shell and navigation | [Milton.kt](../motion/src/commonMain/kotlin/milton/Milton.kt) provides the palette, fonts, reusable press feedback, cover transitions, reader dismissal, warm-up and reading timer. [Library.kt](../motion/src/commonMain/kotlin/milton/Library.kt) owns tabs, lists, filters, search, sorting and the dock. [Sheets.kt](../motion/src/commonMain/kotlin/milton/Sheets.kt) owns panel gestures and content. |
| Text layout | [Flow.kt](../motion/src/commonMain/kotlin/milton/Flow.kt) measures a leaf, maps its displayed text back to source offsets and retains recently measured leaves. [ReadingSurface.kt](../motion/src/commonMain/kotlin/milton/ReadingSurface.kt) handles text selection, illustrations, continuous reading, zoom and tap behavior. |
| Reader | [Reader.kt](../motion/src/commonMain/kotlin/milton/Reader.kt) builds the layout, renders PDF bitmaps and text, drives page turns, scrubbing, toolbars and adjacent-page preparation. |
| EPUB, FB2 and comics | [EpubText.kt](../motion/src/jvmShared/kotlin/milton/EpubText.kt) parses EPUB metadata, spine order, XHTML, headings and supported styling. [Formats.kt](../motion/src/jvmShared/kotlin/milton/Formats.kt) handles FB2, bounded archive reads and comic ordering. [Comics.kt](../motion/src/androidMain/kotlin/milton/Comics.kt) decodes Android images and reads CBZ and CBR. |
| Bitmap memory | [PagePool.kt](../motion/src/jvmShared/kotlin/milton/PagePool.kt) shares one byte-limited LRU and renderer mutex across document IDs, pages and widths. |
| Narration | [Listening.kt](../motion/src/commonMain/kotlin/milton/Listening.kt) defines the transcript, cue boundaries, `Pin`, `Narrator` interface and transport controls. [Voice.kt](../motion/src/androidMain/kotlin/milton/Voice.kt) implements offline synthesis, buffering, audio focus and playback. |
| Desktop | [Desktop.kt](../motion/src/desktopMain/kotlin/milton/Desktop.kt) opens a temporary TXT reader. [Preview.kt](../motion/src/desktopMain/kotlin/milton/Preview.kt) runs headless interaction checks with controlled input, a fake narrator and synthetic fixed pages. |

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
| `cacheDir/cover-<id>.webp` and `cacheDir/read-*.wav` | Cover thumbnails and generated speech. | Disposable. There is no persistent rendered PDF page cache. |
| `noBackupFilesDir/kokoro-986f8279/` | Extracted model, speakers, tokens, phoneme data and completion marker. | Recreated from packaged assets on first use. Change the extraction version when updating assets. |

Android backup is disabled in the manifest. The storage figure in the UI sums files under the books directory. It excludes the APK, unpacked speech model, caches and database.

### Preference keys and location units

All keys below are literal templates. Replace `<id>` with the stable book ID. `State.put` updates a Compose cache and delegates persistence. Android batches ordinary string writes for about 180 ms and flushes pending writes on pause. Direct preference writes, SQL updates and filesystem changes are separate operations.

| Keys | Meaning |
| --- | --- |
| `title:<id>`, `sha:<id>`, `tree` | Import registration, digest and one active tree URI. |
| `pos:<id>`, `p<id>`, `done:<id>` | Current position, legacy section or page, and completion. The legacy key has no colon after the p. |
| `recent`, `history`, `seconds:<id>` | Resume ID, comma-separated history of up to 500 IDs and foreground reading seconds. |
| `favorite<id>`, `shelves`, `shelf:<label>:<id>` | Favorite flag, newline-separated collection names and membership. |
| `bookmark<key>`, `highlight<key>`, `note<key>`, `anchors:<id>` | Flags and notes keyed by `Book.key` plus an index of off-boundary anchors. |
| `ranges:<id>` | Comma-separated source text ranges written as `start-end`. The end is exclusive. |
| `pins:<id>`, `speech:<id>` | Newline-separated `at:start:label` passage pins and the last PDF speech location as `page:offset`. Pin labels can contain colons. |
| `size`, `spacing`, `margin`, `theme`, `sans`, `continuous`, `feedback`, `reduce`, `voice`, `speed` | Appearance, behavior and listening choices. Voice and speed use list indices. |

Text positions use Kotlin string offsets in the parsed source. Fixed pages use zero-based page indices. For text, `splitPages` and `Book.starts` retain older section locations even though the visible page depends on width and typography. At a section boundary `Book.key` is `<id>:<section>`. Elsewhere it is `<id>:@<offset>`. Changing parsing whitespace or section splitting can move saved locations. Preserve fixtures before editing either.

Text pins use the source offset. PDF pins use the page index plus an offset into the text extracted for that page. They have no page geometry. A future PDF annotation engine will need a mapping between extracted text and page coordinates, including rotation and zoom.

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

This section describes 0.5. The [research-paper plan](research-paper-listening.md) proposes a positioned extraction path before speech synthesis. Its [tracker](research-paper-listening.md#live-implementation-tracker) records implementation status.

`State.listen` selects the starting point. `Listening` derives cues from reflowable text or calls `Pages.extract` for one PDF page using PDFBox. It checks text extraction permission and uses positional ordering. The normal PDF display remains Android's renderer. Empty or scanned pages can require an explicit Next. The cue splitter uses punctuation, paragraph breaks and a roughly 128-character limit.

Android `Voice` runs sherpa-onnx on a serial worker using two inference threads. The pinned Kokoro model maps Heart to speaker 3 and George to 26. The worker prepares WAV audio for the current cue and one cue ahead. Reuse requires the same voice and text. A generation counter rejects obsolete callbacks after a seek. The native inference already running can still take time.

The main thread owns `MediaPlayer` and audio focus. Pause retains the current player. Rate changes use playback parameters. Switching voice restarts the cue. Completion advances the transcript. Leaving the activity pauses playback. Closing listening releases the player and keeps a reading location, without saving a millisecond timestamp. The highlighted passage can appear while audio is preparing. Test actual synchronization and timing on hardware.

# Milton · Android reader 0.9

Milton uses Kotlin Multiplatform and Compose Multiplatform. The Android app targets Android 9 (API 28) and later. It uses the centered Newsreader M and six illustrated sample books. The library is local. Define passes only the selected text to an external Android dictionary or text processor, which may have its own network policy. This prototype has no server, account, analytics, sync, or network permission.

## Opening documents from other apps

If Android shows Milton in **Open with**, choose **Always** when offered to reuse that choice for matching requests. A sender that forces a chooser or uses its own viewer can behave differently. Share and the + picker are separate actions. See [the Android defaults guide](../docs/documents.md#what-a-reader-can-do-today).

## Highlights and notes

Hold a word in the book, then drag the handles to take in more. The bar offers **Highlight**, **Note**, **Copy**, **Define** and **Listen**. A highlight covers only the words you chose, in books and in PDFs.

A note belongs to those words. It is saved as you type. A small speech bubble at the end of the passage shows that a note is there. Tap the passage or the bubble to open it. To remove both, use the button under the note. Tap a highlight that has no note to remove it or add one.

The notebook in the reading bar opens **Highlights & notes**. It lists the words you marked with their notes, passages saved while listening, and bookmarks, in book order. Page notes and paragraph highlights from earlier builds are listed there too.

## What changed in 0.9

Published as [v0.9](https://github.com/3akare/milton/releases/tag/v0.9).

- **It reads whole paragraphs.** Sentences flow into each other, and a line that the page broke is read as one.
- **It starts sooner.** The same voice needs about half the work, and more is made ahead while you read.
- **Listening** has five buttons: sleep timer, back, play, forward, speed. **Back to current** appears only after you scroll away.
- **Collections** open in place. You can rename or delete one, and take a book out of it. Deleting a collection keeps its books.
- **Settings** is a full page in the dock: linked folders first, then appearance, reading, backup and storage.
- **Search** is in the library. Tap the magnifier and type.
- **PDF pages** have no zoom buttons. Pinch, or double-tap a column.
- **Scanned pages** are read aloud, searched and highlighted like any other page. The phone reads the picture itself, in the Latin alphabet.
- **RTF and OpenDocument files** open. FictionBook files show their notes and pictures, and may be zipped.
- **Markdown** can show its source, and pictures beside a file in a linked folder. **Text files** in more old encodings read correctly, and Milton says when it guessed.
- **No crash without a file chooser.** Adding a book, linking a folder and backing up stay in Milton when Android’s file chooser is turned off.
- **Quick swipes** turn the page even while the phone is busy.
- **Less battery.** A paused book, or one you only read, no longer has minutes of speech made for it.
- **Clearer words.** Shorter labels and messages. Removing a book now says that its notes go too. This came after the v0.9 release and is in the [test build](https://github.com/3akare/milton/releases/download/test/Milton.apk).
- **Safer imports.** A closed app, a full phone or a damaged file no longer leaves half a book behind.

## What changed in 0.8

Published as [v0.8](https://github.com/3akare/milton/releases/tag/v0.8).

- **One voice.** It comes with the app and works offline. The voice list, the phone voice and the extra download are gone.
- **Highlights and notes** belong to the exact words you choose. Page notes from earlier builds stay readable.
- **Back up and restore** from Settings. One file holds your books, notes, highlights and places. Restoring adds to what is already here and removes nothing.
- **Share notes and highlights** for a book as text.
- **Sleep timer** while listening. Tap the moon for 15, 30 or 60 minutes, or the end of the page or chapter.
- **Word files and saved web pages** open as books.
- **Links and footnotes work.** A note opens in a card without losing your page. Web links ask first.
- **More EPUBs open**, and Contents shows the publisher’s own chapter list.
- **Manga** turns from right to left when the file says so, or from Appearance. RAR5 comics open.
- **Missing files** are listed in Settings, under Your books. Import the same file and its notes come back.
- **Continue reading** from a home screen widget, or by holding the Milton icon.
- **Several linked folders**, each removable on its own.

## What changed in 0.7

- **Listening continues with the screen off** or in another app. The lock screen, notification and headset can pause, play, skip a sentence or stop. A call pauses it, and it carries on afterwards. Unplugging headphones pauses it. After 15 minutes paused, the notification goes away.
- **The page arrows are back** beside the slider. Swiping works as before.
- **A splash screen** shows the M while Milton starts.

## What changed in 0.6

- **Swipe to turn.** The page follows your finger and keeps its speed. Quick swipes all count. A tap on the page only shows or hides the tools.
- **PDF.** Pinch from where your fingers are, and the page sharpens when you stop. Double-tap to fit a column. Search the text. Hold a word to select, copy, define, highlight or listen from there. Contents shows the document outline and page thumbnails.
- **Papers.** Two-column pages are read in the right order. Code, formulas, figure labels, references and citation markers are skipped.
- **Listening.** Speech starts from a short first clause, and about three minutes are prepared ahead. Finished speech is saved on the phone. The one voice comes with the app and works offline.
- **Theme.** Milton follows Android's light or dark setting. **Settings**, the gear on the library, has the other themes. In a PDF, **Match pages to theme** also tints the paper.
- **Markdown** files open as formatted books. Plain text keeps its spacing.

## What changed in 0.5

### Finding and managing books

Use **+** to choose a file from Android's document picker. Android Files and other providers can also send a book attachment to Milton with **Open with** or **Share**. The sending app must supply a readable content URI and a supported MIME type. A single book opens immediately. Sharing several files adds them to the library. Sharing a web link or plain message does not import a book.

Open **Settings → Link a folder**. Android grants access to the tree you select. Milton checks that tree and its subfolders on foreground entry. You can also check manually. It does not scan your phone or run a background monitoring service. A cloud-backed provider may download files using its own connection. Stop checking the folder to release the grant while retaining the copies.

An SQLite catalog records size, title, author, digest, length and folder metadata. The source URI, name, size and modification time allow unchanged entries to be skipped. If the provider reports neither size nor date, use **+** to import a changed file. Different editions remain separate. Renames with identical bytes resolve to one copy. Missing originals never delete local books. Reading progress, bookmarks and preferences stay in the existing preference store.

Use a book's **… → Remove from Milton** to confirm removal of its private copy and reading data. A removed item from a linked folder stays removed until its source entry changes. Import it manually to get it back. Sample books cannot be removed here.

### Listening

Tap the headphones in a book. For a specific starting point, hold a word first and tap the headphones in the bar. Tap any transcript passage to play from there. The dock switches to speed, previous, pause or play, next and follow. The voice speaks English. Speeds are 1×, 1.5× and 2×. The active passage is highlighted even while it is being prepared. Long sentences are split at nearby spaces.

The bookmark in listening mode saves the current passage. Tap it under **Highlights & notes** to return with playback paused. The down arrow leaves listening and returns to the book at the active passage. PDF bookmarks in this view refer to extracted text on a page. The original PDF is never rewritten.

The voice needs no setup. The Play button turns into a ring while speech is being made. A scanned page is read by the phone first, which takes some seconds, and is remembered. Comics do not offer listening.

### Motion

The three destinations share a fixed title position and timed fades. Their lists retain separate scroll positions. Tap the selected tab to return to the top. In a nested collection, tapping Collections returns to the collection list first. Pull a sheet's header down to close it. A short drag returns the sheet. You can also tap the handle, tap the dimmed area or use Android Back. Pull sideways to move the actual page. Reversing the gesture lets you cancel. Reduce motion removes settling animations while retaining direct manipulation.

## Try it on Android

1. Press and hold a book cover to open its menu. Favorite it or add it to a named collection. In Collections, tap one to see its books, rename it or delete it. Tap the magnifier in the library to look for a title or author. The active tab slides into place.
2. Resume Moby Dick. Tap the bookmark in the upper right. Toggle it quickly to check that the confirmation pulse settles. Haptics depend on Android and device settings.
3. Tap Aa. Switch between light, sepia, dark and black. Adjust type, margins and line spacing. Tap a switch repeatedly. Use Reduce motion to compare. The gear on the library opens the same settings.
4. Close the sheet and tap the page to hide the tools. Swipe to turn pages. Change the text size and check the first line. The text reader saves your location in the book independently of the screen size, margins and font. Progress is a percentage of the source text. PDFs retain their printed page order.
5. Use the + button to import a small local file. For PDFs use + and − zoom and the contents icon for thumbnails. For text, use Contents to jump to an EPUB heading and the magnifier to find a passage. Long-press text and adjust the selection handles, then use Highlight or Define. The marker also works on the first paragraph shown. The notebook opens notes at saved locations.
6. Switch on Continuous scrolling in Aa, also for a PDF or comic. Double-tap or pinch a fixed page to zoom. Drag down from the top toolbar to return to the library. Paged text supports the gesture from the page too.
7. Import the same document under a different filename. A matching file digest reopens your existing copy.

## Navigation and memory

- The reader keeps the shelf mounted at its current scroll position. Rows are composed on demand. The library updates the resume card once the transition has settled. A hidden shelf layer leaves the drawing path while reading.
- For a fully loaded book, the library prepares its next view at its saved position after a 240 ms pause. Text layout uses a viewport-based estimate and expands the measurement window when necessary. Up to three books can retain 16 measured pages each for the current type settings. The reader prepares the next text page on a worker.
- Android keeps a single active PDF renderer for page draws. All books, zoom levels and thumbnails share a least-recently-used bitmap cache capped at the lower of 36 MiB or one eighth of the app heap. A page already on screen can remain alive after eviction. The budget applies to cached pixels, excluding the current render, visible images, library covers and native PDF allocations.
- After 90 ms on a PDF page at normal zoom, Milton first requests a page in the current travel direction and then the opposite neighbor. After a further 220 ms it may prepare a second page in that direction. Android battery saver disables speculative requests and shelf blur. Rapid navigation cancels queued requests. A native render already in progress can still finish. Duplicate requests share the cached result. Backgrounding clears the cache and closes the active renderer. Android memory pressure can also clear the cache.
- Android batches preference updates over a short interval and flushes pending changes when paused. A process crash before the batch is flushed could lose the most recent change.

## Device performance checks

The desktop preview verifies behavior. To measure frame delivery, use an Android device and a release build for final performance decisions. Check a cold launch and repeat the same actions after the cache has warmed up. Include opening the resume card, switching between two books, swiping quickly in a large illustrated PDF and dragging the slider across distant chapters. Inspect actual missed frame deadlines and memory use. A 60 Hz display allows about 16.7 ms per frame and a 120 Hz display allows about 8.3 ms.

Use `python3 checks/frames.py --hz 120` with adb available and one authorized device attached. Choose the actual refresh rate. The script uses Android frame deadlines when available and falls back to the supplied refresh rate. It reports the median, 95th percentile, number of missed deadlines and a memory snapshot. For a saved capture use `--file path/to/framestats.txt`.

To collect the raw reports directly, reset frame statistics before each run and collect them afterwards.

```sh
adb shell dumpsys gfxinfo app.readmilton.study reset
# Perform one navigation sequence.
adb shell dumpsys gfxinfo app.readmilton.study framestats
adb shell dumpsys meminfo app.readmilton.study
```

## Scope

- This is a test release. The dock samples and blurs the shelf behind it on Android 12 and newer, with an opaque tint fallback on older devices. The resume card uses cover artwork where available. The six sample books have handpicked background colors. Optical refraction remains experimental and is excluded from this build.
- The bundled books are excerpts. The reader measures text with the current type settings. Very short windows may still require vertical scrolling. After changing type or restarting, going back a page may show some familiar lines because the page boundaries have moved. Bookmarks, notes and highlights from 0.1 remain accessible via Highlights & notes. Text selection is limited to a single text block. Continuous reading resumes at block boundaries. PDF and comic pages are drawn as images. PDF text can be searched and selected; scans have no OCR.
- Test with trusted, unlocked files. The Android file picker makes a private local copy. PDF uses Android PdfRenderer. The EPUB reader follows the spine of XHTML books, mends chapters that are not valid XML, loads raster covers, reads title and author metadata, and recognizes headings, bold, italics, underlines and blockquotes. Contents shows the publisher’s list, or the headings when there is none. Links and footnotes work. Raster illustrations are grouped with the following passage. Common emphasis rules in inline styles and simple CSS classes are supported. Complex CSS, fixed-layout EPUBs and SVG are unsupported. Encrypted or malformed books may fail to open.
- Limits include 128 MiB for PDF, CBZ and CBR, 32 MiB for EPUB and Word (.docx), 12 MiB for saved web pages, 11 MiB for UTF-8 FB2, 1 MiB for Markdown and TXT, 5,000 pages or legacy text sections, 2.5 million text characters and 12 MB of expanded EPUB XML. The comic reader supports JPEG, PNG and WebP entries up to 12 MB each. CBR may be RAR4 or RAR5, without a password. Split archives are unsupported. In-book searches return up to 1,000 results.
- Android saves preferences, progress and notes between launches. Clearing data or uninstalling removes all imported copies and annotations. Make a backup from Settings first. The app never deletes the source document.
- The desktop target is a test window for the shared UI. Its transient library accepts plain text only. It does not package or validate macOS, Windows or Linux releases.

## Build and check

Use JDK 21 and an Android SDK with platform 35 and build tools 34.0.0. Set ANDROID_HOME. Run commands from this directory. Before any Android build, use Python 3 and curl to fetch the pinned speech runtime and voice. The script verifies their SHA-256 hashes. The generated .voices directory stays outside version control. The desktop preview uses a test transport and requires no voice pack.

```sh
python3 prepare-voices.py
./gradlew assembleDebug
./gradlew assembleRelease
./gradlew previewMotion
./gradlew run
```

Debug output appears at `build/outputs/apk/debug/Milton-debug.apk`. Release builds use R8, resource shrinking and a hand-authored baseline profile in `src/androidMain/baseline-prof.txt`. The rules target startup and reading code and should be refined using hardware traces. Gradle writes an unsigned APK to `build/outputs/apk/release/`. Sign it with your own protected key for distribution, using `sign.sh` or [the CI workflow](../docs/cloud-build.md#ci-builds-and-releases). [CI builds](../docs/cloud-build.md#ci-builds-and-releases) are signed with the owner’s permanent key, which is not in the repository.

The preview task checks cache coalescing, eviction, cancellation, memory trimming, book switching, interrupted transitions, migration of 0.1 bookmarks and notes, restart behavior, and text continuity across three combinations of width and type size. It exercises a 392 × 844 dp layout. It checks the reader state, bookmark, appearance panel, type switch, color themes, page turn and hidden controls. It writes stills to build/review. Set MILTON_TEST_EPUB to a local EPUB path with chapter headings to exercise the shared parser and render the chapter opener and contents. Set MILTON_ART_EPUB to a second EPUB with raster pictures to render an illustration. Set MILTON_REEL=1 to emit the numbered animation frames. On Linux use a working fontconfig configuration with TrueType system fonts such as DejaVu Sans. Skia may fail if the system default font is a web-only WOFF2 file.

After assembling, run checks/EpubCheck.java with build/tmp/kotlin-classes/debug and the Kotlin 2.1.21 standard library on the Java classpath. The smoke check constructs an EPUB with metadata, a cover reference, a heading, CSS, inline emphasis, a raster image reference, escaped paths and a reversed spine. It also checks FB2 import and numeric sorting of comic pages. Optional arguments can name additional EPUB test files.

See SOURCES.md for animation decisions and references.

### Release checks

Run `python3 checks/catalog.py` to exercise the catalog SQL in memory. Run `python3 checks/verify_package.py current.apk previous.apk` with ANDROID_HOME pointing at a local Android SDK with build-tools 35.0.0. This checks the signature, upgrade certificate, alignment, manifest registrations, absence of broad storage and network permissions, native speech classes and the voice.

For device testing, use a private test folder with a text PDF, an image-only PDF and an EPUB. Exercise the following in addition to the performance checks above.

1. Upgrade over the last release, v0.7 or newer, without clearing data. Open a previous import and confirm its progress, notes and highlights. Builds older than v0.7 used other keys and must be uninstalled once.
2. Open a PDF from Files and share the same attachment from another app. Verify that one library copy exists. Share two different files together and find both in the library.
3. Link the folder, return to the app, rename a source, then add a new file and return. Check the counts. Remove a local copy, scan again, and verify that its original is still present and that the copy stays removed.
4. Turn on airplane mode and start listening to the EPUB. Test pause within a sentence, restart and all speeds. Seek while audio is still preparing. Turn the screen off and switch apps, and confirm that playback continues. Try the lock screen, notification and headset controls, a call and unplugging headphones.
5. In the PDF transcript, save a passage, advance to the next page, close listening and return via Highlights & notes. Check a page without extractable text. Verify that the reader reports the limitation and allows skipping it.

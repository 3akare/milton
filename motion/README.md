# Milton · Android reader 0.3

Milton uses Kotlin Multiplatform and Compose Multiplatform. The Android debug build targets Android 9 (API 28) and later. It uses the centered Newsreader M and six illustrated sample books. All content stays on the device. This prototype has no server, account, analytics, sync, or network permission.

## Five things to try

1. Press and hold a book cover to open its menu. Favorite the book, then switch to Collections. Tap Search to look for a title or author. The active tab slides into place.
2. Resume Moby Dick. Tap the bookmark in the upper right. Toggle it quickly to check that the confirmation pulse settles. Haptics depend on Android and device settings.
3. Tap Aa. Switch between light, sepia, charcoal and OLED. Adjust type, margins and line spacing. Tap a switch repeatedly. Use Reduce motion to compare. The library filter button also opens appearance settings.
4. Close the sheet and tap the page to hide the tools. Swipe to turn pages. Change the text size and check the first line. The text reader saves your location in the book independently of the screen size, margins and font. Progress is a percentage of the source text. PDFs retain their printed page order.
5. Use the + button to import a small local file. For PDFs use + and − zoom and the contents icon for thumbnails. For text, use Contents to jump to an EPUB heading and the magnifier to find a passage. The marker toggles a highlight on the first paragraph shown. The notebook opens notes at saved locations.

## Navigation and memory

- The reader keeps the shelf mounted at its current scroll position. Rows are composed on demand. The library updates the resume card once the transition has settled. A hidden shelf layer leaves the drawing path while reading.
- The library prepares the most recent book at its saved position after a 240 ms pause. Text layout uses a viewport-based estimate and expands the measurement window when necessary. Up to three books can retain 16 measured pages each for the current type settings. The reader prepares the next text page on a worker.
- Android keeps a single active PDF renderer for page draws. All books, zoom levels and thumbnails share a least-recently-used bitmap cache capped at the lower of 36 MiB or one eighth of the app heap. A page already on screen can remain alive after eviction. The budget applies to cached pixels, excluding the current render, visible images, library covers and native PDF allocations.
- After 90 ms on a PDF page at normal zoom, Milton requests the next page and then the previous one. Rapid navigation cancels queued requests. A native render already in progress can still finish. Duplicate requests share the cached result. Backgrounding clears the cache and closes the active renderer. Android memory pressure can also clear the cache.
- Android batches preference updates over a short interval and flushes pending changes when paused. A process crash before the batch is flushed could lose the most recent change.

## Device performance checks

The desktop preview verifies behavior. To measure frame delivery, use an Android device and a release build for final performance decisions. Check a cold launch and repeat the same actions after the cache has warmed up. Include opening the resume card, switching between two books, swiping quickly in a large illustrated PDF and dragging the slider across distant chapters. Inspect actual missed frame deadlines and memory use. A 60 Hz display allows about 16.7 ms per frame and a 120 Hz display allows about 8.3 ms.

With an attached test device, reset frame statistics before each run and collect them afterwards.

```sh
adb shell dumpsys gfxinfo app.readmilton.study reset
# Perform one navigation sequence.
adb shell dumpsys gfxinfo app.readmilton.study framestats
adb shell dumpsys meminfo app.readmilton.study
```

## Scope

- This is a debug prototype. The dock samples and blurs the shelf behind it on Android 12 and newer, with an opaque tint fallback on older devices. The resume card uses cover artwork where available. The six sample books have handpicked background colors. Optical refraction remains experimental and is excluded from this build.
- The bundled books are excerpts. The reader measures text with the current type settings. Very short windows may still require vertical scrolling. After changing type or restarting, going back a page may show some familiar lines because the page boundaries have moved. Bookmarks, notes and highlights from 0.1 remain accessible via Bookmarks & notes. Arbitrary text selection is pending.
- Test with trusted, unlocked files. The Android file picker makes a private local copy. PDF uses Android PdfRenderer. The EPUB reader follows the spine of UTF-8 XHTML books, loads raster covers, reads title and author metadata, and recognizes headings, bold, italics, underlines and blockquotes. The contents list comes from headings. Inline illustrations, publisher CSS, fixed layouts and navigation links are unsupported. Encrypted or malformed books may fail to open.
- Limits include 32 MiB for PDF and EPUB, 1 MiB for TXT, 5,000 PDF pages or legacy text sections, 2.5 million EPUB text characters and 12 MB of expanded EPUB XML. In-book searches return up to 1,000 results.
- Android saves preferences, progress and notes between launches. Imports currently remain until app data is cleared. Clearing data or uninstalling removes all imported copies and annotations. The app never deletes the source document.
- The desktop target is a test window for the shared UI. Its transient library accepts plain text only. It does not package or validate macOS, Windows or Linux releases.
- The accompanying motion clip uses the actual shared composables rendered offscreen at a controlled 24 fps timeline with simulated input. It is not a benchmark or phone recording.

## Build and check

Use JDK 21 and an Android SDK with platform 35 and build tools 34.0.0. Set ANDROID_HOME. Run commands from this directory.

```sh
./gradlew assembleDebug
./gradlew previewMotion
./gradlew run
```

The Android package appears at build/outputs/apk/debug/Milton-debug.apk. The preview task checks cache coalescing, eviction, cancellation, memory trimming, book switching, interrupted transitions, migration of 0.1 bookmarks and notes, restart behavior, and text continuity across three combinations of width and type size. It exercises a 392 × 844 dp layout. It checks the reader state, bookmark, appearance panel, type switch, color themes, page turn and hidden controls. It writes stills to build/review. Set MILTON_TEST_EPUB to a local EPUB path with chapter headings to exercise the shared parser and render the chapter opener and contents. Set MILTON_REEL=1 to emit the numbered animation frames. On Linux use a working fontconfig configuration with TrueType system fonts such as DejaVu Sans. Skia may fail if the system default font is a web-only WOFF2 file.

After assembling, run checks/EpubCheck.java with build/tmp/kotlin-classes/debug and the Kotlin 2.1.21 standard library on the Java classpath. The smoke check constructs an EPUB with metadata, a cover reference, a heading, inline emphasis, escaped paths and a reversed spine. Optional arguments can name additional EPUB test files.

See SOURCES.md for animation decisions and references.

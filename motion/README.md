# Milton · Android interaction prototype

Milton is a Kotlin Multiplatform and Compose Multiplatform design study. The Android debug build targets Android 9 (API 28) and later. It uses the centered Newsreader M and six illustrated sample books. All content stays on the device. This prototype has no server, account, analytics, sync, or network permission.

## Five things to try

1. Press and hold a book cover to open its menu. Favorite the book, then switch to Collections. Tap Search to look for a title or author. The active tab slides into place.
2. Resume Moby Dick. Tap the bookmark in the upper right. Toggle it quickly to check that the confirmation pulse settles. Haptics depend on Android and device settings.
3. Tap Aa. Switch between light, sepia, charcoal and OLED. Adjust type, margins and line spacing. Tap a switch repeatedly. Use Reduce motion to compare. The library filter button also opens appearance settings.
4. Close the sheet and tap the page to hide the tools. Swipe across the page to change sections. Tap to restore the tools. The page number and slider reflect prototype sections, not publisher pagination.
5. Use the + button to import a small local file. For PDFs use + and − zoom and the contents icon for thumbnails. For text, the marker toggles the first paragraph of the current section. The notebook opens page notes. The magnifier searches inside the book.

## Scope

- This is a debug prototype. The controls use translucent surfaces, hairline edges and shadows. The approved concept’s full background blur, refraction and artwork-derived color are pending.
- The samples are excerpts. Text is divided into fixed sections, with vertical scrolling within longer sections. Bookmarks, highlights and notes refer to sections. Arbitrary text selection and responsive pagination are pending.
- Test with trusted, unlocked files. Open Document makes a private local copy. PDF uses Android PdfRenderer. The text-only EPUB preview follows the spine of UTF-8 XHTML books. It omits images, embedded styles, fixed layouts and navigation links. Unsupported and encrypted books can fail to open. The prototype caps PDF and EPUB files at 32 MiB, plain text at 1 MiB and sections or PDF pages at 5,000. The EPUB parser limits expanded content as well.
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

The Android package appears at build/outputs/apk/debug/Milton-debug.apk. The preview task exercises a 392 × 844 dp layout. It checks the reader state, bookmark, appearance panel, type switch, color themes, page turn and hidden controls. It writes stills to build/review. Set MILTON_REEL=1 to emit the numbered animation frames. On Linux use a working fontconfig configuration with TrueType system fonts such as DejaVu Sans. Skia may fail if the system default font is a web-only WOFF2 file.

After assembling, run checks/EpubCheck.java with build/tmp/kotlin-classes/debug and the Kotlin 2.1.21 standard library on the Java classpath. The smoke check constructs an EPUB with escaped paths and a reversed spine. Optional arguments can name additional EPUB test files.

See SOURCES.md for animation decisions and references.

# Milton for computers

[Delivery tracker](implementation-plan.md#delivery-tracker) · [Architecture](architecture.md) · [Handoff](../HANDOFF.md)

For Windows 10 and 11, Macs with an Apple chip and macOS 14, and 64-bit Linux. The owner asked for it on 1 January 2027, before 0.9.1 and the cloud. [Installation and keys](../motion/desktop/release.md) are in the release text.

The layout is the owner's agreed design, [Milton-Desktop-hybrid.png](../concepts/Milton-Desktop-hybrid.png): a sidebar with Library, Reading, Favorites, Finished, Highlights & notes, the collections, and Settings at the foot. **There is no dock on a computer.** The first build stretched the phone's screens over the window, and the owner rejected it on sight. Do not go back to that.

- [Bench.kt](../motion/src/commonMain/kotlin/milton/Bench.kt) holds the sidebar, the books, the menus and the pop-overs. A phone never shows it, and a computer never shows the phone's Library.kt or sheets. `State.computer` decides.
- On a Mac the window's own buttons lie over the sidebar, so there it fills the whole side instead of floating.
- Under 800 dp the sidebar hides behind a button, so that the covers keep their size.
- Right-click a book or a collection for its menu. The bar over an open book has the way back, contents, notes, Listen, Aa, Find and the bookmark. What they open hangs from the button.
- Labels are in DM Sans, as in the design. [The letters](../motion/src/desktopMain/resources/) travel with the app.
- From the design, the filter button was left out, because Recent beside More books does the same. Bookmarks is Highlights & notes, which holds them too.
- The page is no wider than 860 dp, the mouse selects text, the wheel scrolls and zooms, and a book scrolls continuously unless the reader turns that off.
- A long column is built from whole paragraphs, `Book.blocks`, never from the stored sections, `Book.starts`, which can begin mid-sentence. The ← and → beside the slider, and the keys, move it by one screen. Its end marks the book finished.

## Where things are

Everything is in [desktopMain](../motion/src/desktopMain/kotlin/milton/), except what Android shares.

| File | What it does |
| --- | --- |
| [Desktop.kt](../motion/src/desktopMain/kotlin/milton/Desktop.kt) | The window, keys, choosers, drag and drop, and `Computer`, which connects the screens to the library |
| [Shelf.kt](../motion/src/desktopMain/kotlin/milton/Shelf.kt) | The library on disk: import, folders, covers, removal, backup and restore |
| [Keep.kt](../motion/src/desktopMain/kotlin/milton/Keep.kt) | Saved values, with the same keys as Android. Written to a new file, then swapped, with the last good one kept |
| [PdfDocument.kt](../motion/src/desktopMain/kotlin/milton/PdfDocument.kt) | Pages, drawn by PDFium. Android's own PDF pages come from the same engine |
| [PdfText.kt](../motion/src/jvmShared/kotlin/milton/PdfText.kt) | The words of a PDF and of a scan. Shared with Android through [PdfNames.kt](../motion/src/desktopMain/kotlin/milton/PdfNames.kt), because PDFBox has another package name there |
| [DesktopVoice.kt](../motion/src/desktopMain/kotlin/milton/DesktopVoice.kt), [Sound.kt](../motion/src/desktopMain/kotlin/milton/Sound.kt) | The same voice and quality as the phone, saved speech, faster playback at the same pitch, and the speaker |
| [Folders.kt](../motion/src/desktopMain/kotlin/milton/Folders.kt) | The system's own window for choosing a folder on Windows and Linux. Java only has an old-looking one |
| [Door.kt](../motion/src/desktopMain/kotlin/milton/Door.kt) | One Milton per library. A second one passes its files to the first and leaves |
| [Native.kt](../motion/src/desktopMain/kotlin/milton/Native.kt) | Finds the libraries and models beside the app |
| [Trial.kt](../motion/src/desktopMain/kotlin/milton/Trial.kt) | The check of all of these together |

The library is in `~/Library/Application Support/Milton` on a Mac, `%LOCALAPPDATA%\Milton Library` on Windows and `~/.local/share/milton` on Linux. Books are copied in, so the original can move. `MILTON_HOME` points Milton at another folder, for checks.

## Build and check

From `motion/`, with JDK 21 and Python 3 with `onnx` and `numpy`:

```sh
python3 prepare-voices.py --desktop   # the voice, PDFium and the scan reader for this kind of computer
./gradlew tryComputer                 # needs a screen: on a bare Linux machine, put xvfb-run -a in front
./gradlew runDistributable            # open the real app
./gradlew packageMsi                  # or packageDmg, packageDeb. Each only on its own system
```

`tryComputer` opens a scan, a text file and a paper, listens through a pretend speaker that records what would be heard, closes, opens the same library again, backs it up, removes a book and restores it. Pictures and the recording go to `build/trial/`. `MILTON_TRIAL` names another folder and other books. `MILTON_TRIAL="window build/trial"` opens the real window with the pretend speaker.

[The Computer workflow](../.github/workflows/computer.yml) builds all three when a commit message contains `[computer]`. It installs each package on a real machine of that kind, opens a PDF with it and puts a picture of the screen in the log. `[computer release]` also publishes them, only if all three pass. Android's workflow skips those commits, so push Android changes without that word as well. Its jobs do not fail the run, because a failed run emails the owner: read the log.

## Two things not to undo

- **Linux.** The library that draws the screens (Skiko) offers its own copy of the C++ runtime to every library loaded after it. With the Java that ships in the package, the voice then crashes. The `drawingApart` task in [build.gradle.kts](../motion/build.gradle.kts) marks those symbols as ordinary ones. An Ubuntu build of Java hides the fault, so test with Eclipse Temurin.
- **Windows** does not delete a file that is open. Close the PDF engine before removing or replacing a book.

## Limits

- No paid Microsoft or Apple certificate. Both systems warn the first time. The release text says what to press.
- No Mac with an Intel chip: the voice has no library for it.
- A new version is a new download. Milton never goes online to look for one.
- Media keys and the lock screen do not control playback.

## What has been checked

1 January 2027. **The new layout, in the real window on the Linux build machine:** every place in the sidebar, a new collection, the book menu, sorting, covers and lines, search, Settings, a linked folder, arrow keys, a text book and a PDF, one page at a time and continuous, selecting, highlighting, a note, Find, contents, Aa, listening, dark, and a window 700 wide. `tryComputer` passes.

**On GitHub's Windows Server 2025, macOS 26 and Ubuntu machines,** [run 53151535133](https://github.com/3akare/milton/actions/runs/53151535133): books open, a scan is read, the voice speaks through a pretend speaker, 1.5 and 2 times keep the pitch, a book reopens at its place, a backup restores, and each package installs, opens its library and a PDF, and stays open. The pictures of Windows and the Mac were looked at.

**Published on 2 January 2027** as [computer-v0.9](https://github.com/3akare/milton/releases/tag/computer-v0.9), from eb92922 by [run 53222408632](https://github.com/3akare/milton/actions/runs/53222408632). All three machines passed. The three files were downloaded again and match the SHA-256 that GitHub lists.

**Not checked:** a real speaker, because these machines have none. Dragging files onto the window. Restoring a backup made by a phone: both use the same code and format, and the computer's own backup restores. The first-time warnings of Windows and macOS. Windows 10. The owner's own computer.

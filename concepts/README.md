# Milton library studies

These are static design studies for discussion. No reader, installer or sync service is included. Open android.png and desktop.png to compare the directions. The a, b and c images show each design at twice its logical resolution. The HTML boards and local assets are editable source material. The HTML files already contain the artwork and require no build step.

## Three ways to find a book

- A · Books. The last book has a compact resume row. All remaining titles appear once in the grid. This works well for readers who remember a book by its cover.
- B · Liquid Glass. Open books form a carousel. The active cover sets the background hue. Unread titles sit below. Keep a direct route to the full library so someone with dozens of books in progress can still scan them quickly.
- C · Editorial. One chronological list shows titles, authors and progress. Wide windows add format and recency. Use this as a list view for large collections and documents with indistinct covers.

All three use the same twelve titles, with Moby Dick at 38%, The Great Gatsby at 64% and Pride and Prejudice at 12%. The covers are illustrations for the study. The phone frame, system indicators, glass and shadows are visual simulations.

## Desktop direction

The desktop studies show the content area of a 1280 × 820 window. Retain each operating system’s title bar, file dialogs and window controls. In narrow windows, collapse the sidebar before shrinking covers. Preserve the last selected book when resizing.

- Support file drop and multi-select alongside the system picker. Offer Command+O on macOS and Ctrl+O on Windows and Linux.
- Put focus in library search with / outside text inputs. Use arrows to navigate books, Enter to open and Escape to dismiss transient controls. Always show keyboard focus.
- Keep the shared design independent of any one blur API. Test opaque alternatives and adjustable text size on all four platforms.
- Keep Android as the first target. Evaluate Kotlin and Compose Multiplatform for the library, shared metadata and position model. Verify a reflowable EPUB with footnotes and a large scanned PDF on each platform before choosing a renderer. Check selection, keyboard focus, screen readers and location restoration. A shared library interface alone does not guarantee reader compatibility.
- Package and sign each desktop build on the corresponding OS. See [Kotlin desktop distributions](https://kotlinlang.org/docs/multiplatform/compose-native-distribution.html). Desktop availability and cross-device sync are separate decisions.

## Source

The static sheets use Newsreader for headings, DM Sans for labels and Lucide glyphs. Font and icon licenses are included. The optional compose.cjs source generates the HTML with Node, React 19, React DOM 19 and lucide-react 1.96.0. It does not implement any application behavior.

## Combined direction

Milton-Android-hybrid.png shows the combined library and the same page with controls hidden and visible. Milton-Desktop-hybrid.png shows a desktop library. Open hybrid.html to inspect both boards. Chapter text is from Herman Melville’s Moby Dick, chapter 47, via Project Gutenberg #2701. Progress and remaining pages are illustrative. The glass treatment and cover-derived colors are static mockups.

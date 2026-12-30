# Opening and reading documents on Android

[Delivery tracker](implementation-plan.md#delivery-tracker) · [current controls and limits](../motion/README.md#scope) · [Listening to papers](research-paper-listening.md)

## The experience to build

A reader taps a Markdown note in Files, chooses Milton, and sees the first heading and readable paragraphs. On a later tap the same note resumes at the saved line. A PDF opens as a page with its layout intact. A plain text document stays plain even if it contains asterisks. None of these paths requires a voice download, account or library tour.

For compatible implicit **Open with** requests, the Android resolver can offer **Milton → Always**. When offered and selected, the next matching request should open directly in Milton. The system manages that choice. Do not add a simulated “Make default” switch inside Milton. There is no general document-reader role in [Android RoleManager](https://developer.android.com/reference/android/app/role/RoleManager).

### What a reader can do today

1. In Files, tap a supported document. If Android asks, select Milton and choose **Always** if available. Test a second document of the same type. Repeat for other types as needed.
2. If an existing app automatically opens, look under **Android Settings → Apps → that app → Open by default → Clear defaults** where available. Labels and behavior vary by Android version and manufacturer. Avoid resetting all apps. Changing web link verification is unrelated to local documents.
3. If the sender uses its own viewer, explicitly targets an app, or forces a chooser, it can bypass or suppress a saved preference. Use its **Open with** action, **Share** the attachment to Milton, or use Milton's **+** picker. Neither sharing nor picking a file inside Milton establishes a system default.

Android matches intent action, categories, URI and reported MIME type. It does not promise a permanent binding by filename suffix. A provider may report both .md and .txt as text/plain, so one default may cover both. Another may send text/markdown, requiring a separate choice. A generic binary MIME type may keep Milton out of the resolver entirely. See [app chooser behavior](https://developer.android.com/training/basics/intents/sending), [intent matching](https://developer.android.com/guide/components/intents-filters) and [data filters](https://developer.android.com/guide/topics/manifest/data-element).

## Format coverage

The first column is the delivery scope. Treat the last column as tests or proposed work. A manifest entry only establishes eligibility. It does not prove a file can be read.

| Format | Verified from 0.5 code | Required behavior and test fixtures |
| --- | --- | --- |
| **Markdown** — .md, .markdown | 0.6: text/markdown and text/x-markdown, plus named files arriving as text/plain. Headings, lists, tasks, emphasis, code, quotes and tables as rows. Remote images and HTML stay inert. 1 MiB. | 0.8 follows heading links and opens web links after confirmation. Still open: a Rendered / Source toggle and local images. |
| **TXT** — .txt | 0.6: UTF-8, UTF-16 with BOM and a Windows-1252 fallback. Line breaks and indentation are kept unless the file is hard-wrapped prose. 1 MiB. | Say when the encoding was guessed. Test long lines and bounded large-file handling before raising limits. |
| **PDF** — .pdf | application/pdf, Android rendering, zoom, thumbnails and on-demand PDFBox speech extraction. 128 MiB import cap. | Test born-digital, rotated, two-column, scanned, annotated, very tall, encrypted and extraction-restricted files. Preserve page fidelity. Search, page selection and OCR are distinct features. |
| **EPUB** — .epub | application/epub+zip, spine-ordered reflowable text, selected styles, headings and raster images. 0.8 adds HTML entities, the publisher’s contents, links, in-place footnotes, right-to-left page turns and repair of chapters that are not valid XML. 32 MiB. | Nested contents are shown flat. Check links, footnotes, emphasis, captions, right-to-left text, illustrations and fixed layouts. Preserve supported content and report unsupported features. No DRM support. |
| **Word** — .docx | 0.8: headings, bold, italic, lists, tables as rows, links, footnotes, endnotes and pictures. Tracked deletions and comments are left out. 32 MiB. | Test real documents with text boxes, equations, nested tables and unusual styles. The older .doc is unsupported. |
| **Web page** — .html, .htm, .xhtml | 0.8: a saved page as text, using its article when it marks one. Nothing is fetched and scripts never run. Pictures show their description only. 12 MiB. | Test pages from several browsers and old encodings. .mhtml is unsupported. |
| **FB2** — .fb2 | application/x-fictionbook+xml, UTF-8 XML, basic sections and metadata. 11 MiB. | Include non-Latin titles, verse, nested sections, embedded cover, notes and invalid XML. Investigate .fb2.zip separately. |
| **CBZ** — .cbz | application/vnd.comicbook+zip or application/x-cbz, JPEG/PNG/WebP images, numeric ordering. 128 MiB. | Test folders, pages 1/2/10, mixed image sizes, orientation, zoom, RTL progression, unreadable entries and memory pressure. |
| **CBR** — .cbr | application/vnd.comicbook-rar or application/x-cbr. RAR4 and RAR5, including solid archives, which are unpacked once into the cache. Passwords are refused with a reason. 128 MiB. | Test supported archives and actionable errors for RAR5, solid, encrypted and multipart inputs. Review licensing before expanding support. |

Current secondary limits include 5,000 fixed pages or legacy sections, bounded archive expansion and image sizes. See [the parser and renderer map](architecture.md#find-the-implementation). Keep the limits visible in errors. Do not imply a book that fits the file-size limit is guaranteed to parse.

**Candidates after core coverage.** Prioritize RTF and ODT for notes, articles and papers. Evaluate DRM-free MOBI/AZW3, DjVu, image folders or image-only books, and Markdown aliases such as .mdown against demand, parser fidelity, accessibility, performance and distribution rights. Consider CSV or other table formats only with a useful table view. Each candidate needs a real parser, file samples, size limits, a reading and location model, and Android routing tests before registration. Keep protected formats, arbitrary ZIP/RAR, executables and generic binaries outside advertised support. Do not advertise “all formats.”

## Implementation sequence

### 1. Make detection consistent

The [manifest](../motion/src/androidMain/AndroidManifest.xml), [picker and intent importer](../motion/src/androidMain/kotlin/milton/MainActivity.kt), [folder walker](../motion/src/androidMain/kotlin/milton/Catalog.kt), decoder, storage limits, filters and [APK checks](../motion/checks/verify_package.py) currently maintain separate lists. Introduce a shared format registry and a test that compares its Android declarations with both VIEW and SEND filters. Cover SEND_MULTIPLE separately. Keep the simple desktop picker clearly scoped.

- Match lowercased extensions, MIME aliases stripped of parameters, resolver metadata and a bounded sample of the content. For text/plain named .md, prefer Markdown. For .txt, keep literal text. If a nameless text attachment is ambiguous, allow **View as Markdown** without converting its source. When signatures conflict, present a recoverable format error or a safe choice. Never render unknown bytes as prose.
- Keep ACTION_VIEW with CATEGORY_DEFAULT and readable content URIs. Handle first launch, singleTop delivery, process restoration and repeated requests. Use the type supplied by the sender as a hint if the resolver supplies none. Handle attachment streams and ClipData without double import. Distinguish text pasted into Share from a file. Reject untrusted paths and avoid broad */* or application/octet-stream manifest claims. The in-app picker can still inspect a user-selected file.
- Route authorized folder scans through the same validation. Some providers offer no stable date, size or extension. Track unsupported, duplicate and inaccessible files separately. Respect [Android's storage access restrictions](https://developer.android.com/training/data-storage/shared/documents-files), including Android 11+ restrictions on selecting the Download root. Picking one document differs from granting a tree.
- Preserve private copies by default and explain this once. Reading a changing note through Open with needs an explicit edition policy. Identical bytes should reopen the saved copy. Offer to keep both versions when bytes change, with a path to revisit the original annotations. Never overwrite or delete the source. Identical .txt and .md content may need different presentation. Store the view preference separately from the digest, preserving IDs and anchors.

### 2. Render Markdown as a book

Build on a tested parser for [CommonMark](https://spec.commonmark.org/0.31.2/) with selected [GitHub Flavored Markdown](https://github.github.com/gfm/) extensions. The [registered media type](https://www.rfc-editor.org/rfc/rfc7763.txt) is text/markdown. Confirm Android/JVM compatibility, source-span support and licensing before picking a dependency. Do not strip punctuation with a collection of regexes.

- Parse a block tree with source ranges. Derive readable text, heading navigation, emphasis, links, lists, tasks, blockquotes, thematic breaks, nested sections, inline and fenced code. Provide **Rendered / Source** in the existing book options. Keep source read-only and byte-preserving. Render complex blocks as dedicated components or accessible fallbacks. The current text style model alone cannot express a full table.
- Use the existing typography, appearance controls and margins. Keep code monospaced, retain indentation, support wrapping or local horizontal scrolling and avoid stealing page gestures. Tables need header associations and a narrow-screen row view. No cropped content. Raw HTML must be inert. Never run scripts, fetch remote images automatically or follow unsafe links. Confirm external navigation. Read local illustrations only within explicitly authorized locations and show alt text when absent.
- Preserve raw-source offsets through decoding, line-ending normalization, formatting and speech. Search, selection, notes, highlights, pins and resume must work across font changes, restarts and Rendered / Source toggles. Do not reuse a rendered index as a raw-file offset. Old TXT positions require a compatibility map if normalization changes.
- Speak headings and prose in order. Speak link labels, useful image alternatives and list content. Skip URLs, syntax, fenced code and table noise by default. Keep code and equations readable on screen. Use the same reveal and read-once policy as [research-paper listening](research-paper-listening.md).
- With a broken document, keep the reader responsive and offer safe source view when possible. Never silently return a blank shelf, a partially registered copy or missing paragraphs.

### 3. Prove Android routing and reading

Use a clean resolver profile and a second compatible reader. Exercise real implicit intents from Files and another provider. Launching Milton explicitly can test its receiving path but cannot prove chooser behavior.

| Scenario | Evidence to collect |
| --- | --- |
| Open the same supported MIME twice | Record whether Android offered Always. After selection, reopen another matching file, restart the sender and repeat. Verify the book, progress and copy count. |
| Already-default app, forced chooser, sender preview | Confirm the recovery guidance. Document provider and OS variation. No promise to override the sender. |
| .md, .markdown and .txt with MIME aliases, mixed case, nameless and generic types | Check picker, VIEW, SEND, SEND_MULTIPLE and linked-folder discovery separately. Verify raw versus rendered presentation. Check the unsupported MIME fallback via +. |
| Cold start, warm reader, rotation during IO, duplicate taps and a revoked URI | The latest explicit open wins. Never show another book's cover, progress or narration. Explain missing access without losing the old copy. |
| Corrupt, oversize, unsupported or changed content | Clear reason and safe recovery. No broad permission request, orphaned copy or lost annotation. |
| Reading round trip | For every format advertised, open a real file, navigate, change appearance or zoom, bookmark, leave, restart, restore and remove only the private copy. For text formats also search, highlight and listen when supported. |

Use the [Markdown sample](../motion/checks/fixtures/reading.md) as both a .md and a byte-identical .txt, then repeat with the [plain text sample](../motion/checks/fixtures/reading.txt). These are proposed inputs. Record test results with the relevant delivery row. The samples alone are not an automated renderer test.

# Opening and reading documents on Android

[Delivery tracker](implementation-plan.md#delivery-tracker) · [current controls and limits](../motion/README.md#scope) · [Listening to papers](research-paper-listening.md)

## The experience to build

A reader taps a Markdown note in Files, chooses Milton, and sees the first heading and readable paragraphs. On a later tap the same note resumes at the saved line. A PDF opens as a page with its layout intact. A plain text document stays plain even if it contains asterisks. None of these paths requires an account, a download or a library tour.

For compatible implicit **Open with** requests, the Android resolver can offer **Milton → Always**. When offered and selected, the next matching request should open directly in Milton. The system manages that choice. Do not add a simulated “Make default” switch inside Milton. There is no general document-reader role in [Android RoleManager](https://developer.android.com/reference/android/app/role/RoleManager).

### What a reader can do today

1. In Files, tap a supported document. If Android asks, select Milton and choose **Always** if available. Test a second document of the same type. Repeat for other types as needed.
2. If an existing app automatically opens, look under **Android Settings → Apps → that app → Open by default → Clear defaults** where available. Labels and behavior vary by Android version and manufacturer. Avoid resetting all apps. Changing web link verification is unrelated to local documents.
3. If the sender uses its own viewer, explicitly targets an app, or forces a chooser, it can bypass or suppress a saved preference. Use its **Open with** action, **Share** the attachment to Milton, or use Milton's **+** picker. Neither sharing nor picking a file inside Milton establishes a system default.

Android matches intent action, categories, URI and reported MIME type. It does not promise a permanent binding by filename suffix. A provider may report both .md and .txt as text/plain, so one default may cover both. Another may send text/markdown, requiring a separate choice. A generic binary MIME type may keep Milton out of the resolver entirely. See [app chooser behavior](https://developer.android.com/training/basics/intents/sending), [intent matching](https://developer.android.com/guide/components/intents-filters) and [data filters](https://developer.android.com/guide/topics/manifest/data-element).

## Format coverage

The second column describes the 0.9 code. The third is what still needs testing. A manifest entry only establishes eligibility. It does not prove a file can be read.

| Format | In the code | Still to test |
| --- | --- | --- |
| **Markdown** — .md, .markdown | text/markdown and text/x-markdown, plus named files arriving as text/plain. Headings, lists, tasks, emphasis, code, quotes and tables as rows. Heading links work and web links ask first. Remote images and HTML stay inert. 1 MiB. | Files from several providers, with and without a MIME type. |
| **TXT** — .txt | UTF-8, UTF-16 with or without a mark, and a guess between Windows-1252, Windows-1251 and KOI8-R, announced on opening. Line breaks and indentation are kept unless the file is hard-wrapped prose. 1 MiB. | Long lines and files near the limit. Asian encodings are not guessed. |
| **PDF** — .pdf | application/pdf, Android rendering, pinch zoom, search, selection, highlights, outline, thumbnails and PDFBox text for listening. A page that is only a picture is read on the phone, in the Latin alphabet. 128 MiB. | Real scans, rotated, annotated, very tall and extraction-restricted files. Sideways and handwritten pages are not read. |
| **EPUB** — .epub | application/epub+zip, spine-ordered reflowable text, selected styles, headings and raster images. Also HTML entities, the publisher’s contents, links, in-place footnotes, right-to-left page turns and repair of chapters that are not valid XML. 32 MiB. | Nested contents are shown flat. Check links, footnotes, emphasis, captions, right-to-left text, illustrations and fixed layouts. Preserve supported content and report unsupported features. No DRM support. |
| **Word** — .docx | Headings, bold, italic, lists, tables as rows, links, footnotes, endnotes and pictures. Tracked deletions and comments are left out. 32 MiB. | Test real documents with text boxes, equations, nested tables and unusual styles. The older .doc is unsupported. |
| **Web page** — .html, .htm, .xhtml | A saved page as text, using its article when it marks one. Nothing is fetched and scripts never run. Pictures show their description only. 12 MiB. | Test pages from several browsers and old encodings. .mhtml is unsupported. |
| **FB2** — .fb2 | application/x-fictionbook+xml, zipped (.fb2.zip, .fbz) or plain, in the encoding the file names. Notes open in place, and pictures show. 11 MiB. | Real books with verse, nested sections and tables. |
| **RTF** — .rtf | application/rtf and text/rtf. Headings, bold, italic, lists, tables as rows, links, footnotes, PNG and JPEG pictures, and the code pages RTF names. 24 MiB. | Real files from WordPad, TextEdit and Word. |
| **OpenDocument** — .odt | application/vnd.oasis.opendocument.text. The same as Word files. Tracked deletions, comments and printed contents lists stay silent. A password is refused with a reason. 32 MiB. | Real files from LibreOffice and Google Docs. |
| **CBZ** — .cbz | application/vnd.comicbook+zip or application/x-cbz, JPEG/PNG/WebP images, numeric ordering. 128 MiB. | Test folders, pages 1/2/10, mixed image sizes, orientation, zoom, RTL progression, unreadable entries and memory pressure. |
| **CBR** — .cbr | application/vnd.comicbook-rar or application/x-cbr. RAR4 and RAR5, including solid archives, which are unpacked once into the cache. Passwords are refused with a reason. 128 MiB. | Real RAR4, RAR5 and solid archives, and the messages for locked and split ones. Junrar licensing is part of REL-3. |

Current secondary limits include 5,000 fixed pages or legacy sections, bounded archive expansion and image sizes. See [the parser and renderer map](architecture.md#find-the-implementation). Keep the limits visible in errors. Do not imply a book that fits the file-size limit is guaranteed to parse.

**Next formats.** Candidates: DRM-free MOBI/AZW3, DjVu, image folders, Markdown aliases such as .mdown, and table formats such as CSV with a useful table view. Each needs a real parser, file samples, size limits, a reading and location model, and Android routing tests before registration. Keep protected formats, arbitrary ZIP/RAR, executables and generic binaries outside advertised support. Do not advertise “all formats.”

## How files are recognized and read

One [format registry](../motion/src/jvmShared/kotlin/milton/Markdown.kt) lists the suffixes, MIME types and size limits for the picker, intents, folder scans and importer, and a host check compares it with the [manifest](../motion/src/androidMain/AndroidManifest.xml). A known suffix wins over the MIME type a provider reports. A file of no known type is refused, as is a text file containing NUL bytes. The manifest makes no broad `*/*` or `application/octet-stream` claim.

Milton keeps a private copy and never changes or deletes the source. Identical bytes reopen the saved copy. Changed bytes make a new edition, and the earlier one keeps its notes.

Markdown is parsed with CommonMark and the GitHub table, task and strikethrough extensions, then laid out as a book. Raw HTML stays inert, nothing is fetched and web links ask first. Saved places count rendered text, so a parser change needs a map from the old offsets.

**Show Markdown source**, in Aa, shows the file as written, for reading and copying only. A relative picture shows when the file came from a linked folder, because only then may Milton read what lies beside it. It is copied to `files/pictures/<id>/` and is not part of a backup.

## Routing checks still to run

The delivery tracker lists these as DOC-2.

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

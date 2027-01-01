# Milton interaction study

## Motion choices

- On press, compress a book by 3%, a row by 2%, and an icon by up to 12%. Return with a damped spring. Cancel the old target on a second touch. No delayed navigation.
- Use one sliding selection pill for Library, Collections and Search. Switches share the response of the pill and briefly stretch as they move.
- Let appearance controls open from the bottom in 300 ms. Close them faster, in 195 ms. Change the palette over 210 ms, with no flash of a white background in dark mode.
- A book expands from its measured cover position over 270 ms. Closing takes 205 ms. A downward drag follows the finger and springs back if released below the dismissal threshold. The shelf remains still until the reader covers it.
- In 0.5, paginated turns translate the current page and its neighbor together as the finger moves. Toolbars animate independently of the text. No bounce on the body, looping decoration, vibration while paging or sound.
- The reading slider targets a 210 ms transition when its value changes outside a drag. While dragging it follows the finger directly.
- The bookmark fills and gives a small confirmation pulse. Haptics use the system feedback service and depend on the device. Respect disabled system animations and a manual Reduce motion switch.

These numbers are design choices to review on hardware. Further testing should compare release performance at 60 and 120 Hz and check TalkBack, battery saver, high font scales and gesture navigation.

## References

- [Compose animation specs and interruption](https://developer.android.com/develop/ui/compose/animation/customize)
- [Compose animation guide](https://developer.android.com/develop/ui/compose/animation/quick-guide)
- [Value-based animations](https://developer.android.com/develop/ui/compose/animation/value-based)
- [Android haptic principles](https://developer.android.com/develop/ui/views/haptics/haptics-principles)
- [WCAG 2.3.3, animation from interactions](https://www.w3.org/WAI/WCAG22/Understanding/animation-from-interactions.html)

## Assets

The cover illustrations and Android monogram were developed for Milton. The font files are static instances of Newsreader and Source Serif 4 from Google Fonts. See the OFL files for licenses. The icons were converted from Lucide SVG to Android vector paths. See Lucide-LICENSE.

The samples contain short plain-text excerpts from US public-domain works. Check local rights before distribution.

| Work | Source edition |
| --- | --- |
| Moby Dick | https://www.gutenberg.org/ebooks/2701 |
| The Great Gatsby | https://www.gutenberg.org/ebooks/64317 |
| Pride and Prejudice | https://www.gutenberg.org/ebooks/1342 |
| The Time Machine | https://www.gutenberg.org/ebooks/35 |
| Alice’s Adventures in Wonderland | https://www.gutenberg.org/ebooks/11 |
| Frankenstein | https://www.gutenberg.org/ebooks/84 |


## Additional dependencies in 0.4

- [Junrar](https://github.com/junrar/junrar) 8.1.2 provides read-only CBR extraction. The UnRAR code may not be used to develop a RAR-compatible archiver.
- [SLF4J](https://www.slf4j.org/) 2.0.17 provides the logging API used by Junrar.
- [AndroidX ProfileInstaller](https://developer.android.com/jetpack/androidx/releases/profileinstaller) 1.4.0 installs the bundled runtime profile.

Third-party notices are included under src/androidMain/assets/notices.

## Android 0.5

Test feedback identified inconsistent tab changes, a handle that could not dismiss its sheet, and page turns that only responded after release. The following decisions combine that feedback with platform guidance. The exact timing and travel values are choices for this interface.

- [Nielsen Norman Group on animation duration](https://www.nngroup.com/articles/animation-duration/) and [Compose transitions](https://developer.android.com/develop/ui/compose/animation/value-based) informed the shared header and list fades. The heading keeps one leading edge while title widths change.
- [Compose drag, swipe and fling](https://developer.android.com/develop/ui/compose/touch-input/pointer-input/drag-swipe-fling) and [WCAG 2.2 dragging movements](https://www.w3.org/WAI/WCAG22/Understanding/dragging-movements.html) support direct control with a tap alternative. The sheet header is separate from the scrolling body. Finger travel and release velocity both influence dismissal.
- [Compose performance guidance](https://developer.android.com/develop/ui/compose/performance/bestpractices) informed layer translation and deferred state reads. The current leaf and its visible neighbor move without crossfading two pages of text.
- Android references for [storage access](https://developer.android.com/training/data-storage/shared/documents-files), [receiving files](https://developer.android.com/training/sharing/receive), [media playback](https://developer.android.com/reference/android/media/MediaPlayer) and [audio focus](https://developer.android.com/media/optimize/audio-focus).
- [PDFBox-Android 2.0.27.0](https://github.com/TomRoush/PdfBox-Android) provides text extraction.
- The voice is [Supertonic 2](https://huggingface.co/Supertone/supertonic-2) by Supertone Inc., speaker 6, in the [int8 form published by sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx/releases/tag/tts-models) (`sherpa-onnx-supertonic-tts-int8-2026-03-06`). The weights are under the BigScience Open RAIL-M License, not an open-source licence. It allows redistribution with a copy of the licence and its use restrictions. Both are in [OpenRAIL-M.txt](src/androidMain/assets/notices/OpenRAIL-M.txt), which holds the standard text from [ScanCode’s licence database](https://scancode-licensedb.aboutcode.org/bigscience-open-rail-m.html). It has not been compared with the copy in Supertone’s repository. The MIT licence inside the archive covers only Supertone’s sample code. Added in 0.8.
- [sherpa-onnx 2.0.4](https://github.com/k2-fsa/sherpa-onnx/tree/v2.0.4) (Apache 2.0) and [ONNX Runtime 1.28.2](https://github.com/microsoft/onnxruntime) (MIT) run the voice. sherpa-onnx dropped eSpeak NG, which is GPL-3.0, in 2.0. [SherpaNative.txt](src/androidMain/assets/notices/SherpaNative.txt) lists the libraries inside it. Milton no longer includes Kokoro or Piper voices. See [why this voice](../docs/voice-packs.md).

## Android 0.6

- [jsoup](https://jsoup.org/) 1.18.3 (MIT) reads saved web pages and repairs EPUB chapters that are not valid XML. Added in 0.8.
- [commonmark-java](https://github.com/commonmark/commonmark-java) 0.24.0 (BSD 2-Clause) parses Markdown, with its tables, strikethrough and task list extensions.
- The copy and dictionary icons are from [Lucide](https://lucide.dev/) 0.460.0 (ISC).
- [AndroidX SplashScreen](https://developer.android.com/jetpack/androidx/releases/core) 1.0.1 (Apache 2.0) shows the launch screen on Android 9 and newer. Added in 0.7.
- `checks/fixtures/paper.pdf` was generated for this repository. It contains no real research.

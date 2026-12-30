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
- Clara and Miles are the Piper voices [ljspeech](https://huggingface.co/rhasspy/piper-voices/tree/main/en/en_US/ljspeech/medium) and [norman](https://huggingface.co/rhasspy/piper-voices/tree/main/en/en_US/norman/medium), in the int8 form published by sherpa-onnx. Their model cards list public-domain recordings: the [LJ Speech Dataset](https://keithito.com/LJ-Speech-Dataset/) and [LibriVox](https://librivox.org). Added in 0.8.
- [Kokoro-82M](https://huggingface.co/hexgrad/Kokoro-82M), [sherpa-onnx v1.12.23](https://github.com/k2-fsa/sherpa-onnx/tree/v1.12.23), [speech models](https://github.com/k2-fsa/sherpa-onnx/releases/tag/tts-models), [ONNX Runtime](https://github.com/microsoft/onnxruntime) and [eSpeak NG](https://github.com/espeak-ng/espeak-ng) supply on-device English narration. The app uses speaker IDs 3 and 26. The full table stays intact for native indexing. See prepare-voices.py and the notices directory. Review the speech stack's GPL obligations and compatibility with other libraries before public distribution.

## Android 0.6

- [jsoup](https://jsoup.org/) 1.18.3 (MIT) reads saved web pages and repairs EPUB chapters that are not valid XML. Added in 0.8.
- [commonmark-java](https://github.com/commonmark/commonmark-java) 0.24.0 (BSD 2-Clause) parses Markdown, with its tables, strikethrough and task list extensions.
- The copy and dictionary icons are from [Lucide](https://lucide.dev/) 0.460.0 (ISC).
- [AndroidX SplashScreen](https://developer.android.com/jetpack/androidx/releases/core) 1.0.1 (Apache 2.0) shows the launch screen on Android 9 and newer. Added in 0.7.
- `checks/fixtures/paper.pdf` was generated for this repository. It contains no real research.

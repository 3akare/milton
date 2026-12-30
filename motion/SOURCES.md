# Milton interaction study

## Motion choices

- On press, compress a book by 3%, a row by 2%, and an icon by up to 12%. Return with a damped spring. Cancel the old target on a second touch. No delayed navigation.
- Use one sliding selection pill for Library, Collections and Search. Switches share the response of the pill and briefly stretch as they move.
- Let appearance controls open from the bottom in 300 ms. Close them faster, in 195 ms. Change the palette over 210 ms, with no flash of a white background in dark mode.
- A book expands from its measured cover position over 270 ms. Closing takes 205 ms. A downward drag follows the finger and springs back if released below the dismissal threshold. The shelf remains still until the reader covers it.
- Page changes move a short distance and crossfade. Toolbars animate independently of the text. No bounce on the body, looping decoration, vibration while paging or sound.
- The reading slider glides to the new location in 210 ms after page turns. While dragging it follows the finger directly.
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

# Help build Milton

Thank you for looking. This page is for people who want to change Milton. To use the app, see the [README](README.md).

## Report a problem

[Open an issue](https://github.com/3akare/milton/issues). Say what you did, what you saw, your phone and its Android version. Please don't attach private books or papers. This page is public.

## Build the app

You need JDK 21 and Android SDK platform 35. Set `ANDROID_HOME`, then run:

```sh
cd motion
python3 prepare-voices.py
./gradlew assembleDebug
```

The app is written to `motion/build/outputs/apk/debug/Milton-debug.apk`. You can also open [motion](motion/) in Android Studio. `./gradlew assembleRelease` makes the smaller, unsigned build. Keep signing keys out of the repository.

## Before you send a change

```sh
cd motion
python3 checks/catalog.py
./gradlew previewMotion
```

These test the library and the screens on your computer. They can't tell you how the voice sounds or how smooth the app is on a phone.

## Find your way

| To… | Read |
| --- | --- |
| See what is done and what is next | [Handoff](HANDOFF.md) and [plan](docs/implementation-plan.md) |
| Find the right file to change | [Code map](docs/architecture.md) |
| Build, test, sign and publish | [Build guide](docs/cloud-build.md) |
| Know every control and limit | [App guide](motion/README.md) |
| Work on file types | [Formats](docs/documents.md) |
| Work on the voice | [Voice](docs/voice-packs.md) and [papers](docs/research-paper-listening.md) |
| Write words for the app | [How to write proper copy](reports/How%20to%20write%20proper%20copy.md) |

## Words in the app

- Use short, plain words. A ten-year-old should get them.
- Don't explain a button people can see.
- Say what went wrong, then what to do.
- Warn before something is lost for good.

## Identity

Use only the black Newsreader capital M on white as the launcher icon. The full wordmark in icons/wordmark.svg is reserved for branding. Both use weight 580 and optical size 32. The fonts in fonts/ are from Google Fonts with the included SIL licenses.

### Icon alignment

Use the middle Newsreader M in Milton-comparison.png. Its visible bounds are centered at (54, 54) on the 108 dp canvas. Apply no horizontal or vertical offset. The right-hand version is retained only as a comparison. The launcher preview matches comparison/geometric.svg byte for byte.

### Android assets

The icons/Newsreader folder contains an unmasked 512 px Google Play PNG, an outlined store SVG, a transparent foreground SVG, a mask preview and adaptive resources. The Android project uses the adaptive launcher resources at @mipmap/milton. The v26 XML provides the default layers, and v33 adds monochrome for themed icons. A launcher may change the mask or colors. A separate legacy icon would be needed for API levels below 26.

The M is 50 dp wide on the 108 dp layer. All nontransparent foreground pixels fall within the 33 dp safe radius at five densities. AAPT2 resource compilation and document layout were checked. Physical launcher testing remains open.

## Design studies

[Milton.pdf](Milton.pdf) and the editable [Milton.html](Milton.html) contain the initial research and sources. See [concepts](concepts/) for the visual explorations. The desktop Kotlin target exercises the shared reader UI for development.

## Design skill

The Android skill is included in .agents/skills/mobile-android-design with its MIT license. Source is https://github.com/wshobson/agents/tree/6bd882757248cbe78282d8625b61fec169bf3045/plugins/ui-design/skills/mobile-android-design . Treat code samples as references and consult the linked Android documentation before choosing dependency versions.

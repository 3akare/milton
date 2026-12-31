# Milton

Milton is a local Android reader for PDF, EPUB, TXT, FB2 and comic archives. It uses Kotlin and Compose Multiplatform. The mobile app targets Android 9 or newer.

## Continuing development

Read the [project handoff](HANDOFF.md) for current capabilities, product decisions and the next work. The [code map](docs/architecture.md) covers the storage model and Android integration. The [cloud build guide](docs/cloud-build.md) explains how to reproduce the checks from a clean checkout.

## Android 0.9 test build

The reader supports offline English narration, scanned pages, highlights with notes on the exact words you select, saved passages, Open with, sharing book files and a user-selected import folder. [See the guide](motion/README.md) for controls, storage and limitations.

The [Android implementation plan](docs/implementation-plan.md) tracks the next work and actual review findings. Read the [document coverage and defaults guide](docs/documents.md), [voice guide](docs/voice-packs.md) and [research-paper narration plan](docs/research-paper-listening.md). The APK includes its one voice, which works offline.

## Download

[Download the latest test build](https://github.com/3akare/milton/releases/download/test/Milton.apk), or choose a version from [Releases](https://github.com/3akare/milton/releases). See [CI builds and releases](docs/cloud-build.md#ci-builds-and-releases) for signing and publishing.

## Privacy

This describes version 0.8 and later. Earlier builds could also use the phone's own voice, a separate app with its own rules. Update this statement when [cloud upload](docs/cloud-sync.md) arrives.

> Milton has no account, no ads and no analytics, and it collects nothing. It has no permission to use the internet. Books you add are copied into Milton's private storage on your phone, with your notes, highlights and places. Speech is made on the phone. Its audio is kept in a cache, which you can clear in Settings. A linked folder is only read. Your text leaves Milton only when you ask: sharing notes, saving a backup, looking up a word in another app, or opening a link in your browser. Android's cloud backup is off. When you set up a new phone directly from the old one, Android may copy your library across.

## Licences

Milton reads aloud with a computer voice. Milton's code is [MIT](LICENSE). The voice model is not: Supertonic 2 by Supertone is under BigScience OpenRAIL-M, which restricts some uses. Other bundled parts keep their own terms ([notices](motion/src/androidMain/assets/notices/), [sources](motion/SOURCES.md)).

## Build the app

Open [motion](motion/) in Android Studio. See [the build and reading guide](motion/README.md) for format limits, performance checks and test commands. For a command-line build, set ANDROID_HOME and use JDK 21 with Android SDK platform 35.

```sh
cd motion
python3 prepare-voices.py
./gradlew assembleDebug
```

The debug APK is written to `motion/build/outputs/apk/debug/Milton-debug.apk`. Run `./gradlew assembleRelease` for the optimized unsigned APK. Keep distribution keys outside the repository.

## Design studies

[Milton.pdf](Milton.pdf) and the editable [Milton.html](Milton.html) contain the initial research and sources. See [concepts](concepts/) for the visual explorations. The desktop Kotlin target exercises the shared reader UI for development.

## Identity

Use only the black Newsreader capital M on white as the launcher icon. The full wordmark in icons/wordmark.svg is reserved for branding. Both use weight 580 and optical size 32. The fonts in fonts/ are from Google Fonts with the included SIL licenses.

## Icon alignment

Use the middle Newsreader M in Milton-comparison.png. Its visible bounds are centered at (54, 54) on the 108 dp canvas. Apply no horizontal or vertical offset. The right-hand version is retained only as a comparison. The launcher preview matches comparison/geometric.svg byte for byte.

## Android assets

The icons/Newsreader folder contains an unmasked 512 px Google Play PNG, an outlined store SVG, a transparent foreground SVG, a mask preview and adaptive resources. The Android project uses the adaptive launcher resources at @mipmap/milton. The v26 XML provides the default layers, and v33 adds monochrome for themed icons. A launcher may change the mask or colors. A separate legacy icon would be needed for API levels below 26.

The M is 50 dp wide on the 108 dp layer. All nontransparent foreground pixels fall within the 33 dp safe radius at five densities. AAPT2 resource compilation and document layout were checked. Physical launcher testing remains open.

## Design skill

The Android skill is included in .agents/skills/mobile-android-design with its MIT license. Source is https://github.com/wshobson/agents/tree/6bd882757248cbe78282d8625b61fec169bf3045/plugins/ui-design/skills/mobile-android-design . Treat code samples as references and consult the linked Android documentation before choosing dependency versions.

# Build and verify Milton in a fresh workspace

[Project handoff](../HANDOFF.md) · [Code map](architecture.md) · [Device checklist](../motion/README.md#release-checks)

Use the checkout of [3akare/milton](https://github.com/3akare/milton). These examples use a Linux shell. Start at the repository root. The app builds from `motion/` and all remaining commands run there. No sibling repositories, private build scripts or earlier chat attachments are needed to build from source.

```sh
git status -sb
git log -1 --oneline
cd motion
java -version
python3 --version
curl --version
printf 'Android SDK %s\n' "$ANDROID_HOME"
```

## Toolchain

- JDK 21 with `JAVA_HOME` pointing at the JDK and its `bin` on PATH. The wrapper supplies Gradle 8.11.1. The build pins Kotlin 2.1.21, Compose Multiplatform 1.8.2 and Android Gradle Plugin 8.7.2.
- Set `ANDROID_HOME` to an SDK with platform 35 and build-tools 34.0.0. Install build-tools 35.0.0 as well for the package verifier. Add platform-tools to PATH for adb. Android 9 / API 28 is the minimum. The compile and target SDK are 35.
- Python 3 with its standard library and curl prepare the speech runtime. The catalog check uses Python SQLite. Host previews use Skia and system fonts. Neither test requires a connected phone.
- First builds need access to the Gradle distribution, plugin repositories, Google Maven and Maven Central. Speech preparation also needs GitHub release downloads. Use the wrapper's `--offline` option only after the needed Gradle dependencies are cached. The project sets a 2350 MB Gradle heap. Leave space for the SDK, dependency caches, model archives and build intermediates.

## Quick checks without the voice download

```sh
python3 checks/catalog.py
./gradlew --max-workers=2 previewMotion
```

[The SQL check](../motion/checks/catalog.py) exercises catalog statements against an in-memory database. [The preview](../motion/src/desktopMain/kotlin/milton/Preview.kt) drives a 392 × 844 dp Compose scene with simulated touch input. It writes PNGs under `build/review/`. Look for `BUILD SUCCESSFUL` and the console assertions. The synthetic PDF provides its own text and the fake narrator controls completion. No Android document provider, PDFBox extraction, native speech session or real media playback runs in this test.

Optional fixture variables enable extra EPUB checks. `MILTON_TEST_EPUB` should point to a book with chapter headings and styled text. `MILTON_ART_EPUB` should contain an illustration after the first fifth of the text. Use absolute paths to available local fixtures. Leave the variables unset if unavailable. `MILTON_REEL=1` writes a large sequence of JPEG frames for a controlled 60 fps timeline. Use a separate run without this flag for the full set of assertions. `./gradlew run` opens the desktop test window on a machine with a display.

If Linux Skia fails to pick a working default font, install DejaVu Sans or use an existing TrueType directory. This local workaround worked for the 0.5 preview on Linux with DejaVu installed.

```sh
mkdir -p build
cat > build/preview-fonts.conf <<'FONTCONFIG'
<fontconfig>
  <dir>/usr/share/fonts/truetype/dejavu</dir>
  <cachedir prefix="xdg">fontconfig</cachedir>
  <alias><family>sans-serif</family><prefer><family>DejaVu Sans</family></prefer></alias>
</fontconfig>
FONTCONFIG
export FONTCONFIG_FILE="$PWD/build/preview-fonts.conf"
./gradlew --max-workers=2 previewMotion
```

### Additional review tools

- Run `MILTON_LAYOUT_REVIEW=1 ./gradlew previewMotion` to capture 18 shared UI layouts under `build/layout-review/`. Inspect the results against the [UI review](implementation-plan.md#review-findings-to-reproduce). This mode returns before the normal assertions, so run the standard preview separately.

### The moving picture in the README

`MILTON_DEMO=1` makes the preview play a short scene through simulated touch and write its frames to `build/demo/`. It uses the app’s own screens drawn on a computer. It is not a phone recording, and no voice runs. Android’s font is Roboto, so point `FONTCONFIG_FILE` at a folder that holds it, as above, or the text looks too wide.

```sh
MILTON_DEMO=1 ./gradlew previewMotion -x previewEyes
ffmpeg -framerate 25 -i build/demo/%04d.png -vf "scale=360:-1:flags=lanczos,split[a][b];[a]palettegen=max_colors=160[p];[b][p]paletteuse=dither=bayer:bayer_scale=4:diff_mode=rectangle" -loop 0 ../docs/milton.gif
```

Look at the result before you commit it. The scene stops with an error if a button it taps has moved.

## Build Android

```sh
python3 prepare-voices.py
test -s .voices/sherpa.aar
test -s .voices/assets/voice/vector_estimator.int8.onnx
./gradlew --max-workers=2 assembleDebug
./gradlew --max-workers=2 assembleRelease
```

[prepare-voices.py](../motion/prepare-voices.py) verifies pinned SHA-256 digests for the sherpa-onnx 2.0.4 AAR and the Supertonic 2 int8 archive. It writes the model to `.voices/assets/voice/`, which the APK packages uncompressed. It clears `.voices/assets` first, so run it again after switching branches.

For a prepopulated cache, set `MILTON_VOICE_CACHE` to an existing directory containing the two original downloads named `sherpa-2.0.4.aar` and `supertonic-2.tbz`. On a mismatch, inspect the cached file and upstream release before changing any pins. When deliberately updating the model, follow [the list in the voice guide](voice-packs.md#how-it-is-packaged).

| Output | Use |
| --- | --- |
| `build/outputs/apk/debug/Milton-debug.apk` | Development install, signed with the local Android debug key. |
| `build/outputs/apk/release/Milton-release-unsigned.apk` | R8-optimized unsigned build. Align before signing with an authorized key. |
| `build/outputs/mapping/release/mapping.txt` | Preserve privately with the matching release to retrace crash reports. |

The [R8 rules](../motion/proguard-rules.pro) preserve names needed by speech JNI and suppress a warning for PDFBox's optional JPEG 2000 decoder. Android renders PDF images. If that responsibility changes, revisit the decoder dependency. The [baseline profile](../motion/src/androidMain/baseline-prof.txt) is hand-authored. Verify changes using hardware measurements.

### Parser smoke test

After compiling the Android variant, run [EpubCheck.java](../motion/checks/EpubCheck.java) with JDK 21. This uses the release classes. Substitute `debug` if that is the only compiled variant. The library path is tied to the Kotlin version in Gradle.

```sh
cache="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
stdlib=$(find "$cache/org.jetbrains.kotlin/kotlin-stdlib/2.1.21" -name 'kotlin-stdlib-2.1.21.jar' -print -quit)
test -f "$stdlib"
java -cp "build/tmp/kotlin-classes/release:$stdlib" checks/EpubCheck.java
```

The test constructs fixtures for EPUB metadata, spine order, styles and images, FB2 structure and comic page ordering. Append local EPUB paths to inspect additional books.

### Signed package and upgrade checks

Set `CURRENT_APK` and `PREVIOUS_APK` to the signed APK paths. The previous one is optional when checking a standalone build. Use both for an upgrade claim.

```sh
python3 checks/verify_package.py "$CURRENT_APK" "$PREVIOUS_APK"
```

[verify_package.py](../motion/checks/verify_package.py) checks signature, alignment, package/version, intent filters, permissions, archive integrity, the profile, voice assets and JNI classes across the four expected ABIs. It also fails if the APK passes 160 MB, holds a second voice, compresses the voice or contains eSpeak NG. Update those assertions with the next version bump.

**A new cloud machine normally has a different debug key.** Matching the application ID alone cannot upgrade an earlier APK signed by a different certificate. Do not uninstall a user's existing app to solve a signing conflict. Use a separate test device or emulator, or build both revisions using the same authorized test key. Never commit keys, passwords or user books.

On a disposable device with matching signatures, use `adb install -r "$CURRENT_APK"`. Follow the [device checklist](../motion/README.md#release-checks). Measure cold and warm runs with [frames.py](../motion/checks/frames.py) and the [performance procedure](../motion/README.md#device-performance-checks). Record device, Android version, refresh rate, document characteristics and p95 frame duration. Exercise TalkBack, larger type, battery saver, low memory and repeated app switching.

## CI builds and releases

### Before you push

The owner gets an email for each failed or cancelled run. Run the [quick checks](#quick-checks-without-the-voice-download) locally, and for app changes run [device.py](../motion/checks/device.py) on a local emulator (it needs `adb root`; without hardware acceleration it is slow, and speech steps may not finish). Then push one finished batch. Do not push experiments or half-done work, and do not cancel runs to tidy up. Wait for a run to finish before pushing again.

### When it runs

[The Android workflow](../.github/workflows/android.yml) runs on a push to `main` or `claude/**` that changes something under `motion/` other than Markdown. Documentation, licence and workflow changes start nothing on their own. It also runs on pull requests and by hand. A newer push does not cancel a running build, but GitHub does cancel one that is still waiting for its turn, which is another reason not to stack pushes.

### What it does

| Job | Work |
| --- | --- |
| `checks` | Catalog SQL and the shared UI checks. |
| `apk` | Builds the optimized APK, including vital lint, signs it with [sign.sh](../motion/sign.sh) and runs the package checks. |
| `device` | After `apk`, runs [device.py](../motion/checks/device.py) on an accelerated Android 11 emulator: an update over v0.7, import, page turns, listening, theme, document types, backup and the launcher shortcut. Results are annotations on the run, with screenshots in the `device-review` artifact. |
| `release` | After the three jobs above pass, replaces the rolling `test` release. Not run for pull requests. |

Android's own file picker sometimes ignores the script's touches. The restore step then raises a **Not checked** warning and the job can still pass. A green run is evidence of a restore only if it has the note “Backup, uninstall and restore brought back all four books.”

A green run is emulator evidence. It says nothing about behavior on a phone.

**Download a build.** [Milton.apk in the test release](https://github.com/3akare/milton/releases/download/test/Milton.apk) is from the last run whose release job succeeded. Check the commit in the release notes. Numbered versions stay on the [Releases page](https://github.com/3akare/milton/releases). Both are public.

**Signing.** Add these under repository Settings → Secrets and variables → Actions. Keep an offline copy of the key: GitHub secrets cannot be read back. If it is lost, no installed copy can be updated, and everyone has to back up, uninstall and reinstall. The certificate expires in February 2057. The secrets are set. Builds from run 52799979816 on carry certificate SHA-256 `5ee5efc911fc1f7b06fe7cbd17bd286f942dd2999468ff93e78b66990c8dfbc7`.

| Secret | Value |
| --- | --- |
| `MILTON_KEYSTORE_BASE64` | The keystore file, base64 encoded on one line |
| `MILTON_KEYSTORE_PASSWORD` | Its password. The key entry must use the same one. |
| `MILTON_KEY_ALIAS` | Optional. Defaults to `milton`. An Android debug keystore uses `androiddebugkey`. |

Without the secrets, for example on a pull request from a fork, the APK name ends in `-temporary-key`. Such a build cannot update any other Milton install. Its release notes say so.

**Publish a version.**

1. Raise `versionCode` and `versionName` in `motion/build.gradle.kts` and the matching values in `motion/checks/verify_package.py`.
2. Put `[release]` in the commit message of a push that includes an app change. Without one, start the workflow by hand with the release box ticked. It publishes `v<version>` as a prerelease. Only the message of the last commit in a push is read. A version that already exists fails the run, so never reuse the tag. Manual runs appear only once the workflow is on `main`, which it is not yet.
3. Resolve the rights review listed below before calling a version stable.

### Upgrades

- v0.5 was signed with a temporary key (certificate `bcd42cca…`), so nothing can update it. Install a newer version fresh. v0.5 has no backup, so its library and notes cannot be moved.
- v0.7 and later use the permanent key (`5ee5efc9…`) and can update in place. The catalog database is version 1 in every release so far. Preference keys carry over, and the single linked folder (`tree`) becomes a list (`trees`).
- Android will not install an older version over a newer one. Going back means backing up, uninstalling, installing the old version and restoring. Restore exists from 0.8, so going back to 0.7 loses the library.
- Uninstalling deletes Milton's books, notes, highlights and places. The original files stay. Folders have to be linked again after a restore.

### Release checklist

1. Raise `versionCode` and `versionName` in `build.gradle.kts` and `verify_package.py`.
2. Run `catalog.py`, `previewMotion`, `assembleRelease` and `lintRelease`.
3. Sign with the permanent key, then run `verify_package.py` and `release.py`. `release.py` is on `wt-release` and not merged yet.
4. Update over v0.7 on a phone and check that books, notes and the place survive.
5. Keep `mapping.txt` with the APK. Crash reports cannot be read without it.
6. Publish the APK with its SHA-256 and the voice licence notice.

### Stores

From the release agent, 30 December 2026. Store rules were not checked against the stores' own pages.

- **GitHub:** ready, once the checklist passes.
- **Google Play:** a developer account with identity check, an app bundle instead of an APK, a privacy policy URL, the data safety form, a foreground service declaration for media playback, a content rating, and whatever target API level Play then requires (Milton targets 35). The ID `app.readmilton.study` is permanent once published there.
- **F-Droid:** builds from source, so sherpa-onnx and ONNX Runtime would have to be built too. Junrar would have to go, as its UnRAR terms are not accepted there. The voice model's licence may be flagged as non-free.

## Verification record for 0.9

[v0.9](https://github.com/3akare/milton/releases/tag/v0.9) was built from 5a938ef by [run 52872240899](https://github.com/3akare/milton/actions/runs/52872240899). All eight jobs passed. The published APK was downloaded again and passed the package checks. SHA-256 `2005e4fba1ff6c4001b3910fab5eabdba9a72894422b870211c96c0f3642b86d`.

| Evidence | Result and scope |
| --- | --- |
| Update, Android 11 emulator | An update from v0.8 kept the book and its page, and speech started. |
| Reading | 6 of 6 quick swipes. Markdown, Word, web, RTF, OpenDocument and FB2 files opened. A word on a scanned page was found within 10.5 s. |
| Listening | First sound after 2.0 s including one-time setup, and 2.0 s on the second listen. With the screen off, 12 recordings started in 90 s. Headset and notification pause worked. Paused in the background: 0.0% of a core, no wake lock. |
| Library | Search and collections worked. 8 books were backed up, and a restore after an uninstall brought them back. The widget and shortcut are registered. |
| 5,000 books | Usable shelf in 3.8 to 5.2 s, 47 MB. |
| 600-page PDF | 360 MB, then 386 MB after 40 more pages. In the background: 0.0% of a core and no wake lock. |
| Damaged and odd PDFs | 13 tried: 9 opened, the rest were refused, nothing was left behind. |
| Frame times | Median 99 ms for a page turn and 129 ms for shelf scrolling. The emulator draws in software, so this says nothing about a phone. |
| Phones without a file chooser | Tested on a local stripped Android 11 emulator: adding, linking, backing up and restoring no longer crash. |
| Not verified | Any physical phone, real cloud folders, Bluetooth hardware, calls during speech, TalkBack, and Android 12 and newer. |

Android can list a row just past the edge of the screen with an empty box. `device.py` once tapped such a row at the corner of the screen. Its `reach` now scrolls until the box is real.

## Verification record for 0.8

| Evidence | Result and scope |
| --- | --- |
| Host checks | `previewMotion` passes, last in CI on 87f094b and 4718a86. It covers a backup round trip, a merge into a used library, five kinds of bad file, the page-end sleep timer, note export, Word, web, EPUB links and notes, right-to-left turns, and RAR5 and solid comics built in the test. The harness now runs the interface on one thread. A timer on another thread could hang it, which happened once in CI. The minute timers and folder linking are compiled but not exercised. |
| Layout review | Listening inspected at 320, 392 and 844 dp up to font scale 2.0 with the timer on. |
| Android 11 emulator in CI | No 0.8 commit has passed the device job. On 2f0bff4, 9d5562d and 87f094b it failed at restore: the restore message never appeared. On e230f89 it failed because pause in the notification did nothing. Later runs were cancelled. |
| Passed on 87f094b before that failure | An update from v0.7 kept the book and page. 6 of 6 quick swipes. First sound after 17.3 s with one-time setup, 2.1 s on the second listen. 10 sentences started in 40 s with the screen off, and headset and notification pause worked. Markdown, a live theme change, a Word file and a web page opened. |
| Test release | The release job did not yet wait for the device job, so the rolling test release was published from 87f094b. |
| Not verified | Restore on Android and any physical phone. |

## Verification record for 0.7

| Evidence | Result and scope |
| --- | --- |
| Host checks | `previewMotion` passes, with the arrows, swipe and slider each turning a page. The transcript, seek, voice, speed and page-advance checks now run against `Talk`. |
| Android 11 emulator in CI, accelerated | CI run on abe7159: 6 of 6 quick swipes and both arrows turned a page. First sound after 16.7 s including one-time setup, 2.1 s on the second listen. With the screen off, 10 sentences started in 40 s, the service stayed in the foreground, and headset pause and next worked. A later run (f23fd6f) started 13. The player in the notification shade showed the book, page, previous, pause and next. |
| Android 11 emulator, local | Splash recorded in dark mode: centered M, then the owner's shelf. |
| Not verified | Calls interrupting speech, battery use, Bluetooth hardware, lock-screen appearance, Android 12 and newer, and any physical phone. |

`adb shell input keyevent KEYCODE_MEDIA_PAUSE` is not a headset. It goes to the focused window, and with a dark screen there is none, so Android reports the app as not responding and ends it. Use `cmd media_session dispatch pause`, as `device.py` does.

## Verification record for 0.6

| Evidence | Result and scope |
| --- | --- |
| Host checks | `previewMotion` and `catalog.py` pass. New coverage: page order and spoken text, pinch, tiles, pan, column fit, PDF selection and search, three swipes in under half a second, Markdown, encodings, and the amount of text sent ahead to the voice. |
| Layout review | 18 captures inspected at 320, 392 and 844 dp, up to font scale 2.0. |
| Android 11 emulator, no acceleration | Import through Open with, two-column rendering, swipes, system dark theme, Settings and the voice setup progress worked. Too slow to finish synthesis. |
| Android 11 emulator in CI, accelerated | Import from another app, 6 of 6 quick swipes, first sound after 16.6 s including one-time setup, 7 sentences saved 45 s later, second listen after 2.2 s, Markdown, and a live theme change all passed on commit c9f8780. |
| Android 14 emulator in CI | The app started in 2.2 s, then the emulator program itself crashed. Nothing further was tested. |
| Speech speed | Kokoro took about 0.7 s per second of speech on a busy 4-core server. A phone may be slower than playback. |

The [device check](../motion/checks/device.py) runs in CI after every build. To run it yourself: `python3 checks/device.py Milton.apk shots` from `motion/`, with a rootable emulator connected. Its timings are readable in the job log.

**Still unverified** — any physical phone, audible speech quality on Android, frame pacing, upgrading from 0.5, folder grants after reboot, TalkBack and large libraries.

## Verification record for 0.5

The following results apply to application revision `811eb31`. Later documentation commits do not change that code.

| Evidence | Result and scope |
| --- | --- |
| Android build | Optimized `assembleRelease -x lintVitalRelease` succeeded. The original build skipped vital release lint. Run the normal release task and lint before production sign-off. |
| Original test APK | `Milton-0.5-test.apk`, approximately 160 MiB. Package `app.readmilton.study`, v3 signature verified, same signer as `Milton-0.4-test.apk`. No Internet or broad storage permission. Packaged voice data expands to 160,453,833 bytes on first use. |
| APK SHA-256 | `1a0d1a9bc1e0569997a47847cc6a9f7b279866f4bb4cfb788eeff60f4b7a92a0`. Identifies the original signed file only. A local rebuild may differ. |
| Host checks | The SQL, parser and signed-package checks passed again during handoff. The parser was also exercised on Alice's Adventures in Wonderland, Pride and Prejudice and an illustrated Alice edition during development. |
| UI checks | Gradle `previewMotion` passed with both EPUB fixture variables set. The run covered pagination continuity at three sizes, cache behavior, tab changes, short and long sheet pulls, swipes, interrupted transitions, zoom, pins, seek, rate, voice switching, synthetic PDF page changes and empty-page handling. |
| Speech and video | The two listening samples were synthesized on Linux with the pinned model. The 29.6-second motion preview was rendered offscreen. Neither confirms performance on an Android phone. |

The original delivery also included a project source ZIP, a Git bundle containing the design history, a preview PNG, an MP4 and MP3 samples. They were separate chat downloads. The Git repository contains the source, checks, references and asset preparation script. Use the repository for the newest documentation.

**Still unverified on Android** — live content-provider behavior, grant persistence after reboot, upgrade data retention, real PDF extraction quality, native speech latency, audio focus, actual dropped frames, accessibility and large-library stability. Before public distribution, review [third-party notices](../motion/src/androidMain/assets/notices/) and [dependency sources](../motion/SOURCES.md), including eSpeak NG GPL obligations, Junrar restrictions, sample rights and model redistribution.

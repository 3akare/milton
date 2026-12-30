# Optional offline voices

[Delivery tracker](implementation-plan.md#delivery-tracker) · [Current listening path](architecture.md#listening-pipeline) · [Reading order](research-paper-listening.md)

**Shipped in 0.8.** The APK holds two quick voices, Clara and Miles (Piper medium int8, trained on public-domain recordings). It went from 168 MB to 69 MB. Heart and George are `Milton-voices-1.zip`, published once under the `voices-1` release. The reader downloads it in a browser and adds it through Android's picker, so Milton still has no Internet permission. `Voice.add` checks a hash of the contents, unpacks to a side folder and then moves it into `kokoro-986f8279`. That is the folder 0.5 to 0.7 used, so those installs keep both voices with nothing to download.

| Voice, 2 threads, 4-core server | Work per second of speech | First sentence |
| --- | ---: | ---: |
| Heart (Kokoro int8) | 0.73 s | 1.5 s |
| Clara | 0.16 s | 0.4 s |
| Miles | 0.17 s | 0.3 s |

Whisper tiny.en transcribed three test sentences from each voice with small slips on numbers. Leaving out the pronunciation data for other languages gives identical samples and saves 17 MB. Nobody has judged the sound on a phone yet. The notes below are the earlier design.

**Earlier decision for the Android builds.** Keep the reader small. Install speech data only when the reader chooses a voice. Reuse a compatible installed model through normal app upgrades, including test builds. This is a design and host experiment. The 0.5 test APK still bundles the data.

## What the measurements say

The original 0.5 APK was 167,355,884 bytes. The numbers here use binary MiB. Estimates subtract compressed ZIP entries from that signed file. Signing, alignment, native packaging and future code will change actual sizes.

| Item | Size | Evidence |
| --- | ---: | --- |
| Original universal 0.5 APK | 159.60 MiB | Measured |
| Embedded speech archive in that APK | 120.35 MiB | Measured compressed entry |
| Universal APK without that entry | 39.26 MiB | Estimate, still includes all four CPU architectures |
| ARM64 APK without speech data or other architectures | 16.64 MiB | Estimate for an architecture-specific test APK |
| Shared model, tokens and phoneme data | About 95.54 MiB | Sum of compressed entries, excludes the speaker table |
| A single speaker style | 510 KiB raw, about 470 KiB compressed | One of 54 styles in the current table |
| Current extracted assets | 153.02 MiB | 160,453,833 bytes in the original archive |

A first voice could therefore need about **96 MiB** of transfer. A second voice could cost about **half a MiB** if individual style loading passes validation. If the runtime needs the complete table, prefer one shared download of around 120 MiB and unlock both voices. Do not make users fetch the base twice. Measure transfer, temporary storage and installed storage separately.

Keep signed native libraries and executable code in the APK. Use an ARM64 APK for compatible direct installs, a universal fallback for other devices, and evaluate [Android App Bundles](https://developer.android.com/guide/app-bundle) for store delivery. Never send an ARM64-only build to an unsupported device.

## Reader experience

1. Opening a book, searching and reading never start a voice download. A tap on headphones first checks local availability. When ready, enter listening immediately, even in airplane mode.
2. If missing, open one compact sheet with Heart and George, a short local sample, language, exact remaining download size and required free space. Show **Download & listen** and **Not now**. Explain once that the voices work offline afterward. Do not prompt at startup.
3. Keep the book usable during transfer. Offer progress, pause, resume, cancel and retry. Respect metered connections and Wi-Fi-only preference. A late completion may autoplay only if the user requested playback and still has that book, passage and foreground session active.
4. Put installed voices under **Settings → Reading → Voices**, with individual sizes, shared storage shown once and a clear removal action. Keep the active voice while another installs. Removing a voice never deletes reading data. Confirm removal of shared data separately after the last dependent voice is removed.
5. Offline with no installed pack, offer **Import voice pack** from the Android picker and keep the reader usable. If a user wants to reuse packs after uninstalling, let them retain a separately downloaded archive in Files.

## Compatibility and upgrades

- [Voice.open](../motion/src/androidMain/kotlin/milton/Voice.kt) already extracts to `noBackupFilesDir/kokoro-986f8279/` on first use. The `complete` marker prevents repeat extraction. The waste today is shipping the archive in every APK. A person who never used listening may have no extracted files.
- Preserve `app.readmilton.study`, a compatible signing identity and increasing Android version codes. An ordinary in-place upgrade retains private files. Uninstall, Clear storage, a new application ID or a different user profile can remove or isolate them. A new cloud agent's debug key usually cannot update an older tester's APK. Arrange protected signing continuity before publishing test updates. Never solve a mismatch by asking a reader to uninstall without protecting their library.
- Separate app versions from pack versions. Record model family, data format version, runtime compatibility range, installed speaker IDs, file sizes, hashes and verified state. Use the actual legacy file layout to adopt a complete 0.5 install offline. Check a marker and cheap metadata on the fast path. Verify the manifest and contents once on adoption, install, repair or unexpected file change, off the UI thread. A directory name alone is insufficient.
- If an intact compatible pack exists, make **zero network requests** for playback. A compatible app update must leave the pack and chosen voice alone. If a newer pack is optional, allow deferral. If incompatible, offer an explicit update or another installed voice. Avoid infinite retries. Keep the previous working pack until the replacement has loaded successfully.
- On a device with a partial or corrupt pack, identify what is missing and repair only those components. Keep the library usable. Keep the user's current listening position. Validate assumptions with an actual 0.5 install both before and after first narration.

## Delivery and playback design

1. Split [prepare-voices.py](../motion/prepare-voices.py) into runtime preparation and a separate reproducible pack build. Change [Gradle packaging](../motion/build.gradle.kts) and [APK verification](../motion/checks/verify_package.py) together. The small build must exclude the embedded model, retain the JNI classes and package appropriate native libraries. Preserve notices and review distribution rights before hosting.
2. For direct download, use versioned HTTPS data files with a trusted manifest, allowed filenames, expected byte limits and pinned SHA-256 values. Verify before loading. Extract only regular files within a private staging directory. Reject path traversal, unexpected archives, oversized expansion and incompatible formats. Publish atomically. Support resuming a partial transfer only if the remote object still matches. Test cancellation, concurrent taps, process death, low disk and interrupted upgrades.
3. The current APK has no Internet permission and the verifier enforces this. A downloader implemented in Milton would require changing that contract. Document network use and update permission tests explicitly. Limit requests to user-approved public voice assets. Never transmit books, excerpts, identifiers or annotations. A browser download plus verified picker import can preserve the zero-network-permission build. No download host has been selected or published.
4. Prefer one persistent local pack manager shared by listening and settings. Keep models out of cache directories. Download only data. On the audio path use the same local files, serial worker, stale-callback checks and look-ahead buffer as 0.5. Never check a server or unpack files between sentences. Prepare a new session before retiring an active one. Avoid swapping a table underneath native inference.
5. Packaging should not change steady-state synthesis speed when the engine and files match. Cold model initialization, CPU, thermal throttling and cue length still matter. The current player increases playback speed without increasing synthesis throughput. At 2×, a 4-second clip lasts 2 seconds. For sustained playback, generating its successor of equal length must average less than 2 seconds including overhead. A buffer smooths short variations but cannot fix sustained underproduction. Measure before tuning the queue, splitting cues or choosing another engine.

## Individual voice experiment

Run [checks/voice_pack.py](../motion/checks/voice_pack.py) from `motion/` after preparing the trusted 0.5 assets. Supply the matching [sherpa-onnx v1.12.23](https://github.com/k2-fsa/sherpa-onnx/releases/tag/v1.12.23) host executable. The check writes temporary files only under the ignored `.voices/` directory.

```sh
python3 checks/voice_pack.py "$SHERPA_TTS_BINARY"
```

On Linux x86-64 with two inference threads, each voice synthesized “The median fell by twelve percent.” twice with the full table and once with only its own style populated. The candidate keeps the original table length and speaker indices 3 and 26. All other slots are zero-filled. Never expose a missing slot to the reader. Storage and runtime memory savings from sparse files are unproven.

| Voice | Frames at 24 kHz, full / repeat / single | Full vs repeat envelope similarity | Full vs single |
| --- | --- | ---: | ---: |
| Heart | 46,315 / 46,315 / 46,315 | 0.999890 | 0.999906 |
| George | 56,576 / 56,558 / 56,549 | 0.999607 | 0.999002 |

The first byte-for-byte test failed. Repeating the complete table also produced different samples. The follow-up compares cosine similarity of 20 ms RMS amplitude envelopes. It shows very similar timing and energy for one sentence. It cannot establish voice identity, pronunciation, perceptual quality or Android latency. Repeat with diverse passages, both voices, multiple devices and human listening. Validate the exact Android runtime before relying on single-style distribution.

## Exit checks

- Clean install opens a book without a network request. First opt-in installs one voice. Adding the second transfers no shared model bytes. Canceling halfway or failing verification leaves the first usable.
- Upgrade an already-speaking 0.5 device in airplane mode. Both voices, pins, speed, resume and the local book remain available. Repeat with a never-used 0.5 install and a clean install. A further compatible app update downloads zero voice bytes.
- Confirm no unwanted playback if the reader leaves during a transfer. Test a corrupt component, a different signer, insufficient space, reinstall with a saved archive and explicit pack removal.
- Compare the same documents with the bundled and separately installed model. Record actual APK and pack sizes, cold/warm first audio, seek-to-audio, between-cue delays, interruptions and sustained playback at 1×, 1.5× and 2×. Separate host results from Android evidence in the delivery tracker.

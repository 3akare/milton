# The voice

[Delivery tracker](implementation-plan.md#delivery-tracker) · [Listening pipeline](architecture.md#listening-pipeline) · [Reading order](research-paper-listening.md)

Milton has one voice, a calm male speaker from **Supertonic 2** (speaker 6, int8, 5 steps). It is inside the APK, works offline and needs no setup. There is no voice list, no phone voice and no file to add. The owner asked for exactly one voice that keeps up with playback.

Nobody has heard it on a phone yet. The numbers below come from servers. They show which voice is lighter. They do not show that a given phone keeps up.


**In 0.9 the same voice is rearranged** by [voice_fast.py](../motion/voice_fast.py) when the app is built. The upstream int8 files do much of their work in plain numbers. The rearranged ones do it in whole numbers, which phone chips handle faster, and are 19 MB smaller. Seconds of work for each second of speech, on an ARM Neoverse N2 server, not a phone:

| Threads, 5 steps | As published | Rearranged |
| --- | --- | --- |
| 1 | 0.186 | 0.099 |
| 2 | 0.100 | 0.056 |
| 4 | 0.060 | 0.037 |

With the instructions of an older phone chip, one thread went from 0.177 to 0.105. Transcribed by Whisper, the errors stayed within its noise: 8 of 522 words as published, 5 rearranged. The last layer of the vocoder stays in plain numbers. In whole numbers it turned speech into noise.

## Speed

Seconds of work per second of speech on an ARM server (Neoverse-N2, sherpa-onnx 1.13.2). Lower is better, and above 1 cannot keep up. The second row of each pair hides the i8mm, dot-product and SVE instructions, which many slower phones lack.

| Voice | 1 thread | 2 threads | 4 threads |
| --- | ---: | ---: | ---: |
| Supertonic 2, 5 steps (chosen) | 0.181 | 0.098 | 0.059 |
| … without newer instructions | 0.223 | 0.119 | 0.068 |
| Piper Norman, fp32 | 0.163 | 0.086 | 0.049 |
| … without newer instructions | 0.157 | 0.082 | 0.046 |
| Kokoro (Heart and George, up to 0.7) | 0.834 | 0.638 | 0.532 |
| … without newer instructions | 3.077 | 1.744 | 1.096 |

Without those instructions Kokoro falls behind speech even on this server. That may explain why the owner waited 3 to 5 minutes for each sentence. Supertonic 2 did about 16 times less work in that test. Milton ships sherpa-onnx 2.0.4. An earlier run of 2.0.4 gave 0.067 at 4 threads with every instruction available.

## Clarity and memory

Whisper tiny.en transcribed test sentences on an x86 server. It mishears some words itself and writes numbers as digits, so use the counts only to compare voices. All voices read the same 12 sentences, once for Supertonic and twice for Piper.

| Voice | Words misheard | Words a minute | Peak memory of the test |
| --- | ---: | ---: | ---: |
| Supertonic 2, speaker 6 | 5 of 175 | 140 | 253 MB |
| Piper John | 28 of 350 | 168 | 303 MB |
| Piper Norman | 45 of 350 | 195 | Not measured |
| Kokoro George | Not measured | Not measured | 415 MB |

Speakers 5, 6 and 7 tied among the male voices. Speaker 6 is low and had the clearest acronyms in a second set. The loudest of 60 book sentences peaked at 0.69, so Milton raises the volume by 1.4, which stays below clipping. The model has no pronunciation dictionary. Symbols, currency, “Fig.” and very short sentences are its weak points, so text should become plain words first.

## Why not the others

- **Kokoro (Heart, George):** too slow, as above.
- **Supertonic 3:** 0.247 at 4 threads and 5 steps. At 3 steps its samples went past full volume.
- **Piper Norman and John:** slightly faster and public domain, but misheard more often. They need eSpeak NG, which is GPL-3.0. They are the fallback if Supertonic is too slow on real phones.
- **Piper’s northern English male, Alba and most other English Piper voices:** trained on top of Piper’s Lessac voice. Its recordings were released for research only.
- **Piper’s Alan:** its source says all rights reserved. **Ryan** and **HFC male:** non-commercial. **Bryce:** built on a voice whose source is not stated.

## Licence

The weights are under the BigScience Open RAIL-M License. It permits redistribution if the licence and its use restrictions go with the voice. The APK carries both in `assets/notices`. [Sources](../motion/SOURCES.md) has the links and one open check.

## How it is packaged

[prepare-voices.py](../motion/prepare-voices.py) downloads the pinned model and runtime and checks their hashes. The model is stored uncompressed, and Milton reads it straight from the APK. The first run after an update deletes what older versions unpacked: `kokoro-986f8279`, `quick-1` and speech saved in another voice. A saved `voice` preference is ignored.

To change the voice, update prepare-voices.py, `Voice.open`, `Speaker`, `Gain` and `ClipKey` in Voice.kt, verify_package.py, the notices and this page together.

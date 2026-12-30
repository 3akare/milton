# The voice decision

[Delivery tracker](implementation-plan.md#delivery-tracker) · [Current listening path](architecture.md#listening-pipeline) · [Reading order](research-paper-listening.md)

**Decided, not merged.** Milton ships one bundled voice, with no voice list, phone voice or optional voice file. The choice is **Supertonic 2**, speaker 6, int8, 5 steps (the `supertonic-tts-int8-2026-03-06` package; earlier notes called it v1). It is committed on `wt-voice` as `f334260`, where this page is rewritten; take that version at the merge. The integration branch still holds a stopgap with two Piper voices, Clara (LJSpeech) and Miles (Norman), and an optional Heart and George file that was never published.

The [owner's requirements](../HANDOFF.md#what-the-owner-asked-for): keep up with playback on a slow phone, sound as good as possible, read like a person, carry full credit and licence.

## Candidates

| Voice | Outcome |
| --- | --- |
| Kokoro (Heart, George; in 0.5 to 0.7) | Too slow. The owner waited 3–5 minutes per sentence. |
| Piper Alan | Cannot ship. Marked all rights reserved. |
| Piper northern_english_male and most English Piper voices | Set aside. They descend from Lessac, whose data is for research only. This rests on the voice agent's reading of a search summary; the full licence has not been read. |
| Piper Norman and John | Public domain according to their model cards. |
| Supertonic 3 | Too slow. |
| **Supertonic 2** | Chosen. Weights under BigScience Open RAIL-M, which is not an open-source licence. |

## Still to check

1. **Licence.** Open RAIL-M allows redistribution if the licence and its use restrictions go with the voice, and those restrictions bind users. Tell the owner before shipping. The bundled text is ScanCode's standard copy and has not been compared with Supertone's.
2. **Sound.** The owner listens on their phone.
3. **Speed.** Measure on a physical phone. No phone has been measured.

## Measurements

GitHub Neoverse-N2 server, not a phone. Real-time factor, meaning seconds of work per second of speech, at 1 / 2 / 4 threads. sherpa-onnx 1.13.2.

| Voice | All processor instructions | i8mm, dot-product and SVE hidden |
| --- | --- | --- |
| Piper Norman | 0.163 / 0.086 / 0.049 | 0.157 / 0.082 / 0.046 |
| Supertonic 2, 3 steps | 0.134 / 0.072 / 0.044 | 0.177 / 0.093 / 0.054 |
| Supertonic 2, 5 steps | 0.181 / 0.098 / 0.059 | 0.223 / 0.119 / 0.068 |
| Kokoro int8 | 0.834 / 0.638 / 0.532 | 3.077 / 1.744 / 1.096 |

The second column imitates older phone chips. Kokoro becomes slower than playback there, even on a server core.

An earlier run on the same kind of server, with a different sherpa-onnx build, put Supertonic 3 at 0.247 and Supertonic 2 at 0.067 (4 threads, 5 steps).

**Method.** An `LD_PRELOAD` library masked `getauxval` so the runtime could not see those instructions. The job ran from a temporary workflow in commit [d25b98b](https://github.com/3akare/milton/commit/d25b98b), since deleted. sherpa-onnx 2.0.4 could not run Piper voices because it had no eSpeak frontend.

## Keeping an update safe

- Keep `app.readmilton.study`, the signing key and increasing version codes, so an update keeps the library.
- Installs of 0.5 to 0.7 hold unpacked voice data in `noBackupFilesDir/kokoro-986f8279/`. Check that an update to the new voice speaks and leaves books, places and pins alone.
- Speech saved by an earlier voice must never play as the new one.

Earlier designs for optional voice downloads are in [this file's history](https://github.com/3akare/milton/commits/claude/pensive-faraday-812wfc/docs/voice-packs.md).

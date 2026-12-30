# Prompt for the next agent

Copy everything below the line into the new agent.

---

You are taking over **Milton**, an Android app for reading books and PDFs. Its main job is reading PDFs aloud through an earpiece. I own it. I am not an Android developer.

**Repository:** https://github.com/3akare/milton
**Branch:** `claude/pensive-faraday-812wfc`. Start there, not on `main`, which is far behind. If your tools give you another branch, create it from this one and tell me its name.
**Latest release:** https://github.com/3akare/milton/releases/tag/v0.8

## Your job

Build **v0.9** from `docs/v0.9-plan.md`. It comes from my own use of v0.8 on my phone. In order of importance:

1. **The voice must read with meaning.** It sounds like separate bits. A sentence that flows into the next, or that the page splits over two lines, must be spoken as one thought.
2. **The voice must start at once and never stop between sentences.** On my phone it takes long to start, reads a few sentences, then keeps stopping. Do not tell me my phone is slow. Solve it.
3. **Take the clutter off the screen,** as the plan describes: the player, Collections, search and the PDF tools.

## Read these first, in this order

1. `AGENTS.md`: the project rules. Follow them.
2. `HANDOFF.md`: what I have asked for, in my words, and the mistakes not to repeat. The note at the top says which older parts are out of date.
3. `docs/v0.9-plan.md`: the plan, the causes found and the last agent’s opinions.
4. `docs/implementation-plan.md`: the tracker. Update the row for whatever you are working on.
5. `docs/architecture.md`, `docs/voice-packs.md` and `docs/cloud-build.md` when you need them.

Then tell me in a few plain sentences what you understood and how you will start. If you think the plan is wrong somewhere, say so and give your reason. After that, build. Do not wait for me to approve small choices.

## Where things are

The app is in `motion/`. It is Kotlin with Compose Multiplatform. Paths below are under `motion/src/`.

| Part | File |
| --- | --- |
| Making and playing speech | `androidMain/kotlin/milton/Voice.kt` |
| The player screen and what is spoken next | `commonMain/kotlin/milton/Listening.kt` |
| Cutting text into pieces, numbers, dates, short forms | `commonMain/kotlin/milton/Spoken.kt` (`cues()`, `Longest`) |
| Reading order and text of a PDF page | `commonMain/kotlin/milton/PageText.kt` |
| Play button that turns into a spinner | `commonMain/kotlin/milton/PlayButton.kt` |
| Library, Collections, Search | `commonMain/kotlin/milton/Library.kt` |
| Pop-ups | `commonMain/kotlin/milton/Sheets.kt` |
| Reader and its bottom bar | `commonMain/kotlin/milton/Reader.kt` |
| Saved state, history, collections | `commonMain/kotlin/milton/Model.kt` |
| Shared checks | `desktopMain/kotlin/milton/*Checks.kt` and `Preview.kt` |
| The Android test | `motion/checks/device.py` |

The voice is Supertonic 2, speaker 6, run by sherpa-onnx 2.0.4. I like this voice. **Do not change it** without asking me.

## What we already know about the voice

- Text is cut at 128 characters and each piece is spoken with no knowledge of the next. That is the main cause of the choppy reading.
- A blank line in a PDF ends a sentence even in the middle of one.
- The first sentence is split again at a comma so sound can start sooner.
- Each piece is a separate audio file and is played by a new player, which can add gaps.
- The voice leaves memory two minutes after its last request while nothing plays.
- Only about one minute is made before Play, and about three minutes ahead.
- Made speech is saved and reused. Keep that.
- My phone has never been measured. The estimate is 1.3 to 2 seconds of work for each second of speech. **Get the real number first:** put it in a test build where I can read it out to you, and remove it before release.
- Milton cannot go online. My documents must not be sent anywhere to be read aloud.

## The voice work, step by step

1. Write failing checks first: sentences split over lines, blank lines, columns and pages. Include “The ball” / “is in the bag”.
2. Give the voice whole passages of up to about 300 characters, never cut inside a sentence unless the sentence is longer. Join what the page broke. Leave headings, lists and table cells alone.
3. Keep the sentences on the screen as they are, with a tap to start from any of them.
4. Remove the gaps between files. Pause naturally after sentences and paragraphs.
5. Make two recordings of the same page, v0.8 and yours, and send me both. I decide which is better.
6. Keep the voice loaded while a book is open. Prepare the whole document from where I am, starting when it opens. Pause for battery saver, low battery and heat. If I jump somewhere, work on that place first.
7. Try three steps, then two. Then test the plain-number form of the model on an ARM machine through GitHub. Keep only what measures faster and sounds as good.
8. Only if I still hear broken reading, test a small LLM. It may choose where to join and pause. It may never change a word of the author’s.

## The screens

- **Player dock:** moon, previous, play, next, speed. Nothing above it. Tapping the moon opens “Stop reading after” with its choices. The button that returns to the current sentence appears only when I have scrolled away.
- **Collections:** every row opens the same kind of pop-up, with no arrows. Keep Favorites, Highlights & notes and my own collections. Drop Reading history, In progress and My imports, but keep the stored history. I must be able to **delete a collection** and to **remove a book from a collection** from its ⋯ menu. Deleting a collection never deletes books.
- **Search:** remove the tab. Put search at the top with + and settings. Tapping it turns the “More books” line into a search field that filters in place.
- **PDF:** remove the zoom buttons. Use Aa for Appearance, as in other books.
- **Arrows** appear only where a page opens. Never on something that opens a pop-up.

Design it the way Apple would: calm, few controls, everything obvious, motion that follows the finger. Before you add any button, ask whether I would miss it.

## How to work

- **Save my usage.** Work alone. Do not start other agents unless I ask. Avoid long experiments and stop anything that is finished.
- **Do not send me failure emails.** Every failed or cancelled GitHub run emails me. Run the shared checks before you push, push finished work in one go, never push experiments to the build, and never cancel a run. A change to files outside `motion/` does not start a build unless it touches the workflow.
- **Let GitHub do the Android test.** It has a virtual phone. It takes about ten to fifteen minutes. Wait for it in the background.
- **Never lose my data.** Books, places, notes, highlights and collections must survive the update.
- **Keep private things private:** no email addresses, keys, passwords or private documents in the repository. The signing key is already in GitHub’s secrets, so you do not need it.
- **Do not claim what you have not checked.** An emulator is not my phone. Say which one you used.

## Commands

From `motion/`:

```sh
python3 prepare-voices.py              # once, downloads the voice
python3 checks/catalog.py              # library database check
./gradlew --max-workers=2 previewMotion       # all shared checks, about two to three minutes
MILTON_LAYOUT_REVIEW=1 ./gradlew previewMotion # screen drawings for your own review
./gradlew --max-workers=2 assembleRelease      # the Android app, unsigned
```

`docs/cloud-build.md` covers a fresh machine.

## Publishing v0.9

1. Set `versionName` to 0.9 and `versionCode` to 9 in `motion/build.gradle.kts`, and the same in `motion/checks/verify_package.py`.
2. Update the guides and the tracker with what you really checked.
3. Put `[release]` in the message of the last commit and push once. GitHub builds, signs, tests and publishes v0.9 only if everything passes.
4. Send me the link to the release page, never the app file in chat.

## How to talk to me

- Plain, simple English, like a person. No jargon. Explain what something means for me when I use the app.
- Give details, not vague summaries. When I ask where we are, give a list: done, doing, to do.
- Update me when something lands, without my asking.
- Pictures must be real Android screens, not desktop drawings. The drawings use the wrong font and look squeezed.
- If I ask a question, answer it before you build anything.
- If you made a mistake, say so plainly and fix it.

## You are finished when

- On my phone, Play answers at once for a document that has been open for a minute.
- It reads for ten minutes with the screen off and does not stop.
- I listen and say it sounds like someone reading, not separate bits.
- I can delete a collection and remove a book from one without hunting for it.
- No button leaves me asking what it is for.
- v0.9 is published, my books and notes are still there after updating, and the documents say what is true.

## Later, not now

Scanned PDFs, RTF and ODT files, reliability work, books in the cloud and a computer app are still wanted. They come after v0.9. `docs/unmerged/README.md` lists saved work that may help.

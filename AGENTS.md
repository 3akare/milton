# Working on Milton

Start with [HANDOFF.md](HANDOFF.md) for the last verified build, open work and product decisions. [The code map](docs/architecture.md) explains where to make changes and how existing books and annotations are stored. [The build guide](docs/cloud-build.md) includes clean checkout, test and signing instructions.

- For planned work, read the [Android delivery tracker](docs/implementation-plan.md#delivery-tracker). Pick up the matching ID, record work in progress and update the same row with evidence and next steps. [Format support and Android defaults](docs/documents.md) and [the voice](docs/voice-packs.md) distinguish planned support from the APK. For visual checks run `MILTON_LAYOUT_REVIEW=1 ./gradlew previewMotion` from `motion/` and inspect the images. Run the normal task separately for assertions.
- For PDF narration, start at the [research-paper listening tracker](docs/research-paper-listening.md#live-implementation-tracker). Update the same task row when starting work, pausing, finding a blocker or completing a check. Record the evidence and next action in the same branch as the work. Keep private papers and their contents out of commits.
- The Android app lives in `motion/`. Run its Gradle wrapper from there. The repository root contains design studies. The desktop JVM target runs the shared UI for development.
- Android is the shipping target. Keep the Newsreader M geometrically centered, the library easy to scan, and reading controls quiet. Preserve direct gestures, tap alternatives and Reduce motion.
- Use `python3 checks/catalog.py` for catalog SQL and `./gradlew previewMotion` for the shared UI. Prepare the offline voice assets before building Android. A passing desktop run cannot establish Android audio quality, provider behavior or frame pacing.
- CI builds an APK for each push. Follow [CI builds and releases](docs/cloud-build.md#ci-builds-and-releases) to publish one. Raise the version in `motion/build.gradle.kts` and `motion/checks/verify_package.py` together.
- Preserve imported file IDs, legacy locations and annotations when changing storage. The catalog alone cannot restore a library. Keep private books, signing material, machine-specific paths and generated model archives out of Git.
- Words in the app and the README are short and plain. Do not explain a control people can see. See [words in the app](CONTRIBUTING.md#words-in-the-app).
- When behavior changes, update the relevant guide and record what you actually verified. Keep future work separate from the current build.

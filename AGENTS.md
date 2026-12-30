# Working on Milton

Start with [HANDOFF.md](HANDOFF.md) for the last verified build, open work and product decisions. [The code map](docs/architecture.md) explains where to make changes and how existing books and annotations are stored. [The build guide](docs/cloud-build.md) includes clean checkout, test and signing instructions.

- For PDF narration, start at the [research-paper listening tracker](docs/research-paper-listening.md#live-implementation-tracker). Update the same task row when starting work, pausing, finding a blocker or completing a check. Record the evidence and next action in the same branch as the work. Keep private papers and their contents out of commits.
- The Android app lives in `motion/`. Run its Gradle wrapper from there. The repository root contains design studies. The desktop JVM target runs the shared UI for development.
- Android is the shipping target. Keep the Newsreader M geometrically centered, the library easy to scan, and reading controls quiet. Preserve direct gestures, tap alternatives and Reduce motion.
- Use `python3 checks/catalog.py` for catalog SQL and `./gradlew previewMotion` for the shared UI. Prepare the offline voice assets before building Android. A passing desktop run cannot establish Android audio quality, provider behavior or frame pacing.
- Preserve imported file IDs, legacy locations and annotations when changing storage. The catalog alone cannot restore a library. Keep private books, signing material, machine-specific paths and generated model archives out of Git.
- When behavior changes, update the relevant guide and record what you actually verified. Keep future work separate from the current build.

# Work that is not in the app

Saved here because it existed only on one build machine. None of it is in v0.8.

| File | What it is | State |
| --- | --- | --- |
| [reliability.patch](reliability.patch) | Interrupted imports, unreadable linked files, memory release, faster large shelves, and `checks/reliability.py`. Made against c1600d8. | **Never compiled or run in its final form.** Its rotation and damaged-PDF fixes are already in v0.8, so those parts will conflict. Take `catalog.py` and `Catalog.kt` together. |
| [release-checks.patch](release-checks.patch) | Strict lint, `checks/release.py` and one themed icon file. Made against 8ed4910. | Built once with lint clean, before the other 0.8 work was merged. Run `lintRelease` again after applying. Delete `motion/build/intermediates` once. |
| [voice_to_float.py](voice_to_float.py) | Turns the packaged voice model back into plain numbers, for step 5 of [the speed plan](../v0.9-plan.md#2-start-at-once-never-stop-voice-4). | Works on x86. Audio differs slightly. Not tried on ARM or by ear. |

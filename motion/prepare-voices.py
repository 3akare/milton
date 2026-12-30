"""Prepare the pinned Android speech runtime and Milton's one offline voice. No network at app runtime.

Needs `pip install onnx==1.24.0`."""
import hashlib
import os
from pathlib import Path
import shutil
import subprocess
import tarfile

from voice_fast import convert

root = Path(__file__).resolve().parent / ".voices"
# Rebuilt each time, so nothing from another version of this script reaches the APK.
shutil.rmtree(root / "assets", ignore_errors=True)
assets = root / "assets/voice"
assets.mkdir(parents=True)


def fetch(name, suffix, digest):
    path = Path(os.getenv("MILTON_VOICE_CACHE", root)) / name
    if not path.exists():
        subprocess.run(["curl", "-fL", "--retry", "3", "-o", str(path)+".part",
                        "https://github.com/k2-fsa/sherpa-onnx/releases/download/"+suffix], check=True)
        Path(str(path)+".part").replace(path)
    with path.open("rb") as stream:
        actual = hashlib.sha256()
        for block in iter(lambda: stream.read(1048576), b""):
            actual.update(block)
    if actual.hexdigest() != digest:
        raise ValueError(f"Different upstream content for {name}. Check the version before updating.")
    return path


# From 2.0, sherpa-onnx no longer contains eSpeak NG, which is GPL-3.0.
aar = fetch("sherpa-2.0.4.aar", "v2.0.4/sherpa-onnx-2.0.4.aar",
            "1a0408dd0b315e20c2f7a340476c56e5581e923f44e0dc38e9f7750640905efc")
shutil.copyfile(aar, root / "sherpa.aar")
model = fetch("supertonic-2.tbz", "tts-models/sherpa-onnx-supertonic-tts-int8-2026-03-06.tar.bz2",
              "8c74359f63edd5045d47747f65331f0f6dbcbc91d7e898dd756d631295fe3259")

# Milton reads these straight from the APK. Nothing is unpacked on the phone.
wanted = {"duration_predictor.int8.onnx", "text_encoder.int8.onnx", "vector_estimator.int8.onnx", "vocoder.int8.onnx",
          "tts.json", "unicode_indexer.bin", "voice.bin"}
with tarfile.open(model, "r|bz2") as source:
    for entry in source:
        name = entry.name.partition("/")[2]
        if entry.isfile() and name in wanted:
            with source.extractfile(entry) as stream, (assets / name).open("wb") as dest:
                shutil.copyfileobj(stream, dest)
            wanted.remove(name)
if wanted:
    raise ValueError(f"The voice archive has no {sorted(wanted)}")
# The same voice, arranged so that a phone needs about half the time for it.
convert(assets, assets)

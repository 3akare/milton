"""Prepare pinned Android speech runtime and offline voice assets. No network at app runtime."""
import hashlib
import os
from pathlib import Path
import shutil
import subprocess
import tarfile
import zipfile

root = Path(__file__).resolve().parent / ".voices"
root.mkdir(exist_ok=True)
assets = root / "assets"
assets.mkdir(exist_ok=True)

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

aar = fetch("sherpa.aar", "v1.12.23/sherpa-onnx-1.12.23.aar",
            "67aa920e08c6fb6d784009ae8c58f8a151c59041bdf77fd90bbbe56eb9522975")
if aar.resolve() != (root / "sherpa.aar").resolve():
    shutil.copyfile(aar, root / "sherpa.aar")
model = fetch("kokoro.tbz", "tts-models/kokoro-int8-multi-lang-v1_0.tar.bz2",
              "986f8279096a8feeba7debbb229c9d878cb52caed46ad53279b2a0557bf121d7")
# Retain the complete speaker table as indexed by the model's metadata.
with tarfile.open(model, "r|bz2") as source, zipfile.ZipFile(assets / "kokoro.tmp", "w", zipfile.ZIP_DEFLATED, compresslevel=2) as target:
    for entry in source:
        if not entry.isfile():
            continue
        name = entry.name.partition("/")[2]
        if name in {"model.int8.onnx", "tokens.txt", "voices.bin"} or name.startswith("espeak-ng-data/"):
            with source.extractfile(entry) as stream, target.open(name, "w") as dest:
                shutil.copyfileobj(stream, dest)
    assert {"model.int8.onnx", "voices.bin", "tokens.txt", "espeak-ng-data/en_dict"} <= set(target.namelist())
(assets / "kokoro.tmp").replace(assets / "kokoro.zip")

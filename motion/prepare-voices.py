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
def pack(target, sources):
    """Write chosen files from [archive, rule] pairs. rule maps an upstream name to ours, or to None."""
    part = target.with_suffix(".tmp")
    seen = set()
    with zipfile.ZipFile(part, "w", zipfile.ZIP_DEFLATED, compresslevel=6) as out:
        for archive, rule in sources:
            with tarfile.open(archive, "r|bz2") as source:
                for entry in source:
                    name = rule(entry.name.partition("/")[2]) if entry.isfile() else None
                    if not name or name in seen:
                        continue
                    seen.add(name)
                    info = zipfile.ZipInfo(name, (2026, 1, 1, 0, 0, 0))
                    info.compress_type = zipfile.ZIP_DEFLATED
                    with source.extractfile(entry) as stream, out.open(info, "w") as dest:
                        shutil.copyfileobj(stream, dest)
    part.replace(target)
    return seen

# Two quick voices ship in the APK. English needs only these pronunciation files.
ENGLISH = ("en_dict", "phondata", "phonindex", "phontab", "intonations")

def quick(model, ours):
    def rule(name):
        if name == model:
            return ours
        data = name.removeprefix("espeak-ng-data/")
        if name == "tokens.txt" or data != name and (data in ENGLISH or data.startswith(("lang/", "voices/"))):
            return name
        return None
    return rule

clara = fetch("clara.tbz", "tts-models/vits-piper-en_US-ljspeech-medium-int8.tar.bz2",
              "24dc3bd77dd48c291e52c297878d3437c9492f245d823d7f6a06c4bbb67f4b6b")
miles = fetch("miles.tbz", "tts-models/vits-piper-en_US-norman-medium-int8.tar.bz2",
              "cb481a514bc213ccf3899391c0f27fdcc4e4b814ec30496f28089a027b5aa01b")
found = pack(assets / "quick.zip", [(clara, quick("en_US-ljspeech-medium.onnx", "clara.onnx")),
                                    (miles, quick("en_US-norman-medium.onnx", "miles.onnx"))])
assert {"clara.onnx", "miles.onnx", "tokens.txt", "espeak-ng-data/en_dict", "espeak-ng-data/phontab"} <= found

# The natural voices are a separate file that readers add if they want it. Up to 0.8 the APK held it.
(assets / "kokoro.zip").unlink(missing_ok=True)
model = fetch("kokoro.tbz", "tts-models/kokoro-int8-multi-lang-v1_0.tar.bz2",
              "986f8279096a8feeba7debbb229c9d878cb52caed46ad53279b2a0557bf121d7")
# Retain the complete speaker table as indexed by the model's metadata.
extra = root / "Milton-voices-1.zip"
found = pack(extra, [(model, lambda name: name if name in {"model.int8.onnx", "tokens.txt", "voices.bin"}
                      or name.startswith("espeak-ng-data/") else None)])
assert {"model.int8.onnx", "voices.bin", "tokens.txt", "espeak-ng-data/en_dict"} <= found
with zipfile.ZipFile(extra) as data:
    lines = sorted(f"{name} {hashlib.sha256(data.read(name)).hexdigest()}\n" for name in data.namelist())
contents = hashlib.sha256("".join(lines).encode()).hexdigest()
source = (Path(__file__).resolve().parent / "src/androidMain/kotlin/milton/Voice.kt").read_text()
if contents not in source:
    raise ValueError(f"Voice.kt expects different natural voices. These are {contents}")

"""Prepare the pinned Android speech runtime, Milton's one offline voice and the reader of scanned pages. No network at app runtime.

Needs `pip install onnx==1.24.0`. With `--reading` it prepares only the reader of scanned pages, and needs nothing."""
import hashlib
import os
from pathlib import Path
import shutil
import subprocess
import struct
import sys
import tarfile
import zipfile

root = Path(__file__).resolve().parent / ".voices"
# Rebuilt each time, so nothing from another version of this script reaches the APK.
shutil.rmtree(root / "assets", ignore_errors=True)
assets = root / "assets/voice"
assets.mkdir(parents=True)


def fetch(name, suffix, digest, source="https://github.com/k2-fsa/sherpa-onnx/releases/download/"):
    path = Path(os.getenv("MILTON_VOICE_CACHE", root)) / name
    if not path.exists():
        subprocess.run(["curl", "-fL", "--retry", "3", "-o", str(path)+".part",
                        source+suffix], check=True)
        Path(str(path)+".part").replace(path)
    with path.open("rb") as stream:
        actual = hashlib.sha256()
        for block in iter(lambda: stream.read(1048576), b""):
            actual.update(block)
    if actual.hexdigest() != digest:
        raise ValueError(f"Different upstream content for {name}. Check the version before updating.")
    return path


def elf_hash(name):
    h = 0
    for c in name.encode():
        h = (h << 4) + c
        h = (h ^ ((h & 0xF0000000) >> 24)) & 0x0FFFFFFF
    return h


def reading():
    """PaddleOCR finds the lines of a scanned page and reads them. It shares the voice's ONNX Runtime."""
    models = "https://github.com/xushengfeng/eSearch-OCR/releases/download/4.0.0/"
    home = root / "assets/reading"
    home.mkdir(parents=True)
    for name, digest, files in (
            ("reading-find.zip", "57c3345ab7f30fce0363505bd6b6be9c25f45a72e0e95d533122fe21241351f4", {"ppocr_det.onnx": "find.onnx"}),
            ("reading-latin.zip", "1b8813e9cf62324668734135d2a546f6c16484fe962b44dbcef0bca57f9fec94",
             {"latin_rec.onnx": "latin.onnx", "latin_dict.txt": "latin.txt"})):
        with zipfile.ZipFile(fetch(name, {"reading-find.zip": "ch.zip"}.get(name, "latin.zip"), digest, models)) as source:
            for entry, dest in files.items():
                (home / dest).write_bytes(source.read(entry))
    # The speech runtime already holds ONNX Runtime 1.28.2. Its Java side comes from the same series, and asks for
    # its own patch number by name. Both patches have the same interface, so it is told to ask for the other.
    old, new = "VERS_1.28.0", "VERS_1.28.2"
    archive = fetch("onnxruntime-1.28.0.aar", "com/microsoft/onnxruntime/onnxruntime-android/1.28.0/onnxruntime-android-1.28.0.aar",
                    "f351a0638696f54b35184290dbc001d66daae17281ad0b548d2c70347d53b8a9", "https://maven-central.storage-download.googleapis.com/maven2/")
    with zipfile.ZipFile(archive) as source:
        (root / "onnxruntime.jar").write_bytes(source.read("classes.jar"))
        for abi in ("arm64-v8a", "armeabi-v7a", "x86", "x86_64"):
            lib = source.read(f"jni/{abi}/libonnxruntime4j_jni.so")
            for a, b in ((old.encode() + b"\0", new.encode() + b"\0"),
                         (struct.pack("<I", elf_hash(old)), struct.pack("<I", elf_hash(new)))):
                if lib.count(a) != 1:
                    raise ValueError(f"ONNX Runtime for {abi} is not the build this script knows")
                lib = lib.replace(a, b)
            (root / "jni" / abi).mkdir(parents=True, exist_ok=True)
            (root / "jni" / abi / "libonnxruntime4j_jni.so").write_bytes(lib)


reading()
if "--reading" in sys.argv:
    sys.exit()
from voice_fast import convert  # noqa: E402  It needs onnx, which the reader does not.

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

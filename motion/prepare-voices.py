"""Prepare the pinned speech runtime, Milton's one offline voice and the reader of scanned pages. No network at app runtime.

Needs `pip install onnx==1.24.0`. With `--reading` it prepares only the reader of scanned pages, and needs nothing.
With `--desktop` it also prepares the computer app for the system it runs on: Windows or Linux on x64, or a Mac with an
Apple chip."""
import hashlib
import os
from pathlib import Path
import platform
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


def patched(data, changes):
    for a, b in changes:
        if data.count(a) != 1:
            raise ValueError("ONNX Runtime is not the build this script knows")
        data = data.replace(a, b)
    return data


def desktop():
    """Native libraries for the computer app, and the same models as on Android."""
    system = {"Windows": "windows-x64", "Linux": "linux-x64", "Darwin": "macos-arm64"}[platform.system()]
    home = root / "desktop" / system
    shutil.rmtree(root / "desktop", ignore_errors=True)
    home.mkdir(parents=True)
    sherpa, sherpa_sum, pdfium, pdfium_sum, runtime = {
        "windows-x64": ("win-x64", "354d7c1e67cdedfb7f2e1b32470dcd4538c663e94264bf192f5282f8687e3132", "win-x64", "69b86460365c40a82ad5d7e3401c004b58090bf30ccb72f708cc502097a20f96", "win-x64/onnxruntime4j_jni.dll"),
        "linux-x64": ("linux-x64", "d255f68767dcf16e39fda1b7608b2848f420502e494130ce76f99793b74657de", "linux-x64", "8154bde78e115fecee6f5b4984a9635502e4c2b4c615e5e8a4b35cf6726908e7", "linux-x64/libonnxruntime4j_jni.so"),
        "macos-arm64": ("osx-arm64", "d19dde4c535804bfb16ec045740c5817d6d8258abfc512dd8197dcaad4fc9a42", "mac-arm64", "2ba3da9ce259832211229d521027cb5ccf2a82c0f14a790776cb798a572e122f", "osx-aarch64/libonnxruntime4j_jni.dylib"),
    }[system]
    archive = fetch(f"sherpa-{sherpa}-2.0.4.tbz", f"v2.0.4/sherpa-onnx-v2.0.4-{sherpa}-jni.tar.bz2", sherpa_sum)
    with tarfile.open(archive, "r|bz2") as source:
        for entry in source:
            name = Path(entry.name).name
            if entry.isfile() and name.split(".")[0].removeprefix("lib") in ("onnxruntime", "sherpa-onnx-jni"):
                with source.extractfile(entry) as stream:
                    (home / name).write_bytes(stream.read())
    shutil.copytree(root / "assets", root / "desktop/common")
    notices = root / "desktop/common/notices"
    shutil.copytree(root.parent / "src/androidMain/assets/notices", notices)
    shutil.copyfile(root.parent / "desktop/Computer.txt", notices / "Computer.txt")
    shutil.copyfile(root.parent.parent / "LICENSE", notices / "Milton.txt")
    # The PDF engine that Android also uses.
    archive = fetch(f"pdfium-7592-{pdfium}.tgz", f"chromium%2F7592/pdfium-{pdfium}.tgz", pdfium_sum,
                    "https://github.com/bblanchon/pdfium-binaries/releases/download/")
    with tarfile.open(archive, "r|gz") as source:
        for entry in source:
            if entry.isfile() and Path(entry.name).name in ("pdfium.dll", "libpdfium.so", "libpdfium.dylib"):
                with source.extractfile(entry) as stream:
                    (home / Path(entry.name).name).write_bytes(stream.read())
            elif entry.isfile() and Path(entry.name).suffix == ".txt" and "licenses" in Path(entry.name).parts:
                with source.extractfile(entry) as stream:
                    (notices / ("PDFium-" + Path(entry.name).name)).write_bytes(stream.read())
    # The voice and the reader of scans share one ONNX Runtime, as they do on Android.
    jar = fetch("onnxruntime-1.28.0.jar", "com/microsoft/onnxruntime/onnxruntime/1.28.0/onnxruntime-1.28.0.jar",
                "3a9dc00bed7ee467ded8a257f99fc216570d385f8b06053570d33e9b5d7c7a37", "https://repo1.maven.org/maven2/")
    with zipfile.ZipFile(jar) as source:
        data = source.read("ai/onnxruntime/native/" + runtime)
    bridge = home / Path(runtime).name
    if system == "linux-x64":
        old, new = "VERS_1.28.0", "VERS_1.28.2"
        data = patched(data, ((old.encode() + b"\0", new.encode() + b"\0"),
                              (struct.pack("<I", elf_hash(old)), struct.pack("<I", elf_hash(new))),
                              (b"libonnxruntime.so.1\0", b"libonnxruntime.so\0\0\0")))
    bridge.write_bytes(data)
    if system == "macos-arm64":
        subprocess.run(["install_name_tool", "-change", "@rpath/libonnxruntime.1.dylib", "@loader_path/libonnxruntime.dylib",
                        str(bridge)], check=True)
        for lib in home.glob("*.dylib"):
            subprocess.run(["codesign", "--force", "--sign", "-", str(lib)], check=True)


reading()
# From 2.0, sherpa-onnx no longer contains eSpeak NG, which is GPL-3.0.
aar = fetch("sherpa-2.0.4.aar", "v2.0.4/sherpa-onnx-2.0.4.aar",
            "1a0408dd0b315e20c2f7a340476c56e5581e923f44e0dc38e9f7750640905efc")
shutil.copyfile(aar, root / "sherpa.aar")
# The computer app calls the same classes, without the Android libraries.
with zipfile.ZipFile(aar) as source:
    (root / "sherpa.jar").write_bytes(source.read("classes.jar"))
if "--reading" in sys.argv:
    sys.exit()
from voice_fast import convert  # noqa: E402  It needs onnx, which the reader does not.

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
if "--desktop" in sys.argv:
    desktop()

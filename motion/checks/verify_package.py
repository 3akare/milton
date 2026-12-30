"""Run after signing, with Android SDK build-tools 35 on disk.

Usage: python3 checks/verify_package.py test.apk [previous.apk]
"""
import argparse
import hashlib
import os
from pathlib import Path
import subprocess
import zipfile


def check(condition, message):
    if not condition:
        raise SystemExit(message)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("apk", type=Path)
    parser.add_argument("previous", type=Path, nargs="?")
    args = parser.parse_args()
    tools = Path(os.environ["ANDROID_HOME"]) / "build-tools" / "35.0.0"

    def run(command, *arguments):
        return subprocess.check_output([tools / command, *arguments], text=True)

    def signer(path):
        result = run("apksigner", "verify", "--print-certs", path)
        digests = {line for line in result.splitlines() if "certificate SHA-256" in line}
        check(digests, "Could not read signing certificate")
        return digests

    cert = signer(args.apk)
    if args.previous:
        check(cert == signer(args.previous), "Signing certificate changed")
    run("zipalign", "-c", "-P", "16", "4", args.apk)
    info = run("aapt", "dump", "badging", args.apk)
    for item in ("name='app.readmilton.study'", "versionCode='9'", "versionName='0.9'",
                 "sdkVersion:'28'", "targetSdkVersion:'35'"):
        check(item in info, f"Incorrect package metadata for {item}")
    for item in ("application-debuggable", "android.permission.INTERNET",
                 "READ_EXTERNAL_STORAGE", "WRITE_EXTERNAL_STORAGE", "MANAGE_EXTERNAL_STORAGE"):
        check(item not in info, f"Unexpected permission or flag {item}")
    manifest = run("aapt", "dump", "xmltree", args.apk, "AndroidManifest.xml")
    for item in ("android.intent.action.VIEW", "android.intent.action.SEND",
                 "android.intent.action.SEND_MULTIPLE", "application/pdf", "application/epub+zip"):
        check('"' + item + '"' in manifest, f"Missing intent registration for {item}")

    with zipfile.ZipFile(args.apk) as apk:
        check(apk.testzip() is None, "APK CRC failure")
        files = set(apk.namelist())
        for abi in ("arm64-v8a", "armeabi-v7a", "x86_64", "x86"):
            for lib in ("libonnxruntime.so", "libonnxruntime4j_jni.so", "libsherpa-onnx-jni.so"):
                check(f"lib/{abi}/{lib}" in files, f"Missing {lib} for {abi}")
        for item in ("assets/dexopt/baseline.prof", "assets/notices/Reading.txt", "assets/notices/OpenRAIL-M.txt",
                     "assets/voice/tts.json", "assets/voice/unicode_indexer.bin", "assets/voice/voice.bin"):
            check(item in files, f"Missing {item}")
        dex = b"".join(apk.read(name) for name in files if name.endswith(".dex"))
        for klass in ("OfflineTts", "OfflineTtsSupertonicModelConfig", "GenerationConfig", "GeneratedAudio"):
            check(("Lcom/k2fsa/sherpa/onnx/" + klass + ";").encode() in dex,
                  f"Speech JNI class missing after shrinking: {klass}")
        model = {f"assets/voice/{part}.int8.onnx" for part in ("duration_predictor", "text_encoder", "vector_estimator", "vocoder")}
        reading = {"assets/reading/find.onnx", "assets/reading/latin.onnx"}
        check("assets/reading/latin.txt" in files, "Missing the letters of the scanned-page reader")
        check(b"PaddleOCR" in apk.read("assets/notices/Reading.txt"), "The scanned-page reader is not credited")
        check({name for name in files if name.endswith(".onnx")} == model | reading and not files & {"assets/kokoro.zip", "assets/quick.zip"},
              "Milton ships exactly one voice")
        check(all(apk.getinfo(name).compress_type == zipfile.ZIP_STORED for name in model), "The voice must be readable in place")
        check(b"Supertone" in apk.read("assets/notices/Reading.txt"), "The voice is not credited")
        check(b"/espeak-ng-data" not in apk.read("lib/arm64-v8a/libsherpa-onnx-jni.so"), "eSpeak NG is back. It is GPL-3.0 and needs its notices")
    check(args.apk.stat().st_size < 160_000_000, "The APK is larger than expected")
    with args.apk.open("rb") as stream:
        sha = hashlib.sha256()
        for block in iter(lambda: stream.read(1048576), b""):
            sha.update(block)
    print("Package checks passed.", sha.hexdigest(), args.apk.name)


if __name__ == "__main__":
    main()

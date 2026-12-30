"""Host experiment for optional Kokoro styles. This does not install an app pack.

Run from motion/ after prepare-voices.py. Pass the path to the matching
sherpa-onnx-offline-tts host executable. Supply only the trusted build inputs.
"""
import argparse
from array import array
from math import sqrt
import sys
from pathlib import Path
import subprocess
import tempfile
import wave
import zipfile

SPEAKERS = {3: "Heart", 26: "George"}
STYLE_BYTES = 510 * 256 * 4
TABLE_BYTES = 54 * STYLE_BYTES
SENTENCE = "The median fell by twelve percent."


def synthesize(tool, root, table, speaker, label):
    output = root / f"{speaker}-{label}.wav"
    args = [
        str(tool),
        f"--kokoro-model={root / 'model.int8.onnx'}",
        f"--kokoro-voices={table}",
        f"--kokoro-tokens={root / 'tokens.txt'}",
        f"--kokoro-data-dir={root / 'espeak-ng-data'}",
        "--kokoro-lang=en", f"--sid={speaker}", "--num-threads=2",
        f"--output-filename={output}", SENTENCE,
    ]
    subprocess.run(args, check=True)
    with wave.open(str(output), "rb") as audio:
        fmt = audio.getnchannels(), audio.getsampwidth(), audio.getframerate()
        samples = audio.readframes(audio.getnframes())
    if not any(samples):
        raise ValueError(f"Missing audio for {speaker} ({label})")
    return fmt, samples


def envelope(audio):
    (channels, width, rate), pcm = audio
    if channels != 1 or width != 2:
        raise ValueError("Expected 16-bit mono PCM")
    samples = array("h", pcm)
    if sys.byteorder != "little":
        samples.byteswap()
    step = rate // 50
    return [sqrt(sum(x*x for x in samples[i:i+step]) / step)
            for i in range(0, len(samples), step)]


def compare(a, b):
    if a[0] != b[0]:
        raise ValueError("Audio format changed")
    x, y = envelope(a), envelope(b)
    # Include the entire duration in both norms, treating any missing tail as silence.
    similarity = sum(i*j for i, j in zip(x, y)) / sqrt(sum(i*i for i in x) * sum(j*j for j in y))
    return f"identical PCM={a == b}, 20 ms RMS envelope cosine={similarity:.6f}"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("tool", type=Path)
    args = parser.parse_args()
    tool = args.tool.resolve(strict=True)
    with tempfile.TemporaryDirectory(prefix="speech-test-", dir=".voices") as work:
        root = Path(work).resolve()
        with zipfile.ZipFile(".voices/Milton-voices-1.zip") as pack:
            if pack.getinfo("voices.bin").file_size != TABLE_BYTES:
                raise ValueError("Unexpected voice layout. Check the pinned model version.")
            pack.extractall(root)
        full = root / "voices.bin"
        candidate = root / "selected.bin"
        results = []
        for sid, name in SPEAKERS.items():
            offset = sid * STYLE_BYTES
            with full.open("rb") as source:
                source.seek(offset)
                style = source.read(STYLE_BYTES)
            # Preserve the original shape and ID. No other voice is usable.
            with candidate.open("wb") as target:
                target.truncate(TABLE_BYTES)
                target.seek(offset)
                target.write(style)
            baseline = synthesize(tool, root, full, sid, "full")
            repeat = synthesize(tool, root, full, sid, "repeat")
            selected = synthesize(tool, root, candidate, sid, "selected")
            lengths = [len(x[1]) // (x[0][0] * x[0][1]) for x in (baseline, repeat, selected)]
            print(f"{name} {baseline[0]}, frames (full, repeat, selected) {lengths}")
            print(f"{name} repeat control: {compare(baseline, repeat)}")
            print(f"{name} one style: {compare(baseline, selected)}", flush=True)
            results.append(selected)
        print(f"Different voices control: {compare(*results)}")


if __name__ == "__main__":
    main()

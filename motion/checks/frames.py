"""Measure an interactive run with adb or summarize a captured gfxinfo file."""
import argparse
import csv
import math
import statistics
import subprocess
from pathlib import Path

APP = "app.readmilton.study"


def adb(*args):
    return subprocess.check_output(["adb", "shell", *args], text=True)


def summary(raw, hz):
    durations = []
    late = 0
    deadlines = 0
    for part in raw.split("---PROFILEDATA---")[1::2]:
        reader = csv.DictReader(part.strip().splitlines())
        for row in reader:
            try:
                if int(row["Flags"]) != 0:
                    continue
                start = int(row["IntendedVsync"])
                end = int(row["FrameCompleted"])
                deadline = int(row.get("FrameDeadline") or 0)
            except (KeyError, TypeError, ValueError):
                continue
            if end <= start or end >= 2**63 - 1:
                continue
            if not start < deadline < 2**63 - 1:
                deadline = start + 1_000_000_000 / hz
            else:
                deadlines += 1
            late += end > deadline
            durations.append((end - start) / 1_000_000)
    if not durations:
        raise ValueError("No complete frames. Bring Milton to the foreground and repeat.")
    durations.sort()
    p95 = durations[math.ceil(.95 * len(durations)) - 1]
    return (f"{len(durations)} frames, {late} over deadline, "
            f"median {statistics.median(durations):.2f} ms, p95 {p95:.2f} ms. "
            f"{deadlines} Android deadlines and {len(durations)-deadlines} estimated at {hz} Hz.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--hz", type=int, choices=(60, 90, 120, 144), default=60,
                        help="Fallback refresh rate for frames with no Android deadline")
    parser.add_argument("--file", type=Path, help="Use a saved dumpsys gfxinfo framestats report")
    args = parser.parse_args()
    if args.file:
        raw = args.file.read_text()
    else:
        input("Open Milton. Press Enter to reset the frame counters. ")
        adb("dumpsys", "gfxinfo", APP, "reset")
        input("Switch books or turn pages for a few seconds. Press Enter to collect. ")
        raw = adb("dumpsys", "gfxinfo", APP, "framestats")
        for line in adb("dumpsys", "meminfo", APP).splitlines():
            if "TOTAL PSS" in line:
                print(line.strip())
    print(summary(raw, args.hz))

"""Stress the installed Milton: long and damaged PDFs, a 5,000-book shelf, interrupted work, memory and idle cost.

    python3 checks/reliability.py --seed Milton.apk   # an emulator with adb root. Replaces Milton and its library.
    python3 checks/reliability.py --measure           # any phone, with a long PDF open. Changes nothing but the page.

An emulator draws in software on a shared machine. Its times show regressions between two builds on the same
machine. They say nothing about how smooth a phone is, so every line names what it ran on.
"""
import argparse
import hashlib
import re
import sqlite3
import subprocess
import sys
import tempfile
import time
import uuid
import xml.etree.ElementTree as tree
from pathlib import Path
from xml.sax.saxutils import escape

from frames import summary

APP = "app.readmilton.study"
HOME = f"/data/data/{APP}"
FIXTURES = Path(__file__).parent / "fixtures"
where = ""


def adb(*args):
    return subprocess.run(["adb", *args], capture_output=True, timeout=900).stdout.decode(errors="replace")


def shell(text):
    return adb("shell", text)


def note(text):
    print(f"::notice title=Reliability::[{where}] {text}", flush=True)


def fail(text):
    print(shell("logcat -d -b crash | grep -v '\tat ' | tail -12"))
    print(shell("logcat -d -b crash | grep '\tat ' | tail -12"))
    print("On screen:", [n.get("text") or n.get("content-desc") for n in nodes() if n.get("text") or n.get("content-desc")][:30])
    sys.exit(f"::error::[{where}] {text}")


def nodes():
    for _ in range(5):
        shell("uiautomator dump /sdcard/ui.xml")
        text = shell("cat /sdcard/ui.xml")
        if text.startswith("<?xml"):
            return list(tree.fromstring(text).iter("node"))
    return []


def seen(want):
    for node in nodes():
        for key in ("content-desc", "text"):
            if re.search(want, node.get(key, "")):
                return node
    return None


def wait(want, seconds, label=None):
    end = time.time() + seconds
    while time.time() < end:
        node = seen(want)
        if node is not None:
            return node
    fail(f"Did not see {label or want} in {seconds}s")


def tap(want, seconds=30):
    a, b, c, d = map(int, re.findall(r"\d+", wait(want, seconds).get("bounds")))
    shell(f"input tap {(a + c) // 2} {(b + d) // 2}")


def pid():
    return shell(f"pidof {APP}").strip()


# ---- Measurements

def memory():
    """Megabytes, from Android's own summary."""
    text = shell(f"dumpsys meminfo {APP}")
    found = {k: re.search(k + r":?\s+(\d+)", text) for k in ("Java Heap", "Native Heap", "Graphics", "TOTAL PSS", "TOTAL")}
    total = found["TOTAL PSS"] or found["TOTAL"]
    parts = {k: int(found[k].group(1)) // 1024 for k in ("Java Heap", "Native Heap", "Graphics") if found[k]}
    return int(total.group(1)) // 1024 if total else 0, ", ".join(f"{k} {v}" for k, v in parts.items())


def frames(action, hz):
    shell(f"dumpsys gfxinfo {APP} reset")
    action()
    try:
        return summary(shell(f"dumpsys gfxinfo {APP} framestats"), hz)
    except ValueError as e:
        return str(e)


def cpu(seconds):
    """Share of one core used while nothing is asked of the app."""
    def ticks():
        stat = shell(f"cat /proc/{pid()}/stat").rsplit(")", 1)[-1].split()
        return int(stat[11]) + int(stat[12]) if len(stat) > 12 else 0
    began = ticks()
    time.sleep(seconds)
    return (ticks() - began) / seconds  # 100 ticks a second, so this is a percentage.


def locks():
    return [line.strip() for line in shell("dumpsys power").splitlines() if "milton:" in line and "WAKE_LOCK" in line]


def swipes(count, width, height):
    for _ in range(count):
        shell(f"input swipe {int(width * .83)} {height // 2} {int(width * .2)} {height // 2} 120")


def measure(hz, width, height, turns, slow=1):
    if not pid():
        fail("Milton is not running. Open a long PDF in it first")
    # Milton prepares the first minute of speech for the page on screen. Let that end, so the voice counts on both sides.
    swipes(3, width, height)
    settle(240 * slow)
    before, _ = memory()
    note("Page turns: " + frames(lambda: swipes(turns, width, height), hz))
    settle(240 * slow)
    after, parts = memory()
    note(f"Memory after {turns} more pages: {before} MB, then {after} MB ({parts})")
    note(f"Reader open and untouched: {cpu(20):.1f}% of one core")
    shell("input keyevent HOME")
    time.sleep(8)
    note(f"In the background: {cpu(20):.1f}% of one core, {memory()[0]} MB, wake locks {locks() or 'none'}")
    return after - before


# ---- Synthetic documents

def pdf(pages, extra=b"", blank=(), box=(0, 0, 612, 792)):
    """A plain text PDF. [extra] goes into every page dictionary."""
    left, low, right, high = box
    out = bytearray(b"%PDF-1.7\n")
    at = []

    def add(body):
        at.append(len(out))
        out.extend(b"%d 0 obj\n" % len(at) + body + b"\nendobj\n")

    add(b"<</Type/Catalog/Pages 2 0 R>>")
    add(b"<</Type/Pages/Count %d/Kids[%s]>>" % (pages, b" ".join(b"%d 0 R" % (4 + 2 * i) for i in range(pages))))
    add(b"<</Type/Font/Subtype/Type1/BaseFont/Times-Roman>>")
    for n in range(pages):
        lines = b"" if n in blank else b"".join(
            b"(Page %d, line %d. The listener walks home and never looks at the phone.) Tj T*\n" % (n + 1, i) for i in range(44))
        text = b"BT /F1 11 Tf 15 TL %d %d Td\n%sET" % (left + 72, high - 72, lines)
        add(b"<</Type/Page/Parent 2 0 R/MediaBox[%d %d %d %d]/Contents %d 0 R/Resources<</Font<</F1 3 0 R>>>>%s>>"
            % (left, low, right, high, 5 + 2 * n, extra))
        add(b"<</Length %d>>stream\n%s\nendstream" % (len(text), text))
    start = len(out)
    out.extend(b"xref\n0 %d\n0000000000 65535 f \n" % (len(at) + 1) + b"".join(b"%010d 00000 n \n" % n for n in at))
    out.extend(b"trailer\n<</Size %d/Root 1 0 R>>\nstartxref\n%d\n%%%%EOF" % (len(at) + 1, start))
    return bytes(out)


def corpus(folder):
    """Name to what should happen: a page count, or None when Milton must refuse it and carry on."""
    whole = pdf(600)
    broken = pdf(2)
    files = {
        "long.pdf": (whole, 600),
        "sideways.pdf": (pdf(2, b"/Rotate 90"), 2),
        "cropped.pdf": (pdf(2, b"/Rotate 270/CropBox[60 200 560 770]"), 2),
        "elsewhere.pdf": (pdf(2, box=(-1000, 500, -388, 1292)), 2),
        "strip.pdf": (pdf(2, box=(0, 0, 200, 4000)), 2),
        "blank.pdf": (pdf(3, blank=(0, 1, 2)), 3),
        # PDFBox reads arrays by recursion. This one ends in a stack overflow.
        "nested.pdf": (pdf(1, b"/Junk " + b"[" * 60000 + b"]" * 60000), 1),
        "wrong-index.pdf": (broken.replace(b"startxref\n", b"startxref\n9"), 2),
        "encrypted.pdf": ((FIXTURES / "encrypted.pdf").read_bytes(), 2),
        "cut-short.pdf": (whole[:len(whole) // 2], None),
        "locked.pdf": ((FIXTURES / "locked.pdf").read_bytes(), None),
        "not-a.pdf": (b"hello " * 100, None),
        "empty.pdf": (b"", None),
    }
    for name, (data, _) in files.items():
        (folder / name).write_bytes(data)
    return {name: pages for name, (_, pages) in files.items()}


def push(files):
    for f in files:
        adb("push", str(f), "/sdcard/Download/" + f.name)
    shell("content call --uri content://media --method scan_volume --arg external_primary")
    rows = shell("content query --uri content://media/external/file --projection _id:_display_name")
    return {name: number for number, name in re.findall(r"_id=(\d+), _display_name=(.+)", rows)}


def view(number):
    # Only a shell identity can pass on read access. Root cannot.
    shell(f"su 2000 am start -a android.intent.action.VIEW -d content://media/external/file/{number} "
          f"-t application/pdf --grant-read-uri-permission -n {APP}/.MainActivity")


# ---- A library made outside the app

def seed(folder, count):
    """Write [count] small Markdown books, their catalog rows and their titles, as imports would have left them."""
    db = folder / "catalog.db"
    source = (Path(__file__).resolve().parents[1] / "src/androidMain/kotlin/milton/Catalog.kt").read_text()
    base = sqlite3.connect(db)
    for ddl in re.findall(r'"(CREATE [^"]*)"', source):
        base.execute(ddl)
    base.execute("PRAGMA user_version=1")
    books = folder / "books"
    books.mkdir()
    prefs = {}
    for n in range(count):
        name = f"{uuid.UUID(int=n + 1)}.md"
        title = f"Book {n * 7919 % count:04d} of the shelf"
        data = (f"# {title}\n\n" + "The listener walks home and never looks at the phone. " * 12).encode()
        (books / name).write_bytes(data)
        base.execute("INSERT INTO library VALUES(?,?,?,?,?,?,?)",
                     (name, title, f"Writer {n % 211}", hashlib.sha256(data).hexdigest(), len(data), 2, 700))
        prefs["title:" + name] = title
        prefs["sha:" + name] = hashlib.sha256(data).hexdigest()
        prefs["pos:" + name] = "120"
        prefs["p" + name] = "0"
    base.commit()
    base.close()
    # A folder whose permission Android has taken back.
    prefs["trees"] = "content://com.android.externalstorage.documents/tree/primary%3ALost"
    xml = "".join(f'<string name="{escape(k)}">{escape(v)}</string>' for k, v in prefs.items())
    (folder / "milton.xml").write_text(f"<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>{xml}</map>\n")
    subprocess.run(["tar", "-C", str(folder), "-cf", str(folder / "books.tar"), "books"], check=True)
    shell(f"am force-stop {APP}; pm clear {APP}")
    for f in ("books.tar", "catalog.db", "milton.xml"):
        adb("push", str(folder / f), "/data/local/tmp/" + f)
    shell(f"mkdir -p {HOME}/files {HOME}/databases {HOME}/shared_prefs; cd {HOME} && tar -C files -xf /data/local/tmp/books.tar"
          f" && cp /data/local/tmp/catalog.db databases/ && cp /data/local/tmp/milton.xml shared_prefs/; rm /data/local/tmp/books.tar")
    own()


def own():
    shell(f"chown -R $(stat -c %u:%g {HOME}) {HOME}/files {HOME}/databases {HOME}/shared_prefs {HOME}/cache; restorecon -R {HOME}")


def launch():
    """Seconds until the shelf can be used, and Android's own figure for the first frame."""
    shell("logcat -c")
    start = time.time()
    said = shell(f"am start -W -n {APP}/.MainActivity")
    wait("^Settings$", 180, "the library")
    return time.time() - start, int((re.search(r"TotalTime: (\d+)", said) or [0, 0])[1])


def listing(folder):
    return shell(f"ls {HOME}/files/{folder} 2>/dev/null").split()


def started():
    lines = re.findall(r".*player piid:.*(?:state|event):started.*", shell("dumpsys audio"))
    return lines[-1].strip() if lines else ""


def heard(before, seconds, label):
    end = time.time() + seconds
    while time.time() < end:
        if started() != before:
            return
        time.sleep(1)
    fail(f"No speech {label}")


def opened(number, pages, slow, label):
    view(number)
    wait(rf"/\s*{pages}$", 60 * slow, label)


def papers(ids, expected, slow):
    """Awkward files. Each opens at page 1 of n or is refused, and the app never ends."""
    launch()
    first = pid()
    done = 0
    for name, pages in expected.items():
        if name not in ids:
            fail(f"Android did not index {name}")
        view(ids[name])
        if pages:
            wait(rf"^\s*1\s*/\s*{pages}$", 60 * slow, f"page 1 of {name}")
            time.sleep(3 * slow)
            if seen("^This page didn.t open$") is not None:
                fail(f"{name} opened without its page")
            if name == "encrypted.pdf":
                # PDFBox, not the page renderer, reads the words. Shrinking could take its ciphers away.
                tap("^Listen$")
                wait("quick brown fox", 60 * slow, "the words of an encrypted PDF")
                shell("cmd media_session dispatch pause")
                tap("^Return to book$")
        else:
            time.sleep(6 * slow)
            if len(listing("books")) != done:
                fail(f"{name} left a file on the shelf: {listing('books')}")
        if pid() != first:
            fail(f"Milton ended while opening {name}")
        done = len(listing("books"))
    if listing("arriving"):
        fail(f"Unfinished copies remain: {listing('arriving')}")
    note(f"{len(expected)} awkward PDFs: {sum(1 for p in expected.values() if p)} opened, the rest were refused, nothing was left behind.")
    # Two requests in quick succession. The later one is on screen at the end.
    view(ids["long.pdf"])
    view(ids["sideways.pdf"])
    time.sleep(8 * slow)
    wait(r"/\s*2$", 30 * slow, "the later of two books")
    if len(listing("books")) != done:
        fail("Opening the same files again made new copies")
    note("Of two quick requests, the later one stayed open.")


def long(ids, hz, width, height, slow):
    """Memory through a long document, then what Android takes back."""
    opened(ids["long.pdf"], 600, slow, "the long PDF")
    grown = measure(hz, width, height, 40, slow)
    if grown > 60:
        fail(f"Memory grew by {grown} MB over 40 pages")
    opened(ids["long.pdf"], 600, slow, "the long PDF again")
    first = pid()
    shell(f"am send-trim-memory {APP} RUNNING_CRITICAL")
    time.sleep(3)
    swipes(2, width, height)
    time.sleep(3 * slow)
    if pid() != first or seen("^This page didn.t open$") is not None:
        fail("The reader did not recover from a memory warning")
    note(f"After a critical memory warning: {memory()[0]} MB, and pages still turned.")


def listening(ids, slow):
    """Turning the phone keeps the voice. A pause in the background costs nothing."""
    opened(ids["long.pdf"], 600, slow, "the long PDF")
    before = started()
    tap("^Listen$")
    heard(before, 120 * slow, "after Listen")
    shell("settings put system accelerometer_rotation 0; settings put system user_rotation 1")
    time.sleep(4 * slow)
    if seen("^Return to book$") is None:
        shell("settings put system user_rotation 0")
        fail("Turning the phone closed the transcript")
    before = started()
    heard(before, 45 * slow, "after turning the phone")
    shell("settings put system user_rotation 0")
    time.sleep(3 * slow)
    shell("cmd media_session dispatch pause")
    shell("input keyevent HOME")
    # Speech already asked for is still being made for a while.
    settle(240 * slow)
    idle = cpu(20)
    if locks() or idle > 3:
        fail(f"Paused in the background, Milton still used {idle:.1f}% of a core with {locks()}")
    note(f"Listening survived a rotation. Paused in the background: {idle:.1f}% of one core and no wake lock.")


def settle(seconds):
    end = time.time() + seconds
    while cpu(10) > 3 and time.time() < end:
        pass


def large(folder, hz, width, height, count, slow):
    """A large shelf, with the remains of an import, a removal and a reading session that were cut short."""
    seed(folder, count)
    half, gone, late = f"{uuid.uuid4()}.pdf", f"{uuid.uuid4()}.pdf", f"{uuid.UUID(int=1)}.md"
    unknown = f"{uuid.uuid4()}.pdf"
    shell(f"cd {HOME}; mkdir -p files/arriving cache; echo x > files/arriving/{half}; echo x > files/books/{gone}; touch files/arriving/{gone}.new;"
          f" touch files/arriving/{late}.new; echo x > files/books/{unknown}; echo x > cache/PDFBox1.tmp")
    own()
    cold = [launch()]
    for _ in range(2):
        shell(f"am force-stop {APP}")
        cold.append(launch())
    note(f"{count} books, cold start: " + ", ".join(f"{shelf:.1f}s to a usable shelf ({frame} ms to the first frame)" for shelf, frame in cold)
         + f". {memory()[0]} MB.")

    def scroll():
        for _ in range(8):
            shell(f"input swipe {width // 2} {int(height * .75)} {width // 2} {int(height * .3)} 150")
    note("Scrolling the shelf: " + frames(scroll, hz))
    settle(60 * slow)
    idle = cpu(20)
    note(f"Shelf open and untouched: {idle:.1f}% of one core, {memory()[0]} MB.")
    if idle > 5:
        fail("The shelf keeps working while nothing happens")
    books = set(listing("books"))
    if listing("arriving") or gone in books or "PDFBox1.tmp" in shell(f"ls {HOME}/cache"):
        fail("Leftovers of an interrupted import were not cleared")
    if late not in books or unknown not in books or len(books) != count + 1:
        fail("Clearing leftovers removed something else")
    note("Leftovers of an interrupted import, removal and reading session were cleared, and nothing else.")


PARTS = ("papers", "long", "listening", "shelf")


def stress(apk, parts, hz, width, height, count, slow):
    """[slow] stretches every limit, for an emulator without hardware acceleration."""
    shell("logcat -b all -c")
    print(adb("install", "-r", apk).strip())
    with tempfile.TemporaryDirectory() as temporary:
        folder = Path(temporary)
        made = folder / "papers"
        made.mkdir()
        expected = corpus(made)
        shell(f"am force-stop {APP}; pm clear {APP}")
        ids = push(sorted(made.iterdir())) if set(parts) - {"shelf"} else {}
        if "papers" in parts:
            papers(ids, expected, slow)
        if "long" in parts:
            long(ids, hz, width, height, slow)
        if "listening" in parts:
            listening(ids, slow)
        if "shelf" in parts:
            large(folder, hz, width, height, count, slow)
        shell(f"am force-stop {APP}; pm clear {APP}; rm -f " + " ".join("/sdcard/Download/" + name for name in expected))


def main():
    global where
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--seed", metavar="APK", help="Install this build on an emulator and stress it")
    parser.add_argument("--part", action="append", choices=PARTS, help="Run only this part of --seed. Repeat for more")
    parser.add_argument("--measure", action="store_true", help="Measure the document that is open now")
    parser.add_argument("--hz", type=int, default=60, help="Refresh rate, for frames Android gives no deadline")
    parser.add_argument("--turns", type=int, default=40, help="Pages to turn while measuring")
    parser.add_argument("--books", type=int, default=5000)
    parser.add_argument("--slow", type=float, default=1, help="Multiply the time limits, for an emulator without acceleration")
    args = parser.parse_args()
    emulator = shell("getprop ro.kernel.qemu").strip() == "1" or shell("getprop ro.boot.qemu").strip() == "1"
    where = "emulator, not a phone" if emulator else shell("getprop ro.product.model").strip() or "no device"
    where += ", Android " + shell("getprop ro.build.version.release").strip()
    width, height = map(int, re.findall(r"(\d+)x(\d+)", shell("wm size"))[-1])
    if args.seed:
        if not emulator:
            sys.exit("--seed replaces the library. It runs only on an emulator.")
        adb("root")
        time.sleep(3)
        adb("wait-for-device")
        shell("svc power stayon true; input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard")
        stress(args.seed, args.part or PARTS, args.hz, width, height, args.books, args.slow)
    elif args.measure:
        measure(args.hz, width, height, args.turns)
    else:
        parser.print_help()


if __name__ == "__main__":
    main()

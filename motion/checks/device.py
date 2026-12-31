"""Drive a release APK on a connected emulator: import, swipe, theme, speech, update and backup.

Usage: python3 checks/device.py Milton.apk [screenshots-folder] [older.apk]
An older APK signed with the same key is installed first and updated.
The emulator needs adb root. It uninstalls Milton
to test a restore, and otherwise touches only its test files. Never run it on a phone in use.
"""
import re
import subprocess
import sys
import time
import zipfile
import xml.etree.ElementTree as tree
from pathlib import Path

APP = "app.readmilton.study"
HERE = Path(__file__).parent
shots = Path(sys.argv[2]) if len(sys.argv) > 2 else None
older = sys.argv[3] if len(sys.argv) > 3 else None


def adb(*args, raw=False):
    out = subprocess.run(["adb", *args], capture_output=True, timeout=240)
    if out.returncode and b"error" in out.stderr:
        print("adb", *args[:3], out.stderr.decode(errors="replace").strip()[-300:], flush=True)
    return out.stdout if raw else out.stdout.decode(errors="replace")


def shell(text):
    return adb("shell", text)


def note(text):
    print("::notice title=Android check::" + text, flush=True)


def shot(name):
    if shots:
        shots.mkdir(parents=True, exist_ok=True)
        (shots / (name + ".png")).write_bytes(adb("exec-out", "screencap", "-p", raw=True))


def nodes():
    # Playback animates, and uiautomator can miss an idle moment.
    for _ in range(6):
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
    shot("failed")
    print(adb("devices", "-l"), shell("dumpsys activity activities | grep -m3 -i resumed"), flush=True)
    print("On screen:", [n.get("text") or n.get("content-desc") for n in nodes() if n.get("text") or n.get("content-desc")][:30])
    print(shell("logcat -d -t 400 | grep -iE 'milton|ActivityTaskManager|lowmemory' | tail -25"), flush=True)
    alive = shell("pidof " + APP).strip()
    crash = shell("logcat -d -b crash")[-600:]
    sys.exit(f"::error::Did not see {label or want} in {seconds}s. Process {alive or 'gone'}. {crash!r}")


def tap(want, seconds=20):
    box = re.findall(r"\d+", wait(want, seconds).get("bounds"))
    a, b, c, d = map(int, box)
    shell(f"input tap {(a + c) // 2} {(b + d) // 2}")


def send(path, kind):
    # Only a shell identity can pass on read access. Root cannot.
    name = Path(path).name
    adb("push", str(path), "/sdcard/Download/" + name)
    shell("content call --uri content://media --method scan_volume --arg external_primary")
    rows = shell("content query --uri content://media/external/file --projection _id:_display_name")
    ids = [re.search(r"_id=(\d+)", row).group(1) for row in rows.splitlines() if "=" + name in row]
    print(rows.count("Row:"), "files indexed,", name, ids, flush=True)
    said = shell(f"su 2000 am start -W -a android.intent.action.VIEW -d content://media/external/file/{ids[-1]} "
          f"-t {kind} --grant-read-uri-permission -n {APP}/.MainActivity 2>&1")
    print(said.strip()[-400:], flush=True)


def started():
    """The latest playback start in Android's history. A short clip can end between two polls."""
    lines = re.findall(r".*player piid:.*(?:state|event):started.*", shell("dumpsys audio"))
    return lines[-1].strip() if lines else ""


def clips():
    # Each recording may have a small file beside it that says where its sentences begin.
    return int(shell(f"ls /data/data/{APP}/cache/speech | grep -vc -e part -e pack -e '[.]s$'").strip() or 0)


adb("root")
time.sleep(3)
adb("wait-for-device")
width, height = map(int, re.search(r"(\d+)x(\d+)", shell("wm size")).groups())
mid = height // 2


def launch():
    shell(f"am start -W -n {APP}/.MainActivity")


def reach(want):
    """Tap a row in a sheet or on the settings page, scrolling to it first."""
    for _ in range(14):
        node = seen(want)
        # Android can list a row just past the edge, with an empty box. It is not on the screen yet.
        bottom = int(re.findall(r"\d+", node.get("bounds"))[3]) if node is not None else 0
        if bottom == 0 or bottom > height * .85:
            shell(f"input swipe {width // 2} {int(height * .82)} {width // 2} {int(height * .5)} 300")
            time.sleep(1)
        if bottom:
            break
    tap(want)


def field():
    """Tap the only text field on the screen, whatever hint it shows."""
    end = time.time() + 20
    while time.time() < end:
        for node in nodes():
            if node.get("class") == "android.widget.EditText":
                a, b, c, d = map(int, re.findall(r"\d+", node.get("bounds")))
                shell(f"input tap {(a + c) // 2} {(b + d) // 2}")
                time.sleep(1.5)
                return
    wait("^A text field$", 1)


def pick(name):
    """Choose a file in Android's picker. False if the picker ignored every automated touch,
    which says nothing about Milton."""
    wait(name, 40, "the file in Android's picker")
    time.sleep(3)
    for way in ("tap", "press", "thumbnail", "list", "keyboard"):
        node = seen(name)
        if node is None:
            return True
        a, b, c, d = map(int, re.findall(r"\d+", node.get("bounds")))
        x, y = (a + c) // 2, (b + d) // 2
        if way == "list" and seen("^List view$") is not None:
            tap("^List view$")
            time.sleep(2)
            tap(name)
        elif way == "keyboard":
            for _ in range(12):
                shell("input keyevent DPAD_DOWN")
                shell("input keyevent ENTER")
                time.sleep(1)
                if seen(name) is None:
                    break
        elif way == "press":
            shell(f"input swipe {x} {y} {x} {y} 90")
        else:
            shell(f"input tap {x} {y - (170 if way == 'thumbnail' else 0)}")
        time.sleep(4)
        if seen(name) is None:
            print("The picker accepted:", way, flush=True)
            return True
    return False


shell("cmd uimode night yes")
if older:
    # What an owner's update does: a book and a place saved by the last release must survive.
    print(adb("install", older).strip())
    send(HERE / "fixtures/paper.pdf", "application/pdf")
    wait(r"^\s*1\s*/\s*2$", 60, "the PDF in the older Milton")
    tap("^Next page$")
    wait(r"^\s*2\s*/\s*2$", 12, "page 2 in the older Milton")
    # An owner who already listens has the older voice unpacked. The new one must take over.
    before = started()
    tap("^Listen$")
    end = time.time() + 240
    while started() == before:
        if time.time() > end:
            sys.exit("::error::The older Milton made no sound")
        time.sleep(.5)
    tap("^Pause$")
    shell("input keyevent BACK; sleep 1; input keyevent HOME")
    time.sleep(2)
said = adb("install", "-r", sys.argv[1]).strip()
print(said)
if older:
    if "Success" not in said:
        sys.exit("::error::This build cannot update the older one")
    send(HERE / "fixtures/paper.pdf", "application/pdf")
    wait(r"^\s*2\s*/\s*2$", 60, "the saved page after the update")
    note("An update over the last release kept the book and its page.")
    before = started()
    tap("^Listen$")
    end = time.time() + 120
    while started() == before:
        if time.time() > end:
            sys.exit("::error::No speech after the update")
        time.sleep(.3)
    # Version 0.7 unpacked 160 MB of voice data that this one has no use for.
    end = time.time() + 30
    while "kokoro" in shell(f"ls /data/data/{APP}/no_backup"):
        if time.time() > end:
            sys.exit("::error::The older version's voice data is still on the phone")
        time.sleep(1)
    note("Speech started after the update, and the older voice data is gone.")
    # Everything from here on is what a new reader sees.
    shell(f"am force-stop {APP}; pm clear {APP}")
send(HERE / "fixtures/paper.pdf", "application/pdf")
wait(r"^\s*1\s*/\s*2$", 60, "the imported PDF")
shot("1-pdf-dark")
turns = 0
for i in range(6):
    ahead = i % 2 == 0
    a, b = (.83, .2) if ahead else (.2, .83)
    page = r"^\s*2\s*/\s*2$" if ahead else r"^\s*1\s*/\s*2$"
    shell(f"input swipe {int(width * a)} {mid} {int(width * b)} {mid} 120")
    end = time.time() + 6
    while seen(page) is None and time.time() < end:
        time.sleep(.5)
    if seen(page) is not None:
        turns += 1
        continue
    # A stalled emulator can drop one. Say so, and fail if it happens twice.
    shot(f"missed-{i}")
    print(f"::warning::Swipe {i + 1} turned no page", flush=True)
    if turns < i:
        sys.exit("::error::Two quick swipes turned no page")
    shell(f"input swipe {int(width * a)} {mid} {int(width * b)} {mid} 120")
    wait(page, 12, f"page turn {i + 1}")
tap("^Next page$")
wait(r"^\s*2\s*/\s*2$", 12, "page 2 after the right arrow")
tap("^Previous page$")
wait(r"^\s*1\s*/\s*2$", 12, "page 1 after the left arrow")
note(f"PDF opened from another app. {turns} of 6 quick swipes turned a page.")

before = started()
start = time.time()
tap("^Listen$")
first = None
while time.time() - start < 240:
    if started() != before:
        first = time.time() - start
        break
    time.sleep(.3)
shot("2-listening")
if first is None:
    said = [node.get("text") for node in nodes() if node.get("text")][-6:]
    log = shell("logcat -d -s Milton:W")[-500:]
    sys.exit(f"::error::No sound in 240s. {clips()} clips. {said} {log!r}")
time.sleep(45)
made = clips()
if made < 2 or not shell("pidof " + APP).strip():
    sys.exit(f"::error::Only {made} speech clips after playback began")
note(f"First sound after {first:.1f}s, including one-time setup. {made} recordings saved 45s later.")

# The screen goes dark. Speech must go on, and the lock screen must control it.
def service():
    return "isForeground=true" in shell(f"dumpsys activity services {APP}")


def session():
    parts = shell("dumpsys media_session").split("package=" + APP)
    found = re.search(r"state=PlaybackState \{state=(\w+)", parts[1]) if len(parts) > 1 else None
    return found.group(1) if found else "none"


shell("input keyevent KEYCODE_SLEEP")
time.sleep(4)
heard = set()
begin = time.time()
while time.time() - begin < 90:
    heard.add(started())
    time.sleep(1)
dark = "Awake" not in shell("dumpsys power | grep mWakefulness=")
if len(heard) < 3 or not service() or not dark:
    sys.exit(f"::error::Screen off: {len(heard)} recordings started, service {service()}, dark {dark}, session {session()}")
# Headsets reach the media session. `input keyevent` goes to the focused window instead, and a
# dark screen has none, so Android would report the app as not responding.
shell("cmd media_session dispatch pause")
time.sleep(3)
paused = started()
time.sleep(12)
if started() != paused or session() not in ("2", "PAUSED"):
    print(shell("logcat -d -b crash | tail -30"), shell("dumpsys media_session | grep -A20 'Sessions Stack'"),
          shell(f"dumpsys activity services {APP} | head -20"), flush=True)
    sys.exit(f"::error::A headset pause did not hold. Session {session()}, still {started() == paused}, process {shell('pidof ' + APP).strip()}")
shell("cmd media_session dispatch next")
end = time.time() + 60
while started() == paused and time.time() < end:
    time.sleep(1)
if started() == paused:
    sys.exit(f"::error::Next did not play from the dark screen. Session {session()}")
shell("input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard")
time.sleep(3)
note(f"With the screen off, {len(heard)} recordings started in 90s. Headset pause and next worked.")

# From here each part starts from the library or an open book and can fail on its own. One run then shows every problem.
problems = []


def library():
    """Back to the library, wherever the app is. One Back too many would leave it."""
    launch()
    for _ in range(7):
        if seen("^Settings$") is not None:
            return tap("^Library$")
        shell("input keyevent BACK")
        time.sleep(1.5)
    wait("^Settings$", 10, "the library")


def part(body):
    try:
        body()
    except SystemExit as problem:
        print(problem.code, flush=True)
        problems.append(body.__name__)
        shell(f"cmd statusbar collapse; am force-stop {APP}")
        try:
            library()
        except SystemExit as worse:
            sys.exit(worse.code)


def notification():
    # The same controls in the notification shade. Android's compact player shows the output
    # device, which Milton never does, and leaves out Stop.
    shell("cmd statusbar expand-notifications")
    wait("^Phone speaker$", 25, "the playback notification")
    time.sleep(2)  # The shade is still opening when its text first appears.
    shot("notification")
    tap("^Pause$")
    end = time.time() + 15
    while session() not in ("2", "PAUSED") and time.time() < end:
        time.sleep(1)
    if session() not in ("2", "PAUSED"):
        sys.exit(f"::error::Pause in the notification did nothing. Session {session()}")
    shell("cmd statusbar collapse")
    time.sleep(2)
    note("The playback notification appeared and its pause worked.")


part(notification)


def again():
    # On the shelf already if the part before this one failed.
    if seen("^Settings$") is None:
        shell("input keyevent BACK")
    else:
        send(HERE / "fixtures/paper.pdf", "application/pdf")
    wait("^Close book$", 20)
    before = started()
    start = time.time()
    tap("^Listen$")
    while started() == before:
        if time.time() - start > 60:
            sys.exit("::error::Saved speech did not play again")
        time.sleep(.1)
    note(f"Second listen started after {time.time() - start:.1f}s.")

    shell("input keyevent BACK; sleep 1; input keyevent BACK")


part(again)


def markdown():
    send(HERE / "fixtures/reading.md", "text/markdown")
    wait("Reading a research note", 40, "the Markdown title")
    shot("3-markdown")
    shell("cmd uimode night no; sleep 3")
    shot("4-markdown-light")
    shell("input keyevent BACK")
    wait("^Settings$", 20)
    shot("5-library-light")
    note("Markdown opened, and the theme followed Android without a restart.")


part(markdown)


def files():
    # A Word file and a saved web page, with a note that opens in place.
    word = Path("device-check.docx")
    with zipfile.ZipFile(word, "w") as z:
        ns = "xmlns:w='http://schemas.openxmlformats.org/wordprocessingml/2006/main'"
        z.writestr("word/document.xml", f"<w:document {ns}><w:body><w:p><w:pPr><w:pStyle w:val='Title'/></w:pPr><w:r><w:t>A Word file</w:t></w:r></w:p>"
                   "<w:p><w:r><w:t>Its first paragraph.</w:t></w:r></w:p></w:body></w:document>")
        z.writestr("word/styles.xml", f"<w:styles {ns}><w:style w:styleId='Title'><w:name w:val='Title'/></w:style></w:styles>")
    send(word, "application/vnd.openxmlformats-officedocument.wordprocessingml.document")
    word.unlink()
    wait("Its first paragraph", 40, "the Word file")
    shell("input keyevent BACK")
    send(HERE / "fixtures/page.html", "text/html")
    wait("Web pages open as books", 40, "the web page")
    shot("5b-web")
    note("A Word file and a saved web page opened.")
    shell("input keyevent BACK")


part(files)


def newer():
    # The formats new in 0.9.
    rtf = Path("device-check.rtf")
    rtf.write_text("{\\rtf1\\ansi{\\info{\\title A rich file}}\\pard Rich text opens too.\\par}")
    odt = Path("device-check.odt")
    with zipfile.ZipFile(odt, "w") as z:
        ns = " ".join(f"xmlns:{k}='urn:oasis:names:tc:opendocument:xmlns:{k}:1.0'" for k in ("office", "text"))
        z.writestr("content.xml", f"<office:document-content {ns}><office:body><office:text><text:p>An open document opens too.</text:p></office:text></office:body></office:document-content>")
    fb2 = Path("device-check.fb2")
    fb2.write_text("<?xml version='1.0' encoding='utf-8'?><FictionBook><body><section><p>A fiction book opens too.</p></section></body></FictionBook>")
    for path, kind, words in ((rtf, "text/rtf", "Rich text opens"), (odt, "application/vnd.oasis.opendocument.text", "An open document"),
                              (fb2, "application/x-fictionbook+xml", "A fiction book")):
        send(path, kind)
        path.unlink()
        wait(words, 40, path.name)
        shell("input keyevent BACK")
        wait("^Settings$", 20)
    note("RTF, OpenDocument and FictionBook files opened.")


part(newer)


def scan():
    # A scanned page has no text of its own. Finding a word in it means that the phone read the picture.
    send(HERE / "fixtures/scan.pdf", "application/pdf")
    wait(r"^\s*1\s*/\s*2$", 60, "the scanned PDF")
    start = time.time()
    tap("^Find text$")
    field()
    shell("input text harbor")
    wait("bench near the harbor", 90, "a word on the scanned page")
    shot("8-scan")
    note(f"A scanned page was read in {time.time() - start:.1f}s or less.")
    library()


part(scan)


def shelf():
    # Search above the covers, a collection that opens in place, and its end.
    tap("^Search$")
    field()
    shell("input text rich")
    wait("^Results$", 20)
    wait("^Options for A rich file$", 20, "the book that was searched for")
    shot("9-search")
    tap("^Close search$")
    wait("^More books$", 20)
    tap("^Options for ")
    reach("^Add to collection$")
    field()
    shell("input text Weekend")
    tap("^Create and add book$")
    tap("^Collections$")
    shot("10-collections")
    tap("^Weekend$")
    wait("^Delete collection$", 20, "the collection's own list")
    shot("11-collection")
    tap("^Options for ")
    reach("^Remove from .Weekend.$")
    wait("then Add to collection", 20, "the empty collection")
    tap("^Delete collection$")
    wait("Its books stay in Milton", 20)
    tap("^Delete collection$")
    time.sleep(1)
    if seen("^Weekend$") is not None:
        sys.exit("::error::The deleted collection is still there")
    tap("^Library$")
    note("Search, a collection, taking a book out of it and deleting it all worked.")


part(shelf)


def backup():
    # Back up, lose everything, and restore.
    tap("^Settings$")
    wait("^Link a folder$", 20, "the settings page")
    time.sleep(1)
    shot("12-settings")
    reach("^Back up library$")
    tap("(?i)^save$", 40)
    saved = wait(r"^Backed up \d+ books", 40, "the backup message").get("text")
    adb("uninstall", APP)
    print(adb("install", sys.argv[1]).strip())
    launch()
    tap("^Settings$", 60)
    reach("^Restore from a backup$")
    if pick("^Milton backup .*zip"):
        wait("^Options for (scan|device-check|A saved page|A rich file)$", 90, "the restored books")
        # The shelf is longer than the screen, so look for two of them by name.
        for word, title in (("research", "Reading a research note"), ("Word", "A Word file")):
            tap("^Search$")
            field()
            shell("input text " + word)
            wait("^Results$", 20)
            wait(f"^Options for {title}$", 20, "the restored " + title)
            tap("^Close search$")
            wait("^More books$", 20)
        shot("7-restored")
        note(f"{saved}. After an uninstall, a restore brought them back.")
    else:
        shot("7-picker")
        print("::warning title=Not checked::Restoring a backup. Android's picker ignored every automated touch.", flush=True)
        shell("input keyevent BACK")
        # The checks below need a current book.
        send(HERE / "fixtures/paper.pdf", "application/pdf")
        wait(r"^\s*1\s*/\s*2$", 60, "the PDF after the reinstall")


part(backup)


def shortcut():
    # The launcher shortcut and the home screen widget share this intent.
    shell("input keyevent HOME")
    shell(f"am force-stop {APP}")
    shell(f"am start -W -a {APP}.CONTINUE -n {APP}/.MainActivity")
    wait("^Close book$", 40, "the current book from the shortcut")
    providers = shell("dumpsys appwidget")
    if APP + ".ShelfWidget" not in providers and APP + "/.ShelfWidget" not in providers:
        sys.exit("::error::Android did not register the widget")
    if f"{APP}.CONTINUE" not in shell("dumpsys shortcut"):
        sys.exit("::error::Android did not register the shortcut")
    note("Continue reading opened the current book. The widget and shortcut are registered.")


part(shortcut)


if problems:
    sys.exit("::error::These parts failed: " + ", ".join(problems))

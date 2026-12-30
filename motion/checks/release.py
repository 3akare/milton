"""Release rules for a signed APK that verify_package.py does not cover. Run from motion/ after signing.

Usage: python3 checks/release.py Milton.apk [previous.apk]
"""
import os
from pathlib import Path
import re
import struct
import subprocess
import sys
import zipfile

# Losing this key means no installed copy can ever be updated again.
SIGNER = "5ee5efc911fc1f7b06fe7cbd17bd286f942dd2999468ff93e78b66990c8dfbc7"
PERMISSIONS = {
    "android.permission.FOREGROUND_SERVICE",
    "android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK",
    "android.permission.WAKE_LOCK",
    "app.readmilton.study.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
}
# The profile receiver comes with AndroidX and answers only the shell.
EXPORTED = {"app.readmilton.study.MainActivity": None,
            "androidx.profileinstaller.ProfileInstallReceiver": "android.permission.DUMP"}
NOTICES = ("Reading.txt", "Apache-2.0.txt", "PDFBox.txt", "BouncyCastle.txt", "OpenRAIL-M.txt", "ONNXRuntime.txt", "Junrar.txt",
           "SLF4J.txt", "jsoup.txt", "commonmark-java.txt", "Lucide-LICENSE", "newsreader-OFL.txt", "sourceserif4-OFL.txt")
problems = []


def check(ok, message):
    if not ok:
        problems.append(message)


def tool(name, *arguments):
    return subprocess.check_output([Path(os.environ["ANDROID_HOME"]) / "build-tools/35.0.0" / name, *arguments], text=True)


def signer(apk):
    return re.search(r"certificate SHA-256 digest: (\w+)", tool("apksigner", "verify", "--print-certs", apk))[1]


def code(apk):
    return int(re.search(r"versionCode='(\d+)'", tool("aapt", "dump", "badging", apk))[1])


def elements(tree):
    """Each manifest element as its name and attributes."""
    found = []
    for line in tree.splitlines():
        if element := re.match(r"\s*E: (\S+)", line):
            found.append((element[1], {}))
        elif value := re.match(r"\s*A: (?:android:)?(\w+)(?:\(0x\w+\))?=(?:\"([^\"]*)\"|(?:\(type 0x\w+\))?(\S+))", line):
            found[-1][1][value[1]] = value[2] if value[2] is not None else value[3]
    return found


def page_size(elf):
    """The smallest alignment of a loaded part of a 64-bit library."""
    start, = struct.unpack_from("<Q", elf, 32)
    size, count = struct.unpack_from("<HH", elf, 54)
    parts = [struct.unpack_from("<IIQQQQQQ", elf, start + size * i) for i in range(count)]
    return min(part[7] for part in parts if part[0] == 1)


apk = sys.argv[1]
manifest = elements(tool("aapt", "dump", "xmltree", apk, "AndroidManifest.xml"))
app, = [a for kind, a in manifest if kind == "application"]
asked = {a["name"] for kind, a in manifest if kind.startswith("uses-permission")}
check(asked == PERMISSIONS, f"Permissions changed. Update the privacy statement too: {sorted(asked ^ PERMISSIONS)}")
doors = {a["name"]: a.get("permission") for kind, a in manifest
         if kind in ("activity", "activity-alias", "service", "receiver", "provider") and a.get("exported") == "0xffffffff"}
check(doors == EXPORTED, f"Other apps can reach {doors}")
check(app.get("allowBackup") == "0x0" and "dataExtractionRules" in app, "Backup rules changed")
for flag in ("debuggable", "testOnly", "usesCleartextTraffic"):
    check(app.get(flag, "0x0") == "0x0", f"{flag} is on")

with zipfile.ZipFile(apk) as z:
    names = z.namelist()
    libraries = {}
    for name in names:
        if match := re.fullmatch(r"lib/([^/]+)/([^/]+)", name):
            libraries.setdefault(match[1], set()).add(match[2])
            data = z.read(name)
            if match[1] in ("arm64-v8a", "x86_64"):
                check(page_size(data) >= 16384, f"{name} cannot load on phones with 16 KB pages")
            check(b"espeak-ng-data" not in data, f"{name} contains eSpeak NG, which is GPL-3.0")
    check(set(libraries) == {"arm64-v8a", "armeabi-v7a", "x86", "x86_64"}, f"Processors: {sorted(libraries)}")
    check(len({frozenset(v) for v in libraries.values()}) == 1, f"Some processors lack a library: {libraries}")
    check(not [n for n in names if "espeak" in n.lower() or n == "assets/quick.zip" or "GPL" in n], "GPL material in the APK")
    for notice in NOTICES:
        check("assets/notices/" + notice in names, f"Missing notice: {notice}")
    shrunk = re.search(rb'~~R8\{[^}]*"pg-map-id":"(\w+)"', b"".join(z.read(n) for n in names if re.fullmatch(r"classes\d*\.dex", n)))
    check(shrunk, "R8 did not process this build")

mapping = Path("build/outputs/mapping/release/mapping.txt")
if shrunk and mapping.is_file() and f"pg_map_id: {shrunk[1].decode()}" in mapping.read_text()[:2000]:
    print("Keep", mapping, "with this APK. Crash reports cannot be read without it.")
if signer(apk) != SIGNER:
    print("Temporary key. This APK cannot update a published Milton.")
elif len(sys.argv) > 2:
    check(signer(sys.argv[2]) == SIGNER, "The previous APK has another signer, so it cannot be updated")
    check(code(apk) > code(sys.argv[2]), "versionCode must rise, or Android refuses the update")

if problems:
    raise SystemExit("\n".join(problems))
print("Permissions, exported parts, backup rules, page size, licences and shrinking passed.")

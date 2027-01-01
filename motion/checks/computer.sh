#!/bin/bash
# Installs the packaged app on the machine this runs on, opens a PDF with it the way a double click does, and checks
# that the book arrives in the library and the app stays open. Leaves a picture of the screen in build/trial, and a
# small copy of it in the log.
set -euo pipefail
cd "$(dirname "$0")/.."
export MILTON_HOME="$PWD/build/installed"
mkdir -p "$MILTON_HOME" build/trial
book="$PWD/checks/fixtures/paper.pdf"
packages=build/compose/binaries/main
case "$1" in
  Windows)
    MILTON_HOME=$(cygpath -w "$MILTON_HOME")
    timeout 240 msiexec //i "$(cygpath -w "$(ls $packages/msi/*.msi)")" //qn //l*v build\\install.log || { tail -40 build/install.log | tr -d '\0'; exit 1; }
    app="$LOCALAPPDATA/Milton/Milton.exe"
    ls -l "$app"
    "$app" "$(cygpath -w "$book")" > build/app.log 2>&1 &
    shot(){ timeout 60 powershell -NoProfile -Command '
      Add-Type -AssemblyName System.Windows.Forms,System.Drawing
      $b=[System.Windows.Forms.Screen]::PrimaryScreen.Bounds
      $i=New-Object System.Drawing.Bitmap $b.Width,$b.Height
      [System.Drawing.Graphics]::FromImage($i).CopyFromScreen(0,0,0,0,$i.Size)
      $i.Save("build\trial\installed.jpg",[System.Drawing.Imaging.ImageFormat]::Jpeg)'; }
    alive(){ tasklist | grep -qi '^Milton.exe'; }
    # Windows keeps a step open until every program it started has gone.
    trap 'taskkill //F //IM Milton.exe >/dev/null 2>&1 || true' EXIT ;;
  Mac)
    hdiutil attach -nobrowse -quiet -mountpoint build/disk $packages/dmg/*.dmg
    cp -R build/disk/Milton.app /Applications/
    hdiutil detach -quiet build/disk
    codesign --verify --deep --strict /Applications/Milton.app && echo "The signature is whole"
    open --stdout "$PWD/build/app.log" --stderr "$PWD/build/app.log" --env MILTON_HOME="$MILTON_HOME" -a /Applications/Milton.app "$book"
    shot(){ screencapture -x -t jpg build/trial/installed.jpg && sips -Z 1300 build/trial/installed.jpg >/dev/null; }
    alive(){ pgrep -f Milton.app/Contents/MacOS/Milton >/dev/null; } ;;
  Linux)
    # Every desktop has this folder for its menu. This machine has no desktop.
    sudo mkdir -p /usr/share/desktop-directories
    sudo apt-get install -yq "$PWD"/$(ls $packages/deb/*.deb)
    Xvfb :88 -screen 0 1280x860x24 >/dev/null 2>&1 &
    export DISPLAY=:88
    sleep 2
    /opt/milton/bin/Milton "$book" > build/app.log 2>&1 &
    shot(){ import -window root build/trial/installed.jpg; }
    alive(){ pgrep -f /opt/milton/bin/Milton >/dev/null; } ;;
esac
for _ in $(seq 60); do
  [ -n "$(ls "$MILTON_HOME/books" 2>/dev/null)" ] && break
  sleep 1
done
sleep 6
shot || echo "No picture of the screen on this machine"
echo "--- what the app said"; head -40 build/app.log || true
if [ -f build/trial/installed.jpg ]; then
  echo "--- picture"; base64 < build/trial/installed.jpg | tr -d '\r\n' | fold -w 4000; echo; echo "--- end"
fi
alive || { echo "Milton closed by itself"; exit 1; }
ls "$MILTON_HOME/books" | grep -q pdf || { echo "The book did not arrive"; exit 1; }
echo "$1: installed, opened a book, still open"

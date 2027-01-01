#!/bin/bash
# Installs the packaged app on the machine this runs on and opens it. Then it opens a PDF with it the way a double
# click does, and checks that the book arrives in the library and the app stays open. Leaves pictures of both screens in
# build/trial, and small copies of them in the log.
set -euo pipefail
cd "$(dirname "$0")/.."
export MILTON_HOME="$PWD/build/installed"
mkdir -p "$MILTON_HOME" build/trial
book="$PWD/checks/fixtures/paper.pdf"
packages=build/compose/binaries/main
case "$1" in
  Windows)
    MILTON_HOME=$(cygpath -w "$MILTON_HOME")
    package=$(cygpath -w "$(ls "$PWD"/$packages/msi/*.msi)"); log=$(cygpath -w "$PWD/build/install.log")
    timeout 300 powershell -NoProfile -Command "\$p=Start-Process msiexec.exe -Wait -PassThru -ArgumentList '/i','\"$package\"','/qn','/norestart','/l*v','\"$log\"'; exit \$p.ExitCode" ||
      { echo "The installer said $?"; tail -60 build/install.log | tr -d '\0\r'; exit 1; }
    app="$LOCALAPPDATA/Milton/Milton.exe"
    ls -l "$app" || { find "$LOCALAPPDATA" "/c/Program Files" -maxdepth 3 -iname 'Milton*'; exit 1; }
    start(){ "$app" ${1:+"$(cygpath -w "$1")"} >> build/app.log 2>&1 & }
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
    start(){ open --stdout "$PWD/build/app.log" --stderr "$PWD/build/app.log" --env MILTON_HOME="$MILTON_HOME" -a /Applications/Milton.app "$@"; }
    shot(){ screencapture -x -t jpg build/trial/installed.jpg && sips -Z 1300 -s formatOptions 55 build/trial/installed.jpg >/dev/null; }
    alive(){ pgrep -f Milton.app/Contents/MacOS/Milton >/dev/null; } ;;
  Linux)
    # Every desktop has this folder for its menu. This machine has no desktop.
    sudo mkdir -p /usr/share/desktop-directories
    sudo apt-get install -yq "$PWD"/$(ls $packages/deb/*.deb)
    Xvfb :88 -screen 0 1280x860x24 >/dev/null 2>&1 &
    export DISPLAY=:88
    sleep 2
    start(){ /opt/milton/bin/Milton "$@" >> build/app.log 2>&1 & }
    shot(){ import -window root build/trial/installed.jpg; }
    alive(){ pgrep -f /opt/milton/bin/Milton >/dev/null; } ;;
esac
picture(){
  shot || { echo "No picture of the screen on this machine"; return 0; }
  mv build/trial/installed.jpg "build/trial/$1.jpg"
  echo "--- $1"; base64 < "build/trial/$1.jpg" | tr -d '\r\n' | fold -w 4000; echo; echo "--- end $1"
}
start
sleep 20
picture library
start "$book"
for _ in $(seq 60); do
  [ -n "$(ls "$MILTON_HOME/books" 2>/dev/null)" ] && break
  sleep 1
done
sleep 6
picture book
echo "--- what the app said"; head -40 build/app.log || true
if [ -f build/trial/folder.png ]; then
  powershell -NoProfile -Command "Add-Type -AssemblyName System.Drawing; [System.Drawing.Image]::FromFile((Resolve-Path build/trial/folder.png)).Save('build/trial/folder.jpg',[System.Drawing.Imaging.ImageFormat]::Jpeg)"
  echo "--- folder"; base64 < build/trial/folder.jpg | tr -d '\r\n' | fold -w 4000; echo; echo "--- end folder"
fi
alive || { echo "Milton closed by itself"; exit 1; }
ls "$MILTON_HOME/books" | grep -q pdf || { echo "The book did not arrive"; exit 1; }
echo "$1: installed, opened a book, still open"

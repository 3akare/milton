#!/bin/bash
# Start an accelerated Android emulator on a GitHub runner and wait for it.
set -e
sudo chmod 666 /dev/kvm
# The two tools disagree about the default when XDG_CONFIG_HOME is set.
export ANDROID_AVD_HOME="$HOME/.android/avd"
mkdir -p "$ANDROID_AVD_HOME"
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
# The Android 14 image took the emulator down when the reader opened.
image="system-images;android-30;google_apis;x86_64"
yes | sdkmanager --licenses >/dev/null || true
sdkmanager emulator platform-tools "$image" >/dev/null
echo no | avdmanager create avd -n milton -k "$image" -d pixel_6 --force
nohup emulator -avd milton -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect -memory 3072 -cores 4 >emulator.log 2>&1 &
timeout 300 adb wait-for-device shell 'while [ -z "$(getprop sys.boot_completed)" ]; do sleep 2; done' || { tail -40 emulator.log; exit 1; }
adb shell svc power stayon true
adb shell wm dismiss-keyguard
echo "$ANDROID_HOME/platform-tools" >> "$GITHUB_PATH"

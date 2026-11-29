#!/usr/bin/env bash
# Opens the app on the emulator and prints what is on screen (UI text + crashes) to the log.
set -u
APK="$1"
PKG=com.upitracker.app

adb install -r "$APK"
adb logcat -c

dump_screen() {
  local label="$1"
  sleep 6
  echo "===== SCREEN: $label ====="
  adb exec-out uiautomator dump /dev/tty 2>/dev/null \
    | grep -o -E '(text|content-desc)="[^"]+"' | sed 's/^/  /' || echo "  (uiautomator dump failed)"
  adb exec-out screencap -p > "screens/$label.png"
}

mkdir -p screens
adb shell cmd uimode night no
adb shell am start -W -n "$PKG/.MainActivity"
dump_screen home-light

adb shell am force-stop "$PKG"
adb shell cmd uimode night yes
adb shell am start -W -n "$PKG/.MainActivity"
dump_screen home-dark

echo "===== CRASHES / ERRORS ====="
adb logcat -d | grep -E "AndroidRuntime|FATAL|Exception|upitracker" | head -80 || true
adb logcat -d > screens/logcat.txt

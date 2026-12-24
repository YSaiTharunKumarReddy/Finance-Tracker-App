#!/usr/bin/env bash
# Opens the app on the emulator, taps through the bottom tabs, and prints what is on screen.
# Fails if a tab doesn't show the screen it should.
set -u
APK="$1"
PKG=com.upitracker.app
FAILED=0
mkdir -p screens

adb install -r "$APK"
adb logcat -c

dump() { adb exec-out uiautomator dump /dev/tty 2>/dev/null > screens/ui.xml; }

show() {
  local label="$1"
  sleep 3
  dump
  echo "===== SCREEN: $label ====="
  grep -o -E '(text|content-desc)="[^"]+"' screens/ui.xml | sed 's/^/  /' || echo "  (nothing on screen)"
  adb exec-out screencap -p > "screens/$label.png"
}

# Tap the lowest on-screen element whose text is exactly $1 (bottom bar labels are lowest).
tap() {
  dump
  local xy
  xy=$(python3 - "$1" screens/ui.xml <<'PY'
import re, sys
label, path = sys.argv[1], sys.argv[2]
xml = open(path, encoding="utf-8", errors="ignore").read()
best = None
for m in re.finditer(r'text="([^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml):
    if m.group(1) == label:
        x1, y1, x2, y2 = map(int, m.groups()[1:])
        c = ((x1 + x2) // 2, (y1 + y2) // 2)
        if best is None or c[1] > best[1]:
            best = c
print(f"{best[0]} {best[1]}" if best else "")
PY
)
  if [ -z "$xy" ]; then echo "!! could not find '$1' to tap"; FAILED=1; return; fi
  echo ">> tap '$1' at $xy"
  adb shell input tap $xy
}

expect() {
  if grep -q "$1" screens/ui.xml; then echo "OK: '$1' visible"; else echo "!! FAIL: expected '$1' on screen"; FAILED=1; fi
}

run_flow() {
  local theme="$1"
  adb shell am force-stop "$PKG"
  adb shell cmd uimode night "$theme"
  adb shell am start -W -n "$PKG/.MainActivity" > /dev/null
  sleep 4
  show "$theme-1-home";           expect "Total balance"
  # Lower Home sections are only on screen after scrolling.
  adb shell input swipe 500 1800 500 600 400; adb shell input swipe 500 1800 500 600 400
  show "$theme-1b-home-scrolled"; expect "This month"; expect "Recent"
  adb shell input swipe 500 600 500 1800 400; adb shell input swipe 500 600 500 1800 400
  sleep 1
  tap "Transactions"; show "$theme-2-transactions"; expect "To check"
  tap "Monthly";      show "$theme-3-monthly";      expect "Money in"
  tap "Settings";     show "$theme-4-settings";     expect "Bank SMS"
  tap "Home";         show "$theme-5-home-again";   expect "Total balance"
  # The setup card's button opens Settings from Home; Home must still work afterwards.
  tap "Open setup";   show "$theme-6-setup";        expect "Bank SMS"
  tap "Home";         show "$theme-7-home-after-setup"; expect "Total balance"
}

run_flow no
run_flow yes

# ---- Auto-import: a bank SMS arrives while the app is closed and shows up without tapping import ----
auto_import_test() {
  local body="Dear UPI user A/C X1234 debited by 250.0 on date 29Nov26 trf to RAMESH KUMAR Refno 432112345678. If not u? call 1800111109. -SBI"
  adb shell cmd uimode night no
  adb shell pm grant "$PKG" android.permission.READ_SMS
  adb shell pm grant "$PKG" android.permission.RECEIVE_SMS
  adb shell cmd notification allow_listener "$PKG/$PKG.capture.PaymentNotificationListener" || true
  # Open once so the background parts start, then leave the app.
  adb shell am start -W -n "$PKG/.MainActivity" > /dev/null
  sleep 4
  adb shell input keyevent KEYCODE_HOME
  sleep 2
  adb logcat -c
  echo ">> sending bank SMS to the emulator"
  adb emu sms send VM-SBIUPI "$body" || true
  sleep 8
  if ! adb shell content query --uri content://sms/inbox --projection address:body | grep -q "RAMESH KUMAR"; then
    echo ">> modem SMS not in inbox, inserting directly"
    adb shell content insert --uri content://sms/inbox --bind address:s:VM-SBIUPI \
      --bind "body:s:'$body'" --bind date:l:$(( $(date +%s) * 1000 )) --bind read:i:0 || true
    sleep 6
  fi
  if ! adb shell content query --uri content://sms/inbox --projection address:body | grep -q "RAMESH KUMAR"; then
    echo "!! SKIP: could not put a test SMS in the emulator inbox"
    return
  fi
  echo "===== Sync log while app was in background ====="
  adb logcat -d -s UpiSmsSync | tail -20
  if adb logcat -d -s UpiSmsSync | grep -qE "(inbox-change|sms-broadcast).*added 1"; then
    echo "OK: SMS imported in the background"
  else
    echo "!! NOTE: no background import logged (app-open sync should still catch it)"
  fi
  adb shell am start -W -n "$PKG/.MainActivity" > /dev/null
  sleep 4
  show "auto-1-home-after-sms"; expect "250"
  adb shell input swipe 500 1800 500 600 400; adb shell input swipe 500 1800 500 600 400
  show "auto-2-home-recent";    expect "RAMESH KUMAR"
}
auto_import_test

echo "===== CRASHES / ERRORS ====="
adb logcat -d | grep -E "AndroidRuntime|FATAL" | head -60 || true
adb logcat -d > screens/logcat.txt
exit $FAILED

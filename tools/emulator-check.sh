#!/usr/bin/env bash
set -euo pipefail
case "${1:?app or wear}" in
    app) package=com.velaris.app.plus; activity=com.example.MainActivity ;;
    wear) package=com.velaris.wear; activity=com.velaris.wear.MainActivity ;;
    *) exit 2 ;;
esac
mkdir -p evidence
trap 'adb logcat -d -b crash > evidence/crash.log || true' EXIT
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb install -r "apk/$1-debug.apk"
adb shell am start -W -S -n "$package/$activity" | tee evidence/start.txt
grep -q 'Status: ok' evidence/start.txt
for attempt in {1..15}; do
    adb shell uiautomator dump /sdcard/window.xml >/dev/null || true
    if adb exec-out cat /sdcard/window.xml > evidence/window.xml &&
        grep -Fq "package=\"$package\"" evidence/window.xml; then
        break
    fi
    sleep 1
done
adb exec-out screencap -p > evidence/home.png
grep -Fq "package=\"$package\"" evidence/window.xml
adb shell input keyevent KEYCODE_HOME
adb shell am start -W -n "$package/$activity"
sleep 2
adb exec-out screencap -p > evidence/resumed.png
adb shell pidof "$package"
test -s evidence/home.png && test -s evidence/resumed.png

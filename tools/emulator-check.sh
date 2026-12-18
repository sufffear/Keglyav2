#!/usr/bin/env bash
set -euo pipefail
case "${1:?app or wear}" in
    app) package=com.velaris.app.plus; activity=com.example.MainActivity ;;
    wear) package=com.velaris.wear; activity=com.velaris.wear.MainActivity ;;
    *) exit 2 ;;
esac
mkdir -p evidence
trap 'adb logcat -d -b crash > evidence/crash.log || true' EXIT
if [[ $1 == wear ]]; then
    # The Wear charging screen takes focus over the activity on AC power.
    adb shell dumpsys battery unplug
    adb shell dumpsys battery set level 90
else
    adb shell svc power stayon true
fi
adb shell settings put system screen_off_timeout 600000
adb shell settings put secure user_setup_complete 1
adb shell settings put global device_provisioned 1
adb install -r "apk/$1-debug.apk"

capture() {
    local name=$1
    adb shell input keyevent KEYCODE_WAKEUP
    adb shell wm dismiss-keyguard
    adb shell am start -W -n "$package/$activity" | tee "evidence/$name.txt"
    grep -q 'Status: ok' "evidence/$name.txt"
    for attempt in {1..10}; do
        sleep 1
        adb shell dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' || true
        if adb shell uiautomator dump /sdcard/window.xml &&
           adb exec-out cat /sdcard/window.xml > "evidence/$name.xml" &&
           grep -Fq "package=\"$package\"" "evidence/$name.xml"; then
            adb exec-out screencap -p > "evidence/$name.png"
            test -s "evidence/$name.png"
            return
        fi
        grep -o 'package="[^"]*"' "evidence/$name.xml" | sort -u || true
        if [[ $1 == home && $package == com.velaris.wear && $attempt == 2 ]]; then
            # A fresh watch image can put the system tutorial above the activity.
            adb shell input keyevent KEYCODE_BACK
            adb shell input keyevent KEYCODE_HOME
            sleep 2
            adb shell am start -W -n "$package/$activity"
        fi
    done
    adb exec-out screencap -p > evidence/failure.png
    return 1
}
capture home
adb shell input keyevent KEYCODE_HOME
sleep 1
capture resumed
adb shell pidof "$package"

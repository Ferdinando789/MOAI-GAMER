#!/usr/bin/env bash
set -euo pipefail
package=com.infomak.pspsmoke
component="$package/com.infomak.moailite.PspSmokeActivity"
trace=/tmp/ppsspp-smoke.log
wait_for_psp() {
    local expected=$1
    for attempt in {1..35}; do
        adb logcat -d > "$trace"
        if grep -Eq 'PspSmoke.*BOOT_FAILED|FATAL EXCEPTION.*|Fatal signal [0-9]+' "$trace"; then
            rg -A 30 'PspSmoke.*BOOT_FAILED|FATAL EXCEPTION|Fatal signal' "$trace"
            return 1
        fi
        if grep -Fq "$expected" "$trace"             && grep -Fq 'NativeApp.init()' "$trace"             && adb shell dumpsys SurfaceFlinger --list | grep -F 'SurfaceView' | grep -F 'PpssppActivity'; then
            return 0
        fi
        sleep 4
    done
    tail -80 "$trace"
    return 1
}

adb install -t smoke/app/build/outputs/apk/debug/app-debug.apk
adb shell wm size 1280x720
adb shell input keyevent 82
adb logcat -c
adb shell am start -n "$component"
wait_for_psp RUNTIME_DOWNLOADED
adb exec-out screencap -p > /tmp/ppsspp-smoke.first.png
cp "$trace" /tmp/ppsspp-smoke.download.log

adb shell am force-stop "$package"
adb shell svc wifi disable
adb shell svc data disable
adb logcat -c
adb shell am start -n "$component" --ez reuse true
wait_for_psp RUNTIME_REUSED
adb exec-out screencap -p > /tmp/ppsspp-smoke.reuse.png

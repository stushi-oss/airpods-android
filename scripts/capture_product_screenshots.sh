#!/usr/bin/env bash
set -euo pipefail

ADB="${ADB:-$HOME/Library/Android/sdk/platform-tools/adb}"
PACKAGE="app.airpodsandroid.manager.debug"
ACTIVITY="app.airpodsandroid.manager.MainActivity"
OUT_DIR="${OUT_DIR:-docs/product/public-v1}"

"$ADB" shell pm grant "$PACKAGE" android.permission.BLUETOOTH_CONNECT >/dev/null 2>&1 || true
mkdir -p "$OUT_DIR"

restore() {
    "$ADB" shell wm size reset >/dev/null 2>&1 || true
    "$ADB" shell wm density reset >/dev/null 2>&1 || true
    "$ADB" shell am start -S -n "$PACKAGE/$ACTIVITY" >/dev/null 2>&1 || true
}
trap restore EXIT

capture() {
    local layout="$1"
    local output="$2"
    "$ADB" shell am start -S -n "$PACKAGE/$ACTIVITY" --es layout "$layout" >/dev/null
    sleep 1
    "$ADB" shell input keyevent KEYCODE_WAKEUP >/dev/null
    "$ADB" shell wm dismiss-keyguard >/dev/null 2>&1 || true
    # A harmless touch on the status-bar edge dismisses the emulator's idle
    # dimming layer before the product pixels are captured.
    "$ADB" shell input tap 8 8 >/dev/null
    sleep "${CAPTURE_DELAY:-2}"
    "$ADB" exec-out screencap -p > "$OUT_DIR/$output"
}

# The ordinary AVD has no AirPods or other bonded audio devices. These images
# therefore document real permission, adapter and speaker-route states only.
"$ADB" shell wm size 1080x2400
"$ADB" shell wm density 420
capture compact compact-empty.png

"$ADB" shell wm size 2100x1680
"$ADB" shell wm density 420
capture expanded expanded-empty.png
capture tabletop tabletop-emulated.png

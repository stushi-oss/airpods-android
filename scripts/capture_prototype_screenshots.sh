#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT_DIR"

ANDROID_HOME="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
ADB_BIN="$ANDROID_HOME/platform-tools/adb"
APK="$ROOT_DIR/app/build/outputs/apk/debug/lilt-prototype-debug.apk"
OUT_DIR="$ROOT_DIR/docs/design/prototype-v1"
PACKAGE="app.airpodsandroid.manager.debug"
ACTIVITY="$PACKAGE/app.airpodsandroid.manager.MainActivity"
WAIT_SECONDS="${CAPTURE_DELAY:-6}"

if [[ ! -x "$ADB_BIN" ]]; then
    echo "未找到 adb：$ADB_BIN" >&2
    exit 1
fi

adb_run() {
    if [[ -n "${ANDROID_SERIAL:-}" ]]; then
        "$ADB_BIN" -s "$ANDROID_SERIAL" "$@"
    else
        "$ADB_BIN" "$@"
    fi
}

adb_run get-state >/dev/null
mkdir -p "$OUT_DIR"

if [[ "${SKIP_BUILD:-0}" != "1" ]]; then
    export ANDROID_HOME
    ./gradlew --no-daemon assembleDebug
fi

ORIGINAL_FONT_SCALE="$(adb_run shell settings get system font_scale | tr -d '\r')"
ORIGINAL_ACCELEROMETER="$(adb_run shell settings get system accelerometer_rotation | tr -d '\r')"
ORIGINAL_ROTATION="$(adb_run shell settings get system user_rotation | tr -d '\r')"
[[ "$ORIGINAL_FONT_SCALE" == "null" ]] && ORIGINAL_FONT_SCALE=1.0
[[ "$ORIGINAL_ACCELEROMETER" == "null" ]] && ORIGINAL_ACCELEROMETER=0
[[ "$ORIGINAL_ROTATION" == "null" ]] && ORIGINAL_ROTATION=0

restore_device() {
    adb_run shell wm size reset >/dev/null 2>&1 || true
    adb_run shell wm density reset >/dev/null 2>&1 || true
    adb_run shell settings put system font_scale "$ORIGINAL_FONT_SCALE" >/dev/null 2>&1 || true
    adb_run shell settings put system accelerometer_rotation "$ORIGINAL_ACCELEROMETER" >/dev/null 2>&1 || true
    adb_run shell settings put system user_rotation "$ORIGINAL_ROTATION" >/dev/null 2>&1 || true
}
trap restore_device EXIT

adb_run install -r "$APK" >/dev/null
adb_run shell settings put system accelerometer_rotation 0
adb_run shell settings put system font_scale 1.0
adb_run shell wm density 420

capture() {
    local file="$1"
    local width="$2"
    local height="$3"
    local rotation="$4"
    local preview="$5"

    adb_run shell settings put system user_rotation "$rotation"
    adb_run shell wm size "${width}x${height}"
    adb_run shell wm density 420
    adb_run shell am force-stop "$PACKAGE"
    adb_run shell am start -W -S -n "$ACTIVITY" --es preview "$preview" >/dev/null
    sleep "$WAIT_SECONDS"
    adb_run exec-out screencap -p > "$OUT_DIR/$file"
    echo "已保存 $OUT_DIR/$file"
}

# 普通非折叠 AVD/手机上的真实 Compose 渲染；窗口尺寸与密度由脚本临时设定。
capture compact.png 945 2100 0 compact
capture expanded.png 1680 2100 1 expanded
capture tabletop-preview.png 1680 2100 1 tabletop

restore_device
trap - EXIT
echo "设备窗口与字体设置已恢复。tabletop-preview.png 是可替换预览形态，不是折叠真机截图。"

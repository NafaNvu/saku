#!/usr/bin/env bash
# Runs on a booted emulator: UI tests, then a launch check of the minified build.
set -euo pipefail
cd "$(dirname "$0")/../android"
gradle :app:connectedDebugAndroidTest --stacktrace
apk=app/build/outputs/apk/release-emulator.apk
adb uninstall nafa.nekolabs.saku || true
adb install "$apk"
adb logcat -c
adb shell am start -W -n nafa.nekolabs.saku/.MainActivity
sleep 8
adb shell uiautomator dump /sdcard/ui.xml >/dev/null
if ! adb shell cat /sdcard/ui.xml | grep -q 'Rust core'; then
  adb logcat -d | grep -E 'AndroidRuntime|nekolabs|jna' | tail -60
  echo "minified build did not reach the Rust core" >&2
  exit 1
fi
echo "minified build launched and loaded the Rust core"

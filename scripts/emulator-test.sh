#!/usr/bin/env bash
# Runs on a booted emulator: UI tests, then a launch check of the minified build.
set -euo pipefail
cd "$(dirname "$0")/../android"
if ! gradle :app:connectedDebugAndroidTest; then
  # The HTML report cannot be read from the log, so print the failures here.
  find app/build -path '*androidTest-results*' -name '*.xml' -exec grep -A14 '<failure' {} + | head -80
  adb logcat -d | grep -E ' E SAKU |AndroidRuntime|UnsatisfiedLink|Caused by' | head -60
  exit 1
fi
apk=app/build/outputs/apk/release-emulator.apk
adb uninstall nafa.nekolabs.saku || true
adb install "$apk"
adb logcat -c || true # "failed to clear" is common on old images
adb shell am start -W -n nafa.nekolabs.saku/.MainActivity
sleep 8
adb shell uiautomator dump /sdcard/ui.xml >/dev/null
if ! adb shell cat /sdcard/ui.xml | grep -q 'Rust core'; then
  adb logcat -d | grep -E 'AndroidRuntime|nekolabs|jna' | tail -60
  echo "minified build did not reach the Rust core" >&2
  exit 1
fi
echo "minified build launched and loaded the Rust core"

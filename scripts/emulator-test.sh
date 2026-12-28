#!/usr/bin/env bash
# Runs on a booted emulator: UI tests with the network off, then checks and measurements of the
# minified build. Pass "large-font" to also run the tests with enlarged text.
set -euo pipefail
cd "$(dirname "$0")/../android"
pkg=nafa.nekolabs.saku

run_tests() {
  if ! gradle :app:connectedDebugAndroidTest "$@"; then
    # The HTML report cannot be read from the log, so print the failures here.
    find app/build -path '*androidTest-results*' -name '*.xml' -exec grep -A14 '<failure' {} + | head -80
    adb logcat -d | grep -E ' E SAKU |AndroidRuntime|UnsatisfiedLink|Caused by' | head -60
    exit 1
  fi
}

# Everything must work offline; the network tests use loopback only.
adb shell svc wifi disable || true
adb shell svc data disable || true
run_tests
echo "tests passed with wifi and mobile data off"

if [ "${1:-}" = large-font ]; then
  adb shell settings put system font_scale 1.5
  run_tests --rerun
  echo "tests passed with font scale 1.5"
  adb shell settings put system font_scale 1.0
fi

apk=app/build/outputs/apk/release-emulator.apk
adb uninstall $pkg || true
adb install "$apk"
adb logcat -c || true # "failed to clear" is common on old images

echo "--- cold start, minified build (ms) ---"
for _ in 1 2 3 4 5; do
  adb shell am force-stop $pkg
  adb shell am start -W -n $pkg/.MainActivity | grep TotalTime
  sleep 3
done
sleep 5
adb shell uiautomator dump /sdcard/ui.xml >/dev/null
# The core status is at the end of the home list, so check a value that needs the core instead.
if ! adb shell cat /sdcard/ui.xml | grep -q 'Tidak ada tenggat'; then
  adb logcat -d | grep -E 'AndroidRuntime|nekolabs|jna' | tail -60
  echo "minified build did not reach the Rust core" >&2
  exit 1
fi
echo "minified build launched and loaded the Rust core"
echo "--- memory ---"
adb shell dumpsys meminfo $pkg | grep -E 'TOTAL|Native Heap|Dalvik Heap' | head -5
echo "--- running services (expected: none) ---"
adb shell dumpsys activity services $pkg | grep -E 'ServiceRecord|nothing' || echo none
echo "--- CPU while idle ---"
adb shell dumpsys cpuinfo | grep -i nekolabs || echo "not listed (no measurable CPU use)"
echo "--- random input, 3000 events ---"
# Old system images have crashing apps of their own (the keyboard on API 26), so keep going past
# those and fail only for a crash or ANR in this app.
adb shell monkey -p $pkg -s 7 --pct-syskeys 0 --throttle 30 \
  --ignore-crashes --ignore-timeouts --ignore-security-exceptions 3000 >/tmp/monkey.txt 2>&1 || true
if grep -E "(CRASH|NOT RESPONDING): $pkg" /tmp/monkey.txt; then
  grep -A20 -E "(CRASH|NOT RESPONDING): $pkg" /tmp/monkey.txt | head -60
  exit 1
fi
grep -E 'Events injected|Monkey finished' /tmp/monkey.txt
echo "no crash or ANR in $pkg"
echo "--- sizes ---"
ls -l "$apk" app/build/outputs/bundle/release/app-release.aab | awk '{print $5, $9}'
unzip -l "$apk" | grep -E 'libsaku\.so' | awk '{print $1, $4}'

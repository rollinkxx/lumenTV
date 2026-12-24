#!/usr/bin/env bash
# Runs connected tests on the booted emulator, then collects evidence. The exit
# status of the Gradle run is preserved so a failing test fails the workflow.
set -uo pipefail

device_name="${1:?device name is required}"
exit_code=0

./gradlew --no-daemon connectedDebugAndroidTest --stacktrace || exit_code=$?

mkdir -p artifacts
adb logcat -d -v threadtime > "artifacts/logcat-${device_name}.log" || true
adb shell am start -n com.rollinkxx.lumentv/.MainActivity || true
sleep 10
adb exec-out screencap -p > "artifacts/screenshot-${device_name}-launch.png" || true
adb pull /sdcard/Android/data/com.rollinkxx.lumentv/files/screenshots \
    "artifacts/test-screenshots-${device_name}" || true

exit "$exit_code"

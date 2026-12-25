#!/usr/bin/env bash
# Runs connected tests on the booted emulator, then collects evidence. The exit
# status of the Gradle run is preserved so a failing test fails the workflow.
set -uo pipefail

device_name="${1:?device name is required}"
exit_code=0

mkdir -p artifacts

restore_global_setting() {
  local key="$1" value="$2"
  if [ -z "$value" ] || [ "$value" = "null" ]; then
    adb shell settings delete global "$key" >/dev/null 2>&1 || true
  else
    adb shell settings put global "$key" "$value" >/dev/null 2>&1 || true
  fi
}

restore_emulator_settings() {
  restore_global_setting hide_error_dialogs "$previous_hide_error_dialogs"
  restore_global_setting anr_show_background "$previous_anr_show_background"
}

# Hide crash and ANR dialogs so a launcher or background app that stops
# responding cannot cover the evidence screenshots. Restored on exit.
previous_hide_error_dialogs="$(adb shell settings get global hide_error_dialogs 2>/dev/null | tr -d '\r')"
previous_anr_show_background="$(adb shell settings get global anr_show_background 2>/dev/null | tr -d '\r')"
adb shell settings put global hide_error_dialogs 1 || true
adb shell settings put global anr_show_background 0 || true
trap restore_emulator_settings EXIT
{
  echo "hide_error_dialogs=1 (was ${previous_hide_error_dialogs:-null})"
  echo "anr_show_background=0 (was ${previous_anr_show_background:-null})"
} > "artifacts/display-settings-${device_name}.log"

# Log whether the emulator guest can reach the internet before the tests run.
adb shell ping -c 2 -W 2 8.8.8.8 > "artifacts/connectivity-${device_name}.log" 2>&1 || true
adb shell pm list features > "artifacts/features-${device_name}.log" 2>&1 || true
# Start from a clean logcat so the artifact shows the last test the runner
# started, which pinpoints a hang even when Gradle never prints a report.
adb logcat -c >/dev/null 2>&1 || true
# Suppress the immersive-mode cling and animations so screenshots are clean.
adb shell settings put secure immersive_mode_confirmations confirmed || true
adb shell settings put global window_animation_scale 0 || true
adb shell settings put global transition_animation_scale 0 || true
adb shell settings put global animator_duration_scale 0 || true

# A launcher ANR during boot can leave window focus stuck on the launcher
# ("Unknown focus tokens, dropping reportFocusChanged" in logcat). Every
# app-focus screenshot then fails even though the app is drawn on screen, so
# probe focus with the Settings activity and reboot once when it is broken.
focus_probe() {
  adb shell am start -a android.settings.SETTINGS >/dev/null 2>&1 || return 1
  sleep 3
  adb shell dumpsys window 2>/dev/null | grep -q "mCurrentFocus.*android.settings"
}
focus_log="artifacts/focus-${device_name}.log"
if [ "$device_name" != "phone" ]; then
  # Only the phone AVD loads the launcher widget stack that ANRs during boot.
  echo "focus=not-probed" > "$focus_log"
elif focus_probe; then
  echo "focus=ok" > "$focus_log"
else
  echo "focus=stuck before tests, rebooting emulator" > "$focus_log"
  adb reboot >/dev/null 2>&1 || true
  adb wait-for-device >/dev/null 2>&1 || true
  for _ in $(seq 1 120); do
    if [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; then
      break
    fi
    sleep 2
  done
  adb shell settings put secure immersive_mode_confirmations confirmed || true
  adb shell settings put global window_animation_scale 0 || true
  adb shell settings put global transition_animation_scale 0 || true
  adb shell settings put global animator_duration_scale 0 || true
  sleep 10
  if focus_probe; then
    echo "focus=recovered after reboot" >> "$focus_log"
  else
    echo "focus=still stuck after reboot" >> "$focus_log"
  fi
fi
adb shell input keyevent 3 >/dev/null 2>&1 || true
adb logcat -c >/dev/null 2>&1 || true

# The sensor rotation test asks for a real accelerometer vector. UiDevice
# rotation helpers freeze the sensor, which a SENSOR activity correctly
# ignores, so the emulator console injects the vector instead.
rotation_helper_pid=""
if [ "$device_name" = "phone" ]; then
  (
    adb logcat -s LumenRotate:I 2>/dev/null | while IFS= read -r line; do
      case "$line" in
        *REQUEST_LANDSCAPE*) adb emu sensor set acceleration 9.81:0:0 >/dev/null 2>&1 ;;
        *REQUEST_RESET*) adb emu sensor set acceleration 0:9.81:0 >/dev/null 2>&1 ;;
      esac
    done
  ) &
  rotation_helper_pid=$!
fi

repeat="${TEST_REPEAT:-1}"
classes="${TEST_CLASSES:-}"
gradle_args=()
if [ -n "$classes" ]; then
  gradle_args+=("-Pandroid.testInstrumentationRunnerArguments.class=${classes}")
fi

run=1
while [ "$run" -le "$repeat" ]; do
  echo "connectedDebugAndroidTest run ${run}/${repeat} classes=${classes:-all}"
  # Hard cap per run: per-test timeouts already fail fast, this stops Gradle
  # from waiting forever on a wedged device or test process.
  timeout --signal=TERM --kill-after=30s 1500 \
    ./gradlew --no-daemon connectedDebugAndroidTest --stacktrace "${gradle_args[@]}" \
    || exit_code=$?
  if [ "$exit_code" -eq 124 ] || [ "$exit_code" -eq 137 ]; then
    echo "connectedDebugAndroidTest melewati batas 1500 detik" >&2
  fi
  if [ "$exit_code" -ne 0 ]; then
    break
  fi
  run=$((run + 1))
done

if [ -n "$rotation_helper_pid" ]; then
  kill "$rotation_helper_pid" 2>/dev/null || true
  adb emu sensor set acceleration 0:9.81:0 >/dev/null 2>&1 || true
fi

adb logcat -d -v threadtime > "artifacts/logcat-${device_name}.log" || true

# Tests write screenshots and the real-stream report to /sdcard/Download/lumentv,
# which survives the uninstall connectedAndroidTest performs.
adb pull /sdcard/Download/lumentv "artifacts/evidence-${device_name}" || true
adb shell cat /sdcard/Download/lumentv/real-stream.json \
    > "artifacts/real-stream-${device_name}.json" 2>/dev/null || true

# connectedAndroidTest uninstalls the app when it finishes, so reinstall before
# taking the launch screenshot that proves the app runs on this AVD.
adb install -r app/build/outputs/apk/debug/app-debug.apk || ./gradlew --no-daemon installDebug || true
adb shell am force-stop com.rollinkxx.lumentv || true
adb shell am start -W -n com.rollinkxx.lumentv/.MainActivity \
    > "artifacts/cold-start-${device_name}.txt" 2>&1 || true
sleep 15
# Do not capture a launcher dialog: dismiss it and wait for the app to own focus.
for _attempt in 1 2 3; do
  if adb shell dumpsys window 2>/dev/null | grep -q "mCurrentFocus.*com.rollinkxx.lumentv"; then
    break
  fi
  adb shell input keyevent 4 >/dev/null 2>&1 || true
  sleep 2
done
adb exec-out screencap -p > "artifacts/screenshot-${device_name}-launch.png" || true
adb logcat -d -v threadtime > "artifacts/logcat-${device_name}-after-launch.log" || true

exit "$exit_code"

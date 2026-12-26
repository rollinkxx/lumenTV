#!/usr/bin/env bash
# Downloads Aura TV 1.2.9 from the public Drive link and captures reference
# screenshots on the booted emulator. Temporary support for the 2.4.0 layout.
set -uo pipefail

device_name="${1:?device name is required}"
file_id="1Rc3n6gxucXvOfj9JMwgpuQZgNspDsgPb"
expected_size=7600192
apk="$RUNNER_TEMP/aura-tv-1.2.9.apk"

mkdir -p artifacts
python3 - "$file_id" "$apk" <<'PY'
import http.cookiejar
import re
import sys
import urllib.parse
import urllib.request

file_id, target = sys.argv[1], sys.argv[2]
jar = http.cookiejar.CookieJar()
opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(jar))
page = opener.open(
    "https://drive.google.com/uc?export=download&id=" + file_id, timeout=120
).read().decode("utf-8", "replace")
uuid = re.search(r'name="uuid" value="([^"]+)"', page)
action = re.search(r'action="([^"]+drive\.usercontent\.google\.com/download[^"]*)"', page)
if not uuid or not action:
    raise SystemExit("download form not found")
url = urllib.parse.urlparse(action.group(1))
query = {
    "id": file_id,
    "export": "download",
    "confirm": "t",
    "uuid": uuid.group(1),
}
url = urllib.parse.urlunparse(url._replace(query=urllib.parse.urlencode(query)))
with opener.open(url, timeout=600) as response, open(target, "wb") as handle:
    handle.write(response.read())
PY

actual_size="$(stat -c %s "$apk" 2>/dev/null || echo 0)"
echo "aura apk bytes=${actual_size} expected=${expected_size}"
if [ "$actual_size" != "$expected_size" ]; then
  echo "APK Aura TV tidak sesuai ukuran yang diharapkan" >&2
  exit 1
fi

adb install -r "$apk" || adb install "$apk"
adb shell pm list packages | grep -F com.luthpunk.aurastream
adb shell pm list features > "artifacts/features-aura-${device_name}.log" 2>&1 || true
adb shell wm size >> "artifacts/features-aura-${device_name}.log" 2>&1 || true
adb shell wm density >> "artifacts/features-aura-${device_name}.log" 2>&1 || true

python3 .github/scripts/capture-aura-reference.py "$device_name"
status=$?

adb logcat -d -v threadtime > "artifacts/logcat-aura-${device_name}.log" || true
adb shell dumpsys window > "artifacts/window-aura-${device_name}.log" 2>&1 || true
adb pull /sdcard/aura-ui.xml "artifacts/aura-${device_name}/last-ui.xml" >/dev/null 2>&1 || true
exit "$status"

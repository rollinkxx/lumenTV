#!/usr/bin/env python3
"""Capture reference screenshots of Aura TV 1.2.9 on the booted emulator.

Every step saves a png plus a uiautomator dump so the element tree that was on
screen can be read later without re-running the emulator. Back is never pressed
on the phone: it opens the exit dialog and blocks the next step.
"""

import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

PACKAGE = "com.luthpunk.aurastream"
ACTIVITY = f"{PACKAGE}/.ui.MainActivity"
BOUNDS = re.compile(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]")


def adb(*args, binary=False):
    return subprocess.run(["adb", *args], capture_output=True, text=not binary)


def screenshot(out, name):
    data = adb("exec-out", "screencap", "-p", binary=True).stdout
    with open(os.path.join(out, f"{name}.png"), "wb") as handle:
        handle.write(data)
    print(f"screenshot {name} {len(data)} bytes", flush=True)


def dump(out, name):
    adb("shell", "uiautomator", "dump", "/sdcard/aura-ui.xml")
    raw = adb("exec-out", "cat", "/sdcard/aura-ui.xml", binary=True).stdout
    with open(os.path.join(out, f"{name}.xml"), "wb") as handle:
        handle.write(raw)
    try:
        return ET.fromstring(raw)
    except ET.ParseError:
        return None


def center(node):
    match = BOUNDS.match(node.get("bounds", ""))
    if not match:
        return None
    x1, y1, x2, y2 = (int(value) for value in match.groups())
    return (x1 + x2) // 2, (y1 + y2) // 2


def visible(node):
    return node.get("visible-to-user") != "false"


def tap(out, label, text=None, rid=None, desc=None, settle=1.5):
    tree = dump(out, f"tap-{label}")
    if tree is None:
        return False
    for node in tree.iter("node"):
        if text is not None and text.lower() not in (node.get("text") or "").lower():
            continue
        if rid is not None and rid not in (node.get("resource-id") or ""):
            continue
        if desc is not None and desc.lower() not in (node.get("content-desc") or "").lower():
            continue
        point = center(node)
        if point is None or not visible(node):
            continue
        adb("shell", "input", "tap", str(point[0]), str(point[1]))
        print(
            f"tap {label} -> {point} "
            f"({node.get('text')!r} {node.get('resource-id')!r})",
            flush=True,
        )
        time.sleep(settle)
        return True
    print(f"tap {label}: no node", flush=True)
    return False


def tap_point(x, y, settle=1.5):
    adb("shell", "input", "tap", str(x), str(y))
    time.sleep(settle)


def key(code, settle=1.5):
    adb("shell", "input", "keyevent", str(code))
    time.sleep(settle)


def phone(out):
    adb("shell", "am", "force-stop", PACKAGE)
    adb("shell", "am", "start", "-W", "-n", ACTIVITY)
    time.sleep(10)
    screenshot(out, "01-launch")
    dump(out, "01-launch")

    tap(out, "dismiss-donation", text="Nanti", settle=3)
    screenshot(out, "02-home")
    dump(out, "02-home")

    tap(out, "search", rid="searchContainer")
    screenshot(out, "03-search-open")
    dump(out, "03-search-open")
    tap(out, "clear-search", rid="btnClearSearch", settle=2)

    tap(out, "category-pill", rid="btnCategoryDropdown")
    screenshot(out, "04-category-menu")
    dump(out, "04-category-menu")
    tap_point(30, 820, settle=2)

    tap(out, "first-card", rid="cardContainer", settle=4)
    screenshot(out, "05-inline-playing")
    dump(out, "05-inline-playing")

    tap_point(540, 300, settle=2)
    screenshot(out, "06-controls")
    dump(out, "06-controls")

    tap(out, "channel-drawer", rid="btnDrawerChannels", settle=2)
    screenshot(out, "07-channel-drawer")
    dump(out, "07-channel-drawer")

    tap(out, "drawer-category-picker", rid="btnDrawerCategoryPicker", settle=2)
    screenshot(out, "08-drawer-category")
    dump(out, "08-drawer-category")

    tap(out, "close-drawer", rid="btnCloseDrawer", settle=2)
    screenshot(out, "09-after-drawer")
    dump(out, "09-after-drawer")


def television(out):
    adb("shell", "am", "force-stop", PACKAGE)
    adb("shell", "am", "start", "-W", "-n", ACTIVITY)
    time.sleep(12)
    screenshot(out, "01-tv-home")
    dump(out, "01-tv-home")

    tap(out, "dismiss-donation", text="Nanti", settle=3)
    screenshot(out, "02-tv-home-dismissed")
    dump(out, "02-tv-home-dismissed")

    for label, code in (("center", 23), ("menu", 82), ("back", 4)):
        key(code, settle=2.5)
        screenshot(out, f"03-tv-{label}")
        dump(out, f"03-tv-{label}")

    tap_point(1850, 540, settle=2.5)
    screenshot(out, "04-tv-right-tap")
    dump(out, "04-tv-right-tap")

    key(23, settle=2)
    key(22, settle=1)
    screenshot(out, "05-tv-dpad-left")
    dump(out, "05-tv-dpad-left")


def main():
    device = sys.argv[1]
    out = os.path.join("artifacts", f"aura-{device}")
    os.makedirs(out, exist_ok=True)
    adb("shell", "settings", "put", "global", "window_animation_scale", "0")
    adb("shell", "settings", "put", "global", "transition_animation_scale", "0")
    adb("shell", "settings", "put", "global", "animator_duration_scale", "0")
    if device == "tv":
        television(out)
    else:
        phone(out)


if __name__ == "__main__":
    main()

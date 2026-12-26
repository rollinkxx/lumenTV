#!/usr/bin/env python3
"""Capture reference screenshots of Aura TV 1.2.9 on the booted emulator.

Every step saves a png plus a uiautomator dump so the element tree that was on
screen can be read later without re-running the emulator.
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
    path = os.path.join(out, f"{name}.png")
    with open(path, "wb") as handle:
        handle.write(data)
    print(f"screenshot {name} {len(data)} bytes", flush=True)


def dump(out, name):
    adb("shell", "uiautomator", "dump", "/sdcard/aura-ui.xml")
    raw = adb("exec-out", "cat", "/sdcard/aura-ui.xml", binary=True).stdout
    path = os.path.join(out, f"{name}.xml")
    with open(path, "wb") as handle:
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


def match(node, text=None, rid=None, desc=None):
    if text is not None and text.lower() not in (node.get("text") or "").lower():
        return False
    if rid is not None and rid not in (node.get("resource-id") or ""):
        return False
    if desc is not None and desc.lower() not in (node.get("content-desc") or "").lower():
        return False
    return True


def tap(out, label, text=None, rid=None, desc=None):
    tree = dump(out, f"tap-{label}")
    if tree is None:
        return False
    for node in tree.iter("node"):
        if match(node, text=text, rid=rid, desc=desc):
            point = center(node)
            if point is None:
                continue
            adb("shell", "input", "tap", str(point[0]), str(point[1]))
            print(f"tap {label} -> {point} ({node.get('text')!r} {node.get('resource-id')!r})",
                  flush=True)
            return True
    print(f"tap {label}: no node", flush=True)
    return False


def key(code):
    adb("shell", "input", "keyevent", str(code))


def main():
    device = sys.argv[1]
    out = os.path.join("artifacts", f"aura-{device}")
    os.makedirs(out, exist_ok=True)

    adb("shell", "settings", "put", "global", "window_animation_scale", "0")
    adb("shell", "settings", "put", "global", "transition_animation_scale", "0")
    adb("shell", "settings", "put", "global", "animator_duration_scale", "0")

    adb("shell", "am", "force-stop", PACKAGE)
    adb("shell", "am", "start", "-W", "-n", ACTIVITY)
    time.sleep(10)
    screenshot(out, "00-launch")
    dump(out, "00-launch")

    # The first launch shows the donation popup; "Nanti" keeps watching for free.
    if tap(out, "dismiss-donation", text="Nanti"):
        time.sleep(3)
    else:
        key(4)
        time.sleep(2)
    screenshot(out, "01-main")
    dump(out, "01-main")

    tap(out, "top-bar-channel-chip", rid="btnDrawerChannels")
    time.sleep(2)
    screenshot(out, "02-drawer")
    dump(out, "02-drawer")

    tap(out, "category-picker", rid="btnDrawerCategoryPicker")
    time.sleep(2)
    screenshot(out, "03-category")
    dump(out, "03-category")
    key(4)
    time.sleep(1)

    tap(out, "close-drawer", rid="btnCloseDrawer")
    time.sleep(2)
    dump(out, "04-home-again")

    tap(out, "home-category-pill", rid="btnCategoryDropdown")
    time.sleep(2)
    screenshot(out, "05-home-category")
    dump(out, "05-home-category")
    key(4)
    time.sleep(1)

    tap(out, "search", rid="searchContainer")
    time.sleep(2)
    screenshot(out, "06-search")
    dump(out, "06-search")
    key(4)
    time.sleep(1)

    # Open the first channel card; the player carries the EPG block.
    if tap(out, "first-channel", rid="cardContainer"):
        time.sleep(8)
        screenshot(out, "07-player")
        dump(out, "07-player")
        adb("shell", "input", "tap", "540", "300")
        time.sleep(2)
        screenshot(out, "08-player-controls")
        dump(out, "08-player-controls")
        tap(out, "player-drawer", rid="btnDrawerChannels")
        time.sleep(2)
        screenshot(out, "09-player-drawer")
        dump(out, "09-player-drawer")
    else:
        print("no channel card tapped", flush=True)

    key(4)
    time.sleep(2)
    key(4)
    time.sleep(2)
    screenshot(out, "10-final")
    dump(out, "10-final")


if __name__ == "__main__":
    main()

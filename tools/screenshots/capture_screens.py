"""Capture a screenshot of every screen reachable from one tab of the CanZE main screen.

Opens MainActivity, swipes until the tab with the button <marker> is shown, then opens every
button of that tab, saves <Activity>[_dark].png and goes back. Taps only while CanZE is the
resumed app (other apps on the emulator are never touched). Existing files are kept.

Usage: python capture_screens.py <out_dir> <light|dark> <marker button text>
  e.g. python tools/screenshots/capture_screens.py docs/screenshots/xml light CONSUMPTION
       python tools/screenshots/capture_screens.py docs/screenshots/xml light "DTC READOUT"
       python tools/screenshots/capture_screens.py docs/screenshots/xml light DASH
Dark: switch Settings > Theme to Dark first (leave Settings with the Up arrow, which saves).
"""
import os
import re
import subprocess
import sys
import time

SERIAL = "emulator-5554"
PKG = "cz.mtrakal.canze"
OUT = sys.argv[1]
SUFFIX = "_dark" if len(sys.argv) > 2 and sys.argv[2] == "dark" else ""
os.makedirs(OUT, exist_ok=True)


def adb(*args, binary=False):
    r = subprocess.run(["adb", "-s", SERIAL, *args], capture_output=True)
    return r.stdout if binary else r.stdout.decode(errors="replace")


def top():
    out = adb("shell", "dumpsys", "activity", "activities")
    m = re.search(r"topResumedActivity=ActivityRecord\{\S+ \S+ (\S+)", out)
    return m.group(1) if m else ""


def ours():
    return top().startswith(PKG + "/")


def tap(x, y):
    if not ours():
        print("  SKIP tap, top =", top())
        return False
    adb("shell", "input", "tap", str(x), str(y))
    return True


def back():
    # BACK is harmless in any app, but only press it while we are in CanZE or a screen it opened
    adb("shell", "input", "keyevent", "KEYCODE_BACK")


def shot(name):
    path = os.path.join(OUT, name + SUFFIX + ".png")
    data = adb("exec-out", "screencap", "-p", binary=True)
    with open(path, "wb") as f:
        f.write(data)
    print("  saved", path, len(data))


def buttons():
    adb("shell", "uiautomator", "dump", "/sdcard/u.xml")
    xml = adb("shell", "cat", "/sdcard/u.xml")
    found = []
    for node in re.finditer(r"<node [^>]*>", xml):
        n = node.group(0)
        if 'clickable="true"' not in n or 'package="' + PKG + '"' not in n:
            continue
        text = re.search(r' text="([^"]*)"', n).group(1)
        rid = re.search(r'resource-id="([^"]*)"', n).group(1)
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
        x1, y1, x2, y2 = map(int, b.groups())
        if rid.endswith(":id/button") or "button" in rid.lower():
            found.append((text or rid, (x1 + x2) // 2, (y1 + y2) // 2, y2))
    return found


def start_main():
    adb("shell", "am", "force-stop", PKG)
    adb("shell", "am", "start", "-n", PKG + "/lu.fisch.canze.activities.MainActivity")
    time.sleep(6)


def go_to_tab(index):
    for _ in range(index):
        if ours():
            adb("shell", "input", "swipe", "1000", "1090", "80", "1090", "450")
            time.sleep(1.5)


done = set(f[:-4] for f in os.listdir(OUT))


def on_tab(tab, text):
    """MainActivity on this tab with this button visible; returns its centre or None."""
    for attempt in range(3):
        if top().endswith("MainActivity"):
            for t, x, y, bottom in buttons():
                if t == text:
                    return x, y
        start_main()
        go_to_tab(tab)
    return None


TARGET = sys.argv[3] if len(sys.argv) > 3 else None  # a button text that marks the wanted tab


def reach(marker):
    for attempt in range(4):
        start_main()
        for swipe in range(4):
            if any(t == marker for t, x, y, b in buttons()):
                return True
            if ours():
                adb("shell", "input", "swipe", "1000", "1090", "80", "1090", "450")
                time.sleep(2)
    return False


if not reach(TARGET):
    sys.exit("tab with %s not found" % TARGET)
shot("MainActivity_" + TARGET.split()[0].lower())
texts = [t for t, x, y, bottom in buttons() if bottom < 2250]
print(texts)
for text in texts:
    if not (top().endswith("MainActivity") and any(t == text for t, *_ in buttons())):
        reach(TARGET)
    pos = [(x, y) for t, x, y, b in buttons() if t == text]
    if not pos or not tap(*pos[0]):
        print("  cannot tap", text)
        continue
    time.sleep(5)
    name = top().split("/")[-1].split(".")[-1]
    if name and name != "MainActivity" and top().startswith(PKG) and name + SUFFIX not in done:
        shot(name)
        done.add(name + SUFFIX)
    else:
        print("  ", text, "->", top())
    back()
    time.sleep(2.5)

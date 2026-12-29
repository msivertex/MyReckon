#!/usr/bin/env python3
import os, re, subprocess, time, xml.etree.ElementTree as ET
from pathlib import Path

PKG = "com.aistudio.amarhisab.kqzmxp"
OUT = Path("visual-check-output")
OUT.mkdir(exist_ok=True)

def run(*args, check=False, timeout=60):
    print("+", " ".join(args), flush=True)
    return subprocess.run(args, text=True, capture_output=True, timeout=timeout, check=check)

def adb(*args, **kw):
    return run("adb", *args, **kw)

def shell(*args, **kw):
    return adb("shell", *args, **kw)

def dump(name):
    shell("uiautomator", "dump", "/sdcard/window_dump.xml")
    data = adb("exec-out", "cat", "/sdcard/window_dump.xml").stdout
    (OUT / f"{name}.xml").write_text(data, encoding="utf-8", errors="ignore")
    return data

def shot(name, wait=2):
    time.sleep(wait)
    dump(name)
    with open(OUT / f"{name}.png", "wb") as f:
        subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=f, check=False)
    print(f"screenshot {name}", flush=True)

def nodes(xml):
    try:
        return list(ET.fromstring(xml).iter("node"))
    except Exception:
        return []

def tap_text(labels, name="tap", wait=2):
    xml = dump(name)
    wanted = [x.lower() for x in labels]
    all_nodes = nodes(xml)
    # Exact labels first, so a dialog title containing "Allow" is never tapped
    # instead of the actual "Don't allow" / "Allow" button.
    ordered = sorted(all_nodes, key=lambda n: 0 if ((n.attrib.get("text") or "").strip().lower() in wanted or (n.attrib.get("content-desc") or "").strip().lower() in wanted) else 1)
    for node in ordered:
        text = (node.attrib.get("text") or "").strip()
        desc = (node.attrib.get("content-desc") or "").strip()
        if text.lower() in wanted or desc.lower() in wanted or any(w in text.lower() or w in desc.lower() for w in wanted):
            m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.attrib.get("bounds", ""))
            if m:
                x1,y1,x2,y2 = map(int,m.groups())
                shell("input", "tap", str((x1+x2)//2), str((y1+y2)//2))
                time.sleep(wait)
                print(f"tapped {text or desc}", flush=True)
                return True
    print(f"not found: {labels}", flush=True)
    return False

def tap_ratio(x, y, wait=2):
    size = shell("wm", "size").stdout
    m = re.search(r"(\d+)x(\d+)", size)
    w,h = (int(m.group(1)), int(m.group(2))) if m else (1080,2400)
    shell("input", "tap", str(int(w*x)), str(int(h*y)))
    time.sleep(wait)

def back(wait=1.5):
    shell("input", "keyevent", "4")
    time.sleep(wait)

# Start recording in background on device
subprocess.Popen(["adb","shell","screenrecord","--time-limit","150","/sdcard/my-reckon-visual.mp4"])
time.sleep(1)

adb("install", "-r", "app/build/outputs/apk/debug/app-debug.apk", timeout=180)
shell("pm", "clear", PKG)
for permission in [
    "android.permission.CAMERA",
    "android.permission.RECORD_AUDIO",
    "android.permission.POST_NOTIFICATIONS",
    "android.permission.ACCESS_FINE_LOCATION",
    "android.permission.ACCESS_COARSE_LOCATION",
]:
    shell("pm", "grant", PKG, permission)
shell("monkey", "-p", PKG, "-c", "android.intent.category.LAUNCHER", "1")
shot("01-opening", wait=6)

# Guest entry
if not tap_text(["Offline Guest Mode"], "02-before-guest", wait=4):
    tap_ratio(0.5, 0.554, wait=4)
shot("02-after-guest", wait=3)

# Dismiss common setup/permission/update dialogs, without entering personal data
for i in range(8):
    xml = dump(f"03-dialog-{i}")
    low = xml.lower()
    if any(x in low for x in ["allow", "don't allow", "later", "skip", "not now", "continue", "get started", "done"]):
        if tap_text(["Don't allow","Later","Skip","Not now","Continue","Get Started","Done","Allow"], f"03-dialog-tap-{i}", wait=2):
            continue
    break
shot("03-home", wait=3)

# Open add transaction (center/bottom action), then expense/categories
if not tap_text(["Add Transaction","Add","New Transaction","+"], "04-before-add", wait=3):
    tap_ratio(0.5, 0.92, wait=3)
shot("04-add-transaction", wait=2)
tap_text(["Expense","খরচ"], "05-before-expense", wait=2)
shot("05-expense", wait=2)
# Scroll category area and capture more
shell("input", "swipe", "540", "1800", "540", "900", "500")
shot("06-expense-categories-scroll", wait=2)
back(); back()
shot("07-home-again", wait=2)

# Settings: try label/content description, then top-right area
if not tap_text(["Settings","সেটিংস"], "08-before-settings", wait=3):
    tap_ratio(0.92, 0.08, wait=3)
shot("08-settings", wait=2)
shell("input", "swipe", "540", "1900", "540", "800", "500")
shot("09-settings-scroll", wait=2)

# Stop recording and pull it
shell("pkill", "-INT", "screenrecord")
time.sleep(3)
adb("pull", "/sdcard/my-reckon-visual.mp4", str(OUT / "my-reckon-visual.mp4"), timeout=120)
print("visual check complete", flush=True)

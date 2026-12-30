#!/usr/bin/env python3
"""Drives the installed debug APK on the CI emulator and photographs each step.

The walk is text-driven: every element is found in the phone's own UI dump, so a layout change moves the tap with it.
Nothing here talks to the server directly; whatever the screens show is what the app really asked for and got.
"""
import os, re, subprocess, sys, time, xml.etree.ElementTree as ET

OUT = "/tmp/walk"
os.makedirs(OUT, exist_ok=True)
STEP = [0]

def adb(*args, **kw):
    return subprocess.run(["adb", *args], capture_output=True, text=True, **kw)

def shot(name):
    STEP[0] += 1
    path = f"{OUT}/{STEP[0]:02d}-{name}.png"
    with open(path, "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)
    print("shot", path)

def dump():
    for _ in range(6):
        adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
        raw = adb("shell", "cat", "/sdcard/ui.xml").stdout
        if raw.strip().startswith("<?xml"):
            return raw
        time.sleep(1)
    return ""

def nodes(raw):
    try:
        root = ET.fromstring(raw)
    except ET.ParseError:
        return []
    out = []
    for n in root.iter("node"):
        text = (n.get("text") or "") + "|" + (n.get("content-desc") or "")
        b = n.get("bounds") or ""
        m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", b)
        if m and text.strip("|"):
            x1, y1, x2, y2 = map(int, m.groups())
            out.append({"text": text.strip("|"), "x": (x1 + x2) // 2, "y": (y1 + y2) // 2})
    return out

def find(needle, contains=True, index=0):
    found = []
    for n in nodes(dump()):
        t = n["text"]
        if (needle in t) if contains else (t == needle):
            found.append(n)
    return found[index] if len(found) > index else None

def tap(needle, contains=True, index=0, wait=2.0):
    n = find(needle, contains, index)
    if not n:
        print("MISSING:", needle)
        return False
    adb("shell", "input", "tap", str(n["x"]), str(n["y"]))
    time.sleep(wait)
    return True

def type_text(value):
    adb("shell", "input", "text", value.replace(" ", "%s").replace("!", "\\!").replace("@", "\\@"))
    time.sleep(1)

def texts():
    return [n["text"] for n in nodes(dump())]

def sign_in():
    tap("البريد الإلكتروني"); type_text("employee@demo.local")
    tap("كلمة المرور"); type_text("ChangeMe-123!")
    adb("shell", "input", "keyevent", "4")
    time.sleep(1)
    tap("تسجيل الدخول", wait=20)

def open_buffet(ar=True):
    tap("البوفيهات" if ar else "Buffets", wait=6)
    shot("buffets" if ar else "buffets-en")
    tap("بوفيه الغدا", wait=8)   # the session name is data, so it stays Arabic in both languages

def pick_and_book(ar=True):
    plus = find("+")
    for i in range(3):
        plus = find("+")
        if not plus:
            break
        adb("shell", "input", "tap", str(plus["x"]), str(plus["y"]))
        time.sleep(1.5)
    time.sleep(4)
    shot("price-ar" if ar else "price-en")
    print("PRICE SCREEN TEXTS:", texts())
    tap("أكد الحجز" if ar else "Confirm", wait=15)
    shot("after-confirm-ar" if ar else "after-confirm-en")
    adb("shell", "input", "keyevent", "4"); time.sleep(2)
    adb("shell", "input", "keyevent", "4"); time.sleep(3)

def switch_to_english():
    tap("حسابي", wait=6)
    tap("اللغة", wait=4)
    tap("English", wait=6)
    shot("profile-english")

def main():
    adb("shell", "am", "start", "-n", "com.app.mealflow/.MainActivity")
    time.sleep(25)
    shot("launch")
    sign_in()
    shot("after-login")
    open_buffet(True)
    pick_and_book(True)
    switch_to_english()
    open_buffet(False)
    pick_and_book(False)
    print("DONE")

main()

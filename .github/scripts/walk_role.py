#!/usr/bin/env python3
"""Walks one role's own tabs and home screen on the installed debug APK on the CI emulator and photographs every step.

Every element is located in the phone's own UI dump, so a layout change moves the tap with it. The app opens in Arabic
on a fresh install, so each label has an Arabic and an English wording and the walk takes whichever is on screen.
Nothing here calls the API directly: whatever the screens show is what the app asked the server for and got back.
"""
import os, re, subprocess, time, xml.etree.ElementTree as ET

OUT = "/tmp/walk/" + os.environ.get("WALK_ROLE", "role")
SESSION_ID = "11111111-2222-4333-8444-555555555555"
os.makedirs(OUT, exist_ok=True)
STEP = [0]

def adb(*args):
    return subprocess.run(["adb", *args], capture_output=True, text=True)

def shot(name):
    STEP[0] += 1
    path = f"{OUT}/{STEP[0]:02d}-{name}.png"
    with open(path, "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)
    print("shot", path, flush=True)

def dump():
    for _ in range(8):
        adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
        raw = adb("shell", "cat", "/sdcard/ui.xml").stdout
        if raw.strip().startswith("<?xml"):
            return raw
        time.sleep(1)
    return ""

def nodes():
    raw = dump()
    try:
        root = ET.fromstring(raw)
    except ET.ParseError:
        return []
    out = []
    for n in root.iter("node"):
        label = "|".join(x for x in (n.get("text"), n.get("content-desc")) if x)
        m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.get("bounds") or "")
        if label and m:
            x1, y1, x2, y2 = map(int, m.groups())
            out.append({"text": label, "x": (x1 + x2) // 2, "y": (y1 + y2) // 2})
    return out

def find(labels, index=0, exact=False):
    if isinstance(labels, str):
        labels = [labels]
    hits = []
    for n in nodes():
        for want in labels:
            if (n["text"] == want) if exact else (want in n["text"]):
                hits.append(n)
                break
    return hits[index] if len(hits) > index else None

def wait_for(labels, seconds=40):
    end = time.time() + seconds
    while time.time() < end:
        n = find(labels)
        if n:
            return n
        time.sleep(2)
    return None

def scroll_to(labels, tries=6):
    """Some entries sit below the fold on a small screen; scroll the page until the label is on it."""
    for _ in range(tries):
        n = find(labels)
        if n:
            return n
        adb("shell", "input", "swipe", "160", "480", "160", "200", "400")
        time.sleep(1.5)
    return None

def tap_nav(labels, wait=4.0):
    """The tab bar sits at the bottom, so the lowest match is the tab and not a title with the same word."""
    hits = [n for n in nodes() if any(w == n["text"] for w in (labels if isinstance(labels, list) else [labels]))]
    if not hits:
        print("MISSING (nav):", labels, flush=True)
        return False
    tab = max(hits, key=lambda n: n["y"])
    adb("shell", "input", "tap", str(tab["x"]), str(tab["y"]))
    time.sleep(wait)
    return True

def tap_below(header_labels, target_labels, wait=3.0):
    """Taps the target that sits under a section header: the reservations above it carry the same session name."""
    header = scroll_to(header_labels, tries=8)
    if not header:
        print("MISSING (header):", header_labels, flush=True)
        return False
    for _ in range(4):
        # the open-sessions card is the last one carrying the session name, the reservations above it come first
        hits = [n for n in nodes() if any(w in n["text"] for w in (target_labels if isinstance(target_labels, list) else [target_labels])) and n["y"] > header["y"]]
        hits = hits or [n for n in nodes() if any(w in n["text"] for w in (target_labels if isinstance(target_labels, list) else [target_labels]))]
        if hits:
            adb("shell", "input", "tap", str(hits[0]["x"]), str(hits[0]["y"]))
            time.sleep(wait)
            return True
        adb("shell", "input", "swipe", "160", "480", "160", "260", "400")
        time.sleep(1.5)
    print("MISSING (below header):", target_labels, flush=True)
    return False

def tap_scroll(labels, wait=3.0):
    n = scroll_to(labels)
    if not n:
        print("MISSING (after scroll):", labels, flush=True)
        return False
    adb("shell", "input", "tap", str(n["x"]), str(n["y"]))
    time.sleep(wait)
    return True

def tap(labels, index=0, wait=2.0):
    n = wait_for(labels, seconds=25)
    if not n:
        print("MISSING:", labels, flush=True)
        return False
    adb("shell", "input", "tap", str(n["x"]), str(n["y"]))
    time.sleep(wait)
    return True

def keyboard_shown():
    out = adb("shell", "dumpsys", "input_method").stdout
    return "mInputShown=true" in out

def hide_keyboard():
    """Only the keyboard, never the screen: a stray BACK on a closed keyboard leaves the app."""
    for _ in range(3):
        if not keyboard_shown():
            return
        adb("shell", "input", "keyevent", "4")
        time.sleep(0.8)

def app_in_front():
    out = adb("shell", "dumpsys", "activity", "activities").stdout
    for line in out.splitlines():
        if "mResumedActivity" in line or "topResumedActivity" in line:
            return "com.app.mealflow" in line
    return False

def ensure_app():
    if app_in_front():
        dismiss_system_dialogs()
        return True
    adb("shell", "am", "start", "-n", "com.app.mealflow/.MainActivity")
    time.sleep(8)
    dismiss_system_dialogs()
    return app_in_front()

def dismiss_system_dialogs():
    """The phone's own permission sheet sits over the app on a fresh install; clear it before touching the app."""
    for label in ("ALLOW", "Allow", "السماح", "أوافق", "DON’T ALLOW", "DON'T ALLOW", "Don’t allow", "Not now", "ليس الآن"):
        if find([label], exact=True):
            tap([label], wait=2)
            return True
    return False

def clear_field():
    adb("shell", "input", "keyevent", "123")   # move to the end of the text
    adb("shell", "input", "keyevent", "67", "67", "67", "67", "67", "67", "67", "67", "67", "67",
        "67", "67", "67", "67", "67", "67", "67", "67", "67", "67",
        "67", "67", "67", "67", "67", "67", "67", "67", "67", "67",
        "67", "67", "67", "67", "67", "67", "67", "67", "67", "67")
    time.sleep(0.5)

def type_text(value):
    """Types in small pieces: one long `input text` on a slow emulator drops and reorders characters."""
    for start in range(0, len(value), 4):
        piece = value[start:start + 4]
        escaped = piece.replace(" ", "%s").replace("@", "\\@").replace("!", "\\!")
        adb("shell", "input", "text", escaped)
        time.sleep(0.4)
    time.sleep(0.6)

def type_slowly(value):
    for ch in value:
        adb("shell", "input", "text", ch.replace("@", "\\@").replace("!", "\\!"))
        time.sleep(0.18)
    time.sleep(0.5)

def set_field(labels, value, masked=False):
    for attempt in range(3):
        ensure_app()
        if not tap(labels, wait=2):
            return False
        clear_field()
        if masked:
            type_slowly(value)
        else:
            type_text(value)
        hide_keyboard()
        time.sleep(1)
        shown = " ".join(screen_texts())
        # a password field shows bullets, so its check is "a run of bullets is there", never the text itself
        ok = (re.search(r"[•*]{6,}", shown) is not None) if masked else (value in shown)
        if ok:
            return True
        print("RETRY FIELD", labels, "->", shown[:160], flush=True)
    return False

def logcat(tag):
    """The phone's own account of a crash, kept next to the screenshots so a failure can be read, not guessed."""
    for name, args in (("crash", ["-b", "crash", "-d"]), ("logcat", ["-d", "-t", "600"])):
        out = adb("logcat", *args).stdout
        with open(f"{OUT}/zz-{tag}-{name}.txt", "w") as f:
            f.write(out)
    print("logcat saved", tag, flush=True)

def screen_texts():
    return [n["text"] for n in nodes()]

def sign_in():
    if not set_field(["البريد الإلكتروني", "Email"], EMAIL):
        shot("email-not-typed")
    if not set_field(["كلمة المرور", "Password"], "ChangeMe-123!", masked=True):
        shot("password-not-typed")
    shot("filled")
    for attempt in range(3):
        tap(["تسجيل الدخول", "Sign in"], wait=16)
        if not find(["غير صحيحة", "Incorrect", "incorrect", "wrong"], exact=False):
            break
        print("SIGN-IN REFUSED, retyping", attempt + 1, flush=True)
        set_field(["كلمة المرور", "Password"], "ChangeMe-123!", masked=True)

def open_buffet():
    tap_scroll(["البوفيهات", "Buffets"], wait=8)
    shot("buffets")
    # the reservations are listed first; the session itself is under "open sessions" further down
    # the session itself is opened the way the app opens it from a reminder: by its own target, so a list that
    # moved on (more bookings, a longer menu) cannot send the walk somewhere else
    adb("shell", "am", "start", "-n", "com.app.mealflow/.MainActivity",
        "--es", "targetType", "BUFFET_SESSION", "--es", "targetId", SESSION_ID)
    time.sleep(10)
    return find(["اختار اللي تحبه", "Pick what you want"]) is not None

def pick_and_book(tag):
    for _ in range(3):
        plus = find("+", exact=True)
        if not plus:
            break
        adb("shell", "input", "tap", str(plus["x"]), str(plus["y"]))
        time.sleep(1.5)
    time.sleep(5)
    shot(f"price-{tag}")
    print("PRICE SCREEN:", screen_texts(), flush=True)
    tap(["أكد الحجز", "Confirm"], wait=18)
    shot(f"after-confirm-{tag}")
    print("AFTER CONFIRM:", screen_texts(), flush=True)

def go_home():
    """Back to the bottom navigation, never out of the app: the nav bar is what proves we are on a tab root."""
    for _ in range(4):
        if find(["الرئيسية", "Home"], exact=True):
            return True
        adb("shell", "input", "keyevent", "4")
        time.sleep(2)
    return find(["الرئيسية", "Home"], exact=True) is not None

def switch_to_english():
    tap(["حسابي", "Profile"], wait=6)
    tap(["اللغة", "Language"], wait=4)
    tap(["English"], wait=8)
    shot("profile-english")
    tap_nav(["Home"], wait=6)

EMAIL = os.environ.get("WALK_EMAIL", "employee@demo.local")
ROLE = os.environ.get("WALK_ROLE", "role")

def tabs():
    """The bottom tab bar, left to right: whatever this role is allowed to see."""
    found = {}
    for n in nodes():
        if n["y"] < 600:   # the tab bar is the bottom strip; anything higher is page content
            continue
        t = n["text"].strip()
        if t and t not in found:
            found[t] = n
    return [found[k] for k in sorted(found, key=lambda k: found[k]["x"])]

def allowance_card_on_home():
    """Whether the employee allowance card is on this role's home: a kitchen or a finance desk should not carry one."""
    words = " ".join(screen_texts())
    marks = ["المتبقي من البدل", "allowance left"]
    return any(m in words for m in marks)

def walk_tabs(tag):
    tap_nav(["الرئيسية", "Home"], wait=5)
    shot(f"{tag}-home")
    print(f"{tag.upper()} HOME:", screen_texts()[:12], flush=True)
    print(f"{tag.upper()} ALLOWANCE CARD:", "yes" if allowance_card_on_home() else "no", flush=True)
    names = [t["text"] for t in tabs()]
    print(f"{tag.upper()} TABS:", names, flush=True)
    for i, t in enumerate(tabs()):
        adb("shell", "input", "tap", str(t["x"]), str(t["y"]))
        time.sleep(6)
        shot(f"{tag}-tab{i}")
        print(f"{tag.upper()} TAB", t["text"], ":", screen_texts()[:12], flush=True)

def switch_to_english():
    tap_nav(["حسابي", "Profile"], wait=6)
    tap(["اللغة", "Language"], wait=4)
    tap(["English"], wait=8)
    shot("profile-english")
    tap_nav(["Home"], wait=6)

def main():
    adb("shell", "am", "start", "-n", "com.app.mealflow/.MainActivity")
    time.sleep(20)
    dismiss_system_dialogs()
    shot(f"{ROLE}-launch")
    if not set_field(["البريد الإلكتروني", "Email"], EMAIL):
        shot(f"{ROLE}-email-failed")
    if not set_field(["كلمة المرور", "Password"], "ChangeMe-123!", masked=True):
        shot(f"{ROLE}-password-failed")
    for attempt in range(3):
        tap(["تسجيل الدخول", "Sign in"], wait=16)
        if not find(["غير صحيحة", "Incorrect", "incorrect", "wrong"], exact=False):
            break
        print("SIGN-IN REFUSED, retyping", attempt + 1, flush=True)
        set_field(["كلمة المرور", "Password"], "ChangeMe-123!", masked=True)
    if not wait_for(["الرئيسية", "Home", "التوصيلات", "Deliveries"], seconds=45):
        shot(f"{ROLE}-login-failed"); logcat(ROLE)
        print("LOGIN FAILED:", screen_texts(), flush=True)
        return
    walk_tabs("ar")
    switch_to_english()
    walk_tabs("en")
    logcat("end")
    print("DONE", flush=True)

main()

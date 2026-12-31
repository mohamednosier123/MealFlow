#!/usr/bin/env python3
"""Walks the installed debug APK on the CI emulator and photographs every step.

Every element is located in the phone's own UI dump, so a layout change moves the tap with it. The app opens in Arabic
on a fresh install, so each label has an Arabic and an English wording and the walk takes whichever is on screen.
Nothing here calls the API directly: whatever the screens show is what the app asked the server for and got back.
"""
import os, re, subprocess, time, xml.etree.ElementTree as ET

LANG = os.environ.get("WALK_LANG", "ar")
OUT = "/tmp/walk/flow-" + LANG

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
    if not set_field(["البريد الإلكتروني", "Email"], "employee@demo.local"):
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

def step(name, labels, wait=6, shot_name=None, exact=False):
    if exact:
        ok = False
        for label in (labels if isinstance(labels, list) else [labels]):
            n = find([label], exact=True)
            if n:
                adb("shell", "input", "tap", str(n["x"]), str(n["y"]))
                time.sleep(wait)
                ok = True
                break
    else:
        ok = tap(labels, wait=wait)
    print(("STEP OK " if ok else "STEP MISS ") + name, "->", screen_texts()[:16], flush=True)
    shot(shot_name or name)
    return ok

def ensure_language():
    """The app opens in Arabic; the English pass switches it once and then walks the same steps in English."""
    if LANG != "en":
        return
    tap_nav(["حسابي", "Profile"], wait=5)
    tap(["اللغة", "Language"], wait=4)
    tap(["English"], wait=7)
    # the driver has no Home tab: land on the tab that role actually starts from
    if not tap_nav(["الرئيسية", "Home"], wait=5):
        tap_nav(["التوصيلات", "Deliveries"], wait=5)
    print("LANGUAGE SET TO ENGLISH:", screen_texts()[:6], flush=True)

def main():
    adb("shell", "am", "start", "-n", "com.app.mealflow/.MainActivity")
    time.sleep(20)
    dismiss_system_dialogs()
    set_field(["البريد الإلكتروني", "Email"], "employee@demo.local")
    set_field(["كلمة المرور", "Password"], "ChangeMe-123!", masked=True)
    tap(["تسجيل الدخول", "Sign in"], wait=16)
    if not wait_for(["الرئيسية", "Home"], seconds=40):
        shot("login-failed"); logcat("login"); return
    ensure_language()
    # 1. pick a restaurant and a dish
    step("food-tab", ["الأكل", "Food"])
    step("restaurant", ["بشندي", "Beshendy"])
    step("add-dish", ["إضافة", "Add"], wait=5, exact=True)
    step("open-cart", ["طلبك", "Your order"], wait=6, exact=True)
    # 2. the cart asks for the address and the time; the price and the confirm button are below them
    for _ in range(3):
        adb("shell", "input", "swipe", "160", "480", "160", "180", "350")
        time.sleep(1.5)
    print("CART:", screen_texts(), flush=True)
    shot("cart-price")
    step("confirm", ["تأكيد الطلب", "اطلب الآن", "إرسال الطلب", "تأكيد", "Confirm order", "Place order"], wait=20, exact=True)
    print("AFTER CONFIRM:", screen_texts(), flush=True)
    shot("order-placed")
    tap_nav(["الطلبات", "Orders"], wait=6)
    print("ORDERS:", screen_texts(), flush=True)
    # 3. the vendor sees the same order and moves it along
    adb("shell", "pm", "clear", "com.app.mealflow")
    adb("shell", "pm", "grant", "com.app.mealflow", "android.permission.POST_NOTIFICATIONS")
    adb("shell", "am", "start", "-n", "com.app.mealflow/.MainActivity")
    time.sleep(18)
    dismiss_system_dialogs()
    set_field(["البريد الإلكتروني", "Email"], "vendor@demo.local")
    set_field(["كلمة المرور", "Password"], "ChangeMe-123!", masked=True)
    tap(["تسجيل الدخول", "Sign in"], wait=16)
    if wait_for(["الرئيسية", "Home"], seconds=40):
        ensure_language()
        step("vendor-work", ["شغلي النهاردة", "My work today"])
        step("vendor-orders", ["الطلبات الواردة", "Incoming orders"])
        print("VENDOR ORDERS:", screen_texts(), flush=True)
        step("vendor-open", ["بشندي"], wait=8)
        print("VENDOR ORDER DETAIL:", screen_texts(), flush=True)
        step("vendor-accept", ["قبول", "اقبل", "Accept"], wait=10, exact=True)
        print("VENDOR AFTER ACCEPT:", screen_texts(), flush=True)
        # The action buttons, not the status chips: "بدء التحضير" moves the order, "قيد التحضير" is only a filter.
        step("vendor-prepare", ["بدء التحضير", "Start preparing"], wait=10, exact=True)
        print("VENDOR AFTER PREPARE:", screen_texts(), flush=True)
        step("vendor-ready", ["جاهز", "Ready", "Mark ready"], wait=10, exact=True)
        print("VENDOR AFTER READY:", screen_texts(), flush=True)
        # hand the order to a driver, then follow it there
        adb("shell", "input", "keyevent", "4")   # the incoming orders list is a pushed screen; go back to the hub
        time.sleep(3)
        tap_nav(["الإدارة", "Admin"], wait=6)
        step("vendor-assign-door", ["تعيين التوصيلات", "Assign deliveries"], wait=8)
        print("ASSIGN SCREEN:", screen_texts(), flush=True)
        step("vendor-assign-driver", ["إسناد سواق", "تعيين", "Assign"], wait=8, exact=True)
        print("ASSIGN PICKER:", screen_texts(), flush=True)
        step("vendor-pick-driver", ["سواق تجريبي", "Demo Driver"], wait=4)
        step("vendor-confirm-assign", ["إسناد", "Assign"], wait=8, exact=True)
        print("AFTER ASSIGN:", screen_texts(), flush=True)

    # 4. the driver sees it and delivers it
    adb("shell", "pm", "clear", "com.app.mealflow")
    adb("shell", "pm", "grant", "com.app.mealflow", "android.permission.POST_NOTIFICATIONS")
    adb("shell", "am", "start", "-n", "com.app.mealflow/.MainActivity")
    time.sleep(18)
    dismiss_system_dialogs()
    set_field(["البريد الإلكتروني", "Email"], "driver@demo.local")
    set_field(["كلمة المرور", "Password"], "ChangeMe-123!", masked=True)
    tap(["تسجيل الدخول", "Sign in"], wait=16)
    if wait_for(["توصيلاتي", "Deliveries"], seconds=40):
        ensure_language()
        print("DRIVER HOME:", screen_texts(), flush=True)
        shot("driver-home")
        step("driver-open", ["بشندي", "تفاصيل", "التفاصيل"], wait=8)
        print("DRIVER ORDER:", screen_texts(), flush=True)
        # the delivery moves one step at a time: picked up, on the way, arrived, delivered
        for step_name, labels in (
            ("driver-pickup", ["علّم: استلمت الطلب", "Mark picked up"]),
            ("driver-enroute", ["علّم: في الطريق", "Mark on the way"]),
            ("driver-arrived", ["علّم: وصلت", "Mark arrived"]),
            ("driver-delivered", ["علّم: سلّمت", "Mark delivered"]),
        ):
            step(step_name, labels, wait=8, exact=True)
            print(f"AFTER {step_name}:", screen_texts()[:8], flush=True)

    # 5. finance sees the money side of the same order
    adb("shell", "pm", "clear", "com.app.mealflow")
    adb("shell", "pm", "grant", "com.app.mealflow", "android.permission.POST_NOTIFICATIONS")
    adb("shell", "am", "start", "-n", "com.app.mealflow/.MainActivity")
    time.sleep(18)
    dismiss_system_dialogs()
    set_field(["البريد الإلكتروني", "Email"], "finance@demo.local")
    set_field(["كلمة المرور", "Password"], "ChangeMe-123!", masked=True)
    tap(["تسجيل الدخول", "Sign in"], wait=16)
    if wait_for(["الرئيسية", "Home"], seconds=40):
        ensure_language()
        step("finance-work", ["شغلي النهاردة", "My work today"])
        step("finance-settlements", ["تسويات المدفوعات", "Payment settlements"], wait=8)
        print("FINANCE SETTLEMENTS:", screen_texts(), flush=True)
        import re as _re
        def pending_ids():
            return set(_re.findall(r"طلب ([0-9a-f]{8})", " ".join(screen_texts()))) | set(_re.findall(r"Order ([0-9a-f]{8})", " ".join(screen_texts())))
        before = pending_ids()
        print("PENDING BEFORE CONFIRM:", sorted(before), flush=True)
        step("finance-confirm", ["تأكيد التسوية", "Confirm settlement"], wait=10, exact=True)
        time.sleep(15)   # the list re-reads itself after the server answers
        after = pending_ids()
        print("AFTER SETTLEMENT CONFIRM:", screen_texts(), flush=True)
        print(("SETTLEMENT CONFIRMED: " + ", ".join(sorted(before - after))) if (before - after) else "SETTLEMENT NOT CONFIRMED:", before, "->", after, flush=True)
        adb("shell", "input", "keyevent", "4")
        time.sleep(3)
        step("finance-reports", ["التقارير والتحليلات", "Reports & analytics"], wait=8)
        print("FINANCE REPORTS:", screen_texts(), flush=True)
    logcat("vendor")
    print("DONE", flush=True)

main()

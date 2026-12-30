import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

serial, out = sys.argv[1], sys.argv[2]


def adb(*args, binary=False):
    done = subprocess.run(["adb", "-s", serial, *args], capture_output=True)
    return done.stdout if binary else done.stdout.decode("utf8", "replace")


def nodes():
    for _ in range(3):
        adb("shell", "uiautomator", "dump", "/sdcard/u.xml")
        text = adb("exec-out", "cat", "/sdcard/u.xml")
        try:
            return list(ET.fromstring(text).iter("node"))
        except ET.ParseError:
            time.sleep(0.5)
    return []


def find(label):
    found = nodes()
    exact = [n for n in found if label in (n.get("text"), n.get("content-desc"))]
    exact = exact or [n for n in found if n.get("content-desc", "").startswith(label + ", ")]
    if not exact:
        raise SystemExit(f"NOT FOUND: {label}")
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", exact[0].get("bounds")))
    return (x1 + x2) // 2, (y1 + y2) // 2


for step in sys.argv[3:]:
    verb, _, arg = step.partition(":")
    if verb == "tap":
        x, y = find(arg)
        adb("shell", "input", "tap", str(x), str(y))
        time.sleep(0.7)
    elif verb == "hold":
        x, y = find(arg)
        adb("shell", "input", "swipe", str(x), str(y), str(x), str(y), "800")
        time.sleep(1)
    elif verb == "drag":
        a, b = arg.split(">")
        (x1, y1), (x2, y2) = find(a), find(b)
        adb("shell", f"input motionevent DOWN {x1} {y1}; sleep 0.8; " + "; ".join(
            f"input motionevent MOVE {x1 + (x2 - x1) * i // 6} {y1 + (y2 - y1) * i // 6}" for i in range(1, 7)
        ) + f"; sleep 0.3; input motionevent UP {x2} {y2}")
        time.sleep(1)
    elif verb == "type":
        adb("shell", "input", "text", arg.replace(" ", "%s"))
        time.sleep(1)
    elif verb == "key":
        adb("shell", "input", "keyevent", arg)
        time.sleep(1)
    elif verb == "sh":
        print(adb("shell", arg).strip())
    elif verb == "wait":
        time.sleep(float(arg))
    elif verb == "shot":
        from PIL import Image
        import io
        image = Image.open(io.BytesIO(adb("exec-out", "screencap", "-p", binary=True))).convert("RGB")
        image.thumbnail((1000, 1000))
        image.save(f"{out}/{arg}.png")
    elif verb == "emu":
        adb("emu", *arg.split())
        time.sleep(3)
    elif verb == "has":
        print(arg, any(arg in (n.get("text") or "") or arg in (n.get("content-desc") or "") for n in nodes()))
    elif verb == "list":
        print([n.get("text") or n.get("content-desc") for n in nodes() if n.get("text") or n.get("content-desc")])

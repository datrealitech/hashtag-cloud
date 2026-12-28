"""Walks through the installed app the way a new user would, against the real backend.

Works on release builds, which allow no shortcuts such as run-as.

Usage: PYTHONPATH=tools python tools/device/smoke.py OUT_DIR   (from the repository root)
"""
import sys
import time

import device
from device import APP, Guest, back, grant_notifications, sh, shot, tap, wait_for

device.OUT = sys.argv[1]
name = f"smoke_{int(time.time()) % 10_000_000}"
start = f"am start -W -n {APP}/.MainActivity"

sh(f"pm clear {APP}")
grant_notifications()
sh(start)
tap("Terms of Use")  # The first match is the checkbox, the second the link.
tap("Privacy Policy")
tap("Continue as guest")
tap("Name")
sh("input text Smoke")
tap("Sign in")
wait_for("My hashtags")
friend = Guest("Friend")
try:
    tap("Add")
    tap("Create hashtag")
    tap("Hashtag name")
    sh(f"input text {name}")
    tap("Create")
    wait_for("Add files")

    tag = friend.rpc("try_join_hashtag", p_name=name)["id"]
    friend.upload(tag, "hello.txt", b"Hello from a friend", "text/plain")
    sh(f"am force-stop {APP}")
    sh(start)
    wait_for(f"#{name}")
    try:
        wait_for("hello", 5)
    except RuntimeError:
        tap(f"#{name}")  # Android did not restore the open hashtag.
    tap("hello")
    wait_for("Hello from a friend")
    shot("preview")
    back()
    tap("Menu")
    tap("Show QR code")
    wait_for("Done")
    shot("qr")
    back()
    tap("Menu")
    tap("Members")
    wait_for("Friend")
    back()
    wait_for("Add files")
    back()
    tap("Smoke")
    wait_for("My profile")
    time.sleep(1)
    sh("input swipe 500 1400 500 300 300")
    time.sleep(2)
    tap("Delete account")
    _, y = wait_for("Cancel")
    x = next(x for text, x, button_y in device.nodes() if text == "Delete" and abs(button_y - y) < 20)
    sh(f"input tap {x} {y}")
    wait_for("Continue as guest")
    print("smoke test passed")
finally:
    friend.delete()

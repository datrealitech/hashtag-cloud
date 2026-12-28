"""Screenshots the debug app on the connected emulator, with sample data.

Creates guest accounts on the backend named in gradle.properties and deletes
them, with everything they uploaded, at the end.

Usage: PYTHONPATH=tools python tools/screenshots/capture.py OUT_DIR   (from the repository root)
"""
import json
import subprocess
import sys
import tempfile
import time

import device
from device import APP, Guest, adb, back, grant_notifications, sh, shot, tap, wait_for

device.OUT = sys.argv[1]


def demo_status_bar():
    sh("settings put global sysui_demo_allowed 1")
    for command in (
        "enter",
        "clock -e hhmm 0900",
        "battery -e level 100 -e plugged false",
        "network -e wifi show -e level 4 -e mobile hide",
        "notifications -e visible false",
    ):
        sh(f"am broadcast -a com.android.systemui.demo -e command {command}")


def seed(guests, files):
    mai, linh, minh, an = guests
    read = lambda name: open(f"{files}/{name}", "rb").read()
    notes = b"Packing list\n\n- Warm jacket\n- Camera and spare battery\n- Cash for the night market\n- Umbrella\n"
    trip = mai.create("dalat_2026")
    design = linh.create("team_design", "sample-password")
    recipes = minh.create("recipes")
    invoices = mai.create("invoices", "sample-password")
    club = an.create("book_club")
    mai.create("class_12a")
    linh.create("photo_walk")
    for friend in (linh, minh, an):
        friend.rpc("try_join_hashtag", p_name="dalat_2026")
    for name in ("team_design", "recipes", "book_club"):
        mai.rpc("try_join_hashtag", p_name=name, p_password="sample-password")
    jpg, pdf, txt = "image/jpeg", "application/pdf", "text/plain"
    an.upload(trip, "packing list.txt", notes, txt)
    mai.upload(trip, "trip plan.pdf", read("plan.pdf"), pdf)
    linh.upload(trip, "hill coffee.jpg", read("coffee.jpg"), jpg)
    an.upload(trip, "night market.jpg", read("market.jpg"), jpg)
    minh.upload(trip, "Xuan Huong lake.jpg", read("lake.jpg"), jpg)
    linh.upload(trip, "tea hills.jpg", read("tea.jpg"), jpg)
    mai.upload(trip, "sunrise.jpg", read("sunrise.jpg"), jpg)
    linh.upload(design, "moodboard.jpg", read("tea.jpg"), jpg)
    linh.upload(design, "brief.pdf", read("plan.pdf"), pdf)
    minh.upload(recipes, "latte.jpg", read("coffee.jpg"), jpg)
    mai.upload(invoices, "december.pdf", read("plan.pdf"), pdf)
    an.upload(club, "chapter notes.txt", notes, txt)


def tour(mai):
    start = f"am start -W -n {APP}/.MainActivity"
    sh(f"pm clear {APP}")
    grant_notifications()
    demo_status_bar()
    sh(start)
    wait_for("Continue as guest")
    shot("login")

    sh(f"am force-stop {APP}")
    with tempfile.NamedTemporaryFile("w", suffix=".json") as file:
        json.dump(mai.session, file)
        file.flush()
        adb("push", file.name, "/data/local/tmp/session.json")
    sh("chmod 644 /data/local/tmp/session.json")
    sh(f"run-as {APP} sh -c 'mkdir -p files && cp /data/local/tmp/session.json files/session.json'")
    sh("rm /data/local/tmp/session.json")
    sh(start)
    wait_for("#dalat_2026")
    shot("home")

    tap("#dalat_2026")
    wait_for("sunrise")
    shot("hashtag", 6)
    tap("trip plan")
    wait_for("trip plan.pdf")
    shot("preview", 6)
    back()
    tap("Menu")
    tap("Members")
    wait_for("Minh")
    shot("members")
    back()
    tap("Menu")
    tap("Show QR code")
    wait_for("Done")
    shot("qr")
    back()
    wait_for("sunrise")
    back()
    tap("Mai")
    wait_for("My profile")
    shot("profile")
    back()
    wait_for("My hashtags")
    sh(f"am start -a android.intent.action.VIEW -d hashcloud://join/photo_walk {APP}")
    wait_for("Join hashtag")
    shot("join")


with tempfile.TemporaryDirectory() as files:
    subprocess.run([sys.executable, "tools/screenshots/sample_files.py", files], check=True)
    guests = []
    try:
        for name in ("Mai", "Linh", "Minh", "An"):
            guests.append(Guest(name))
        seed(guests, files)
        tour(guests[0])
    finally:
        for guest in guests:
            guest.delete()

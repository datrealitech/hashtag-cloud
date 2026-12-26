"""Screenshots the debug app on the connected emulator, with sample data.

Creates guest accounts on the backend named in gradle.properties and deletes
them, with everything they uploaded, at the end.

Usage: python tools/screenshots/capture.py OUT_DIR   (from the repository root)
"""
import json
import re
import subprocess
import sys
import tempfile
import time
import urllib.error
import urllib.parse
import urllib.request
import uuid

APP = "dev.realitech.hashcloud"
OUT = sys.argv[1]
CONFIG = dict(re.findall(r"^(\w+)=(.*)$", open("gradle.properties").read(), re.M))
URL, KEY = CONFIG["SUPABASE_URL"], CONFIG["SUPABASE_KEY"]


def http(method, path, body=None, token=None, mime="application/json"):
    data = body if isinstance(body, (bytes, type(None))) else json.dumps(body).encode()
    headers = {"apikey": KEY, "Prefer": "return=representation"}
    if data is not None:
        headers["Content-Type"] = mime
    if token:
        headers["Authorization"] = f"Bearer {token}"
    request = urllib.request.Request(URL + path, data, headers, method=method)
    try:
        text = urllib.request.urlopen(request, timeout=60).read()
    except urllib.error.HTTPError as e:
        raise RuntimeError(f"{method} {path}: {e.code} {e.read()[:300]}") from None
    return json.loads(text) if text else None


class Guest:
    def __init__(self, name):
        session = http("POST", "/auth/v1/signup", {})
        self.token = session["access_token"]
        self.session = {
            "access_token": self.token,
            "refresh_token": session["refresh_token"],
            "expires_at": int(time.time()) + session["expires_in"],
            "user_id": session["user"]["id"],
        }
        self.rpc("ensure_profile", p_name=name)

    def rpc(self, name, **args):
        return http("POST", f"/rest/v1/rpc/{name}", args, self.token)

    def create(self, name, password=None):
        tag = http("POST", "/rest/v1/hashtags", {"name": name}, self.token)[0]["id"]
        if password:
            self.rpc("set_hashtag_password", p_hashtag=tag, p_password=password)
        return tag

    def upload(self, tag, name, data, mime):
        file = str(uuid.uuid4())
        http("POST", f"/storage/v1/object/files/{tag}/{file}", data, self.token, mime)
        http("POST", "/rest/v1/files", {"id": file, "hashtag_id": tag, "name": name, "path": f"{tag}/{file}"}, self.token)

    def delete(self):
        for path in self.rpc("erasable_objects"):
            http("DELETE", f"/storage/v1/object/files/{path}", token=self.token)
        self.rpc("delete_account")


def adb(*args):
    return subprocess.run(["adb", *args], check=True, capture_output=True, timeout=120).stdout


def sh(command):
    return adb("shell", command).decode()


def nodes():
    sh("uiautomator dump /sdcard/ui.xml")
    for node in re.findall(r"<node [^>]*>", sh("cat /sdcard/ui.xml")):
        label = re.search(r' text="([^"]*)"', node)[1] or re.search(r'content-desc="([^"]*)"', node)[1]
        x1, y1, x2, y2 = map(int, re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node).groups())
        yield label, (x1 + x2) // 2, (y1 + y2) // 2


def wait_for(label, timeout=60):
    end = time.time() + timeout
    seen = []
    while time.time() < end:
        try:
            seen = list(nodes())
        except subprocess.CalledProcessError:
            seen = []  # The screen was still moving.
        for text, x, y in seen:
            if text == label:
                return x, y
        time.sleep(1)
    shot("failure")
    raise RuntimeError(f"{label!r} not on screen, only {[text for text, _, _ in seen if text]}")


def tap(label):
    x, y = wait_for(label)
    sh(f"input tap {x} {y}")


def shot(name, settle=2.5):
    time.sleep(settle)
    open(f"{OUT}/{name}.png", "wb").write(adb("exec-out", "screencap", "-p"))
    print("captured", name, flush=True)


def back():
    sh("input keyevent 4")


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
    sh(f"pm grant {APP} android.permission.POST_NOTIFICATIONS")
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

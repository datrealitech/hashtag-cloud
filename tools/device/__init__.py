"""Guest accounts on the backend and control of the connected emulator, for the scripts in tools/."""
import json
import re
import subprocess
import time
import urllib.error
import urllib.request
import uuid

APP = "dev.realitech.hashcloud"
OUT = "."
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
        if any("isn't responding" in text for text, _, _ in seen):
            # A slow emulator stalls its own launcher; wait it out.
            for text, x, y in seen:
                if text == "Wait":
                    sh(f"input tap {x} {y}")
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


def grant_notifications():
    """Keeps the system's permission prompt out of the way; Android 12 and older have none."""
    try:
        sh(f"pm grant {APP} android.permission.POST_NOTIFICATIONS")
    except subprocess.CalledProcessError:
        pass

#!/usr/bin/env python3
"""Tries the release APK on a connected emulator, for what unit tests can't see: shrinking, updating, real alarms.

Usage: phone-test.py <debug.apk> <release.apk>. It removes MyVoice from the emulator first, so it refuses real phones.
"""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ElementTree

APP = "com.myvoice.app"


def adb(*args, check=True):
    result = subprocess.run(["adb", *args], capture_output=True, text=True, timeout=180)
    if check and result.returncode != 0:
        raise SystemExit(f"adb {' '.join(args)} failed: {result.stdout}{result.stderr}")
    return result.stdout


def shell(command, check=True):
    return adb("shell", command, check=check)


def screen():
    """The texts and descriptions on the screen, with the middle of each."""
    shell("uiautomator dump /sdcard/screen.xml", check=False)
    xml = shell("cat /sdcard/screen.xml", check=False)
    found = []
    try:
        nodes = list(ElementTree.fromstring(xml[xml.index("<?xml"):]).iter("node"))
    except (ValueError, ElementTree.ParseError):
        return found
    for node in nodes:
        left, top, right, bottom = map(int, re.findall(r"\d+", node.get("bounds")))
        for text in (node.get("text"), node.get("content-desc")):
            if text:
                found.append((text, (left + right) // 2, (top + bottom) // 2))
    return found


def close_foreign_dialog(now):
    """A slow emulator complains about its own apps, such as the launcher. The same about MyVoice is a failure."""
    stuck = [text for text, _, _ in now if "isn't responding" in text or "keeps stopping" in text]
    if any("MyVoice" in text for text in stuck):
        raise SystemExit(f"FAILED: {stuck}")
    for text, x, y in now:
        if stuck and text in ("Wait", "Close app"):
            print("    closed a dialog:", stuck[0])
            shell(f"input tap {x} {y}")
            return


def wait_for(text, seconds=40):
    end = time.time() + seconds
    while True:
        now = screen()
        for found, x, y in now:
            if text.lower() in found.lower():
                return x, y
        close_foreign_dialog(now)
        if time.time() > end:
            raise SystemExit(f"FAILED: '{text}' never appeared. On the screen: {[t for t, _, _ in now]}")
        time.sleep(1)


def tap(text):
    x, y = wait_for(text)
    shell(f"input tap {x} {y}")


def scroll_to(text):
    for _ in range(12):
        now = screen()
        if any(text.lower() in found.lower() for found, _, _ in now):
            time.sleep(1)
            return
        close_foreign_dialog(now)
        shell("input swipe 300 1000 300 500 400")
    raise SystemExit(f"FAILED: could not scroll to '{text}'")


def wait_until(what, condition, seconds):
    end = time.time() + seconds
    while not condition():
        if time.time() > end:
            raise SystemExit(f"FAILED: {what}")
        time.sleep(2)


def share(words):
    shell(f"am start -W -n {APP}/.MainActivity -a android.intent.action.SEND -t text/plain "
          f"--es android.intent.extra.TEXT '{words}'")


def open_app():
    return shell(f"am start -W -n {APP}/.MainActivity -a android.intent.action.MAIN -c android.intent.category.LAUNCHER")


def crashes():
    log = adb("logcat", "-b", "crash", "-d", check=False)
    return log if APP in log else ""


def check(name):
    if crashes():
        raise SystemExit(f"FAILED: crashed during '{name}'")
    print(f"ok  {name}", flush=True)


def main(debug_apk, release_apk):
    if shell("getprop ro.hardware").strip() not in ("ranchu", "goldfish"):
        raise SystemExit("This is not an emulator.")
    api = int(shell("getprop ro.build.version.sdk"))
    print(f"Android API {api}")
    adb("logcat", "-b", "all", "-c", check=False)
    adb("uninstall", APP, check=False)

    adb("install", debug_apk)
    if api >= 33:
        shell(f"pm grant {APP} android.permission.POST_NOTIFICATIONS")
    share("The door is green")
    wait_for("Copy all")
    check("text shared from another app becomes a sorted dump")

    # Nobody updates an app from inside it. Android also closes its old window a moment after the update.
    shell("input keyevent KEYCODE_HOME")
    adb("install", "-r", release_apk)
    time.sleep(5)
    open_app()
    wait_for("The door is green")
    check("the release build installs over the debug build and keeps the dumps")

    shell(f"am force-stop {APP}")
    print("    cold start:", re.search(r"TotalTime: (\d+)", open_app()).group(1), "ms")

    share("I need to buy milk in 1 minute")
    wait_for("Buy milk in 1 minute")
    shell("input keyevent KEYCODE_HOME")
    time.sleep(2)
    # Like Android freeing memory. Unlike "force-stop", which also drops the alarms.
    shell(f"am kill {APP}")
    wait_until("the app was not killed", lambda: not shell(f"pidof {APP}", check=False).strip(), 20)
    wait_until("the reminder never came", lambda: "Buy milk" in shell("dumpsys notification --noredact"), 120)
    check("a reminder comes on time after the app was killed")
    # The reminder lies over the top of the screen for a few seconds, where the Back button is.
    time.sleep(8)

    open_app()
    wait_for("Buy milk in 1 minute")
    check("the app comes back to the same screen after it was killed")

    tap("Blue")
    time.sleep(1)
    wait_for("Buy milk in 1 minute")
    check("a note gets a color")

    tap("Back")
    tap("Review")
    wait_for("Daily review")
    tap("Back")
    check("daily review")

    tap("New section")
    wait_for("Name")
    shell("input text Garden")
    tap("Save")
    wait_for("Nothing here yet")
    tap("All")
    wait_for("Buy milk in 1 minute")
    check("the owner makes a section")

    shell("svc wifi disable; svc data disable")
    tap("Settings")
    tap("Appearance")
    tap("Black")
    # Android opens the window again when an app changes between light and dark.
    time.sleep(4)
    wait_for("Text size")
    tap("Back")
    wait_for("Power button")
    check("the theme can be changed")

    scroll_to("Gemini API key")
    tap("Gemini API key")
    shell("input text not-a-real-key-1234")
    shell("input keyevent KEYCODE_BACK")
    scroll_to("Check and save key")
    tap("Check and save key")
    wait_for("Key ending in 1234")
    shell("svc wifi enable; svc data enable")
    check("the key is encrypted by the phone's keystore")

    scroll_to("Save a backup")
    tap("Save a backup")
    # The phone's own file screen. Its button is "SAVE" or "Save".
    wait_for(".zip")
    save = [(x, y) for text, x, y in screen() if text.lower() == "save"]
    shell("input tap %d %d" % save[-1])
    scroll_to("Saved 2 dumps")
    check("a backup is saved")

    shell(f"pm grant {APP} android.permission.RECORD_AUDIO")
    shell(f"cmd role add-role-holder android.app.role.ASSISTANT {APP}")
    if APP not in shell("cmd role get-role-holders android.app.role.ASSISTANT" if api >= 33 else "dumpsys role"):
        raise SystemExit("FAILED: Android does not accept MyVoice as the assistant")
    shell("input keyevent KEYCODE_HOME")
    time.sleep(2)
    shell("input keyevent KEYCODE_ASSIST")
    wait_for("Discard")
    check("the assistant button opens MyVoice listening")

    tap("Done")
    time.sleep(4)
    check("listening ends")


if __name__ == "__main__":
    try:
        main(*sys.argv[1:])
    except SystemExit:
        print(crashes())
        print(shell("logcat -d | grep -E 'myvoice|MyVoice' | tail -60", check=False))
        raise

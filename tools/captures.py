#!/usr/bin/env python3
"""Take the README screenshots on a connected emulator with the debug build installed and demo ascents."""
import json, pathlib, re, subprocess, time

APP = "io.github.lemonade1921.centcims"
ROOT = pathlib.Path(__file__).resolve().parent.parent
OUT = ROOT / "docs/captures"


def adb(*args, **kw):
    return subprocess.run(["adb", *args], check=True, capture_output=True, **kw).stdout


def shell(cmd):
    return adb("shell", cmd).decode()


def private(path, text):
    adb("shell", f"run-as {APP} sh -c 'mkdir -p {path.rsplit('/', 1)[0]} && cat > {path}'", input=text.encode())


def settings(**values):
    rows = "".join(f'<boolean name="{k}" value="{str(v).lower()}" />' if isinstance(v, bool)
                   else f'<string name="{k}">{v}</string>' for k, v in values.items())
    private("shared_prefs/settings.xml", f"<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>{rows}</map>")


def find(text, tries=20):
    for _ in range(tries):
        try:
            shell("uiautomator dump /sdcard/ui.xml")
            ui = shell("cat /sdcard/ui.xml")
        except subprocess.CalledProcessError:
            ui = ""
        spots = re.findall(rf'(?:text|content-desc)="{re.escape(text)}"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', ui)
        if spots:
            x0, y0, x1, y1 = map(int, spots[-1])  # the navigation bar comes last
            return (x0 + x1) // 2, (y0 + y1) // 2
        time.sleep(2)
    shot("error")
    raise SystemExit(f"Not on screen: {text}")


def tap(text, wait=3):
    shell("input tap %d %d" % find(text))
    time.sleep(wait)


def shot(name):
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p"))


def start(wait=6):
    shell(f"am force-stop {APP}")
    shell(f"am start -W -n {APP}/.MainActivity")
    time.sleep(wait)


def demo():
    summits = json.loads((ROOT / "app/src/main/assets/summits.json").read_text())
    essential = [s for s in summits if s["essential"]]
    other = [s for s in summits if not s["essential"]]
    picked = essential[::2] + essential[1::12] + other[::19]
    rows = [{"summitId": s["id"], "date": f"{2022 + i % 5}-{4 + i % 7:02}-{1 + i * 7 % 28:02}", "note": "", "id": f"demo-{i}"}
            for i, s in enumerate(picked)]
    private("files/ascents.json", json.dumps({"format": "100cims-ascents", "version": 1, "ascents": rows}))


shell(f"pm clear {APP}")
shell("settings put global sysui_demo_allowed 1")
for extra in ("enter", "clock -e hhmm 0930", "battery -e level 100 -e plugged false", "network -e wifi show -e level 4 -e mobile hide",
              "notifications -e visible false"):
    shell(f"am broadcast -a com.android.systemui.demo -e command {extra}")
demo()
settings(theme="Light")
start(40)
shot("mapa")
tap("Cims"); shot("cims")
tap("Balandrau"); shot("cim")
tap("Mapa", 25); shot("mapa-detall")
tap("Progrés"); shot("progres")
tap("Ajustos"); shot("ajustos")
settings(theme="Dark", black=True)
start(25)
shot("mapa-fosc")
tap("Progrés"); shot("progres-fosc")
tap("Ajustos"); shot("ajustos-fosc")
if shell(f"pidof {APP}").strip() == "":
    raise SystemExit("The app is not running any more")

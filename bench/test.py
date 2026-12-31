import json, subprocess, time, re, pathlib
src=open('tools/captures.py').read().split('shell(f"pm clear {APP}")')[0]
src=src.replace('pathlib.Path(__file__).resolve().parent.parent','pathlib.Path(".").resolve()').replace('"docs/captures"','"out"')
exec(src)
log=[]
def say(x): print(x,flush=True); log.append(x); open('result.txt','w').write('\n'.join(log))
_f=find
def find(text,tries=5): return _f(text,tries)
pid=lambda: subprocess.run(["adb","shell",f"pidof {APP}"],capture_output=True,text=True).stdout.strip()
def rec(name,fn):
    p=subprocess.Popen(["adb","shell",f"screenrecord --size 540x1200 --bit-rate 6000000 /sdcard/{name}.mp4"])
    time.sleep(2); fn(); time.sleep(2); shell("pkill -2 screenrecord"); p.wait(20); time.sleep(1); adb("pull",f"/sdcard/{name}.mp4",f"{name}.mp4")
shell("settings put global hide_error_dialogs 1"); shell("am force-stop com.google.android.apps.nexuslauncher")
try:
    start(35); shot("1-mapa"); p0=pid()
    tap("Cims",4); shot("2-cims")
    pos={t:find(t) for t in ("Mapa","Cims","Progrés","Ajustos")}; say(str(pos))
    tap("Progrés",4)
    pos2={t:find(t) for t in ("Mapa","Cims","Ajustos")}
    hold=lambda t,ms=250: shell("input swipe %d %d %d %d %d"%(*pos[t],*pos[t],ms))
    def tabs():
        for t in ("Cims","Ajustos","Progrés","Ajustos"): shell("input swipe %d %d %d %d 300"%(*find(t),*_last)) if False else tap(t,1)
    rec("tabs",tabs)
    tap("Cims",3)
    def item():
        x,y=find("Alt de Juclar"); shell(f"input swipe {x} {y} {x} {y} 500"); time.sleep(3); tap("Registra l’ascensió",2); tap("Desa",2)
    rec("ascent",item); shot("3-sheet"); shell("input keyevent KEYCODE_BACK"); time.sleep(2)
    # scroll to the end: the last rows must clear the floating bar
    tap("Ajustos",3)
    for _ in range(3): shell("input swipe 540 1700 540 500 200")
    time.sleep(2); shot("4-ajustos-end")
    tap("Progrés",3)
    for _ in range(25): shell("input swipe 540 1900 540 300 80")
    time.sleep(3); shot("5-progres-end")
    # hammer the tabs, in and out of the map, without waiting for the animations
    import random; random.seed(1)
    w=[v for v in pos.values()]
    for _ in range(80): shell("input tap %d %d"%random.choice(w))
    time.sleep(15); shot("6-after-hammer"); tap("Mapa",20) if True else None; shot("7-map-again")
    say(f"same process: {p0==pid()} ({pid()})")
    shell("settings put global animator_duration_scale 0"); start(20); tap("Progrés",2); shot("8-no-animations"); say("alive: "+pid())
except BaseException as e:
    say("STOP "+repr(e)[:300]); shot("stop")
crash=subprocess.run("adb logcat -d -b crash | tail -25",shell=True,capture_output=True,text=True).stdout; say("crash log: "+(crash.strip() or "empty"))

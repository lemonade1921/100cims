import sys, json, subprocess, time, re
src=open('tools/captures.py').read().split('shell(f"pm clear {APP}")')[0]
import pathlib
src=src.replace('pathlib.Path(__file__).resolve().parent.parent','pathlib.Path(".").resolve()').replace('"docs/captures"','"out"')
exec(src)
log=[]
def say(x): print(x,flush=True); log.append(x); open('result.txt','w').write('\n'.join(log))
F="/sdcard/Documents/cims/100cims-copia.json"
s=json.load(open('app/src/main/assets/summits.json'))
rows=[{"summitId":x["id"],"date":"2025-05-01","note":"","id":f"t{i}"} for i,x in enumerate(s[:7])]
pathlib.Path('in.json').write_text(json.dumps({"format":"100cims-ascents","version":1,"ascents":rows}))
def pick():
    tap("Còpia automàtica",6); shot("picker")
    ui=""
    for t in ("USE THIS FOLDER","Use this folder"):
        try: tap(t,4); break
        except SystemExit: pass
    for t in ("ALLOW","Allow"):
        try: tap(t,6); break
        except SystemExit: pass
_f=find
def find(text,tries=4): return _f(text,tries)
try:
    shell("mkdir -p /sdcard/Documents/cims"); adb("push","in.json",F)
    start(40); shot("1-mapa"); say("alive after map: "+shell(f"pidof {APP}").strip())
    tap("Ajustos",3)
    # open the picker directly inside the folder is not possible, so walk to it
    tap("Còpia automàtica",6); shot("2-picker")
    shell("uiautomator dump /sdcard/ui.xml"); ui=shell("cat /sdcard/ui.xml"); say("picker texts: "+"|".join(t for t in re.findall(r'text="([^"]+)"',ui))[:400])
    for t in ("Documents","cims"):
        try: tap(t,4)
        except SystemExit: say("no "+t)
    shot("3-folder")
    for opts in (("USE THIS FOLDER","Use this folder","UTILITZA AQUESTA CARPETA"),("ALLOW","Allow","PERMET")):
        for t in opts:
            try: _p=_f(t,1)
            except SystemExit: continue
            shell("input tap %d %d"%_p); time.sleep(4); say("tapped "+t); break
    time.sleep(3); shot("4-ajustos")
    j=json.loads(shell("cat "+F)); say(f"backup after restore: {len(j['ascents'])} ascents, pretty={'    ' in shell('cat '+F)}, files={shell('ls /sdcard/Documents/cims').split()}")
    tap("Progrés",3); shot("5-progres")
    tap("Cims",3); tap(s[0]["name"],3); shot("6-sheet")
    tap("Afegeix una altra ascensió",3); shot("7-form")
    tap("Desa",3); shot("8-saved"); j=json.loads(shell("cat "+F)); say(f"backup after a new ascent: {len(j['ascents'])}")
    start(20); tap("Ajustos",3); tap("Fosc",2); tap("Fons negre",2); tap("Relleu al mapa",2); shot("9-dark"); tap("Mapa",20); shot("10-map-norelief")
    start(15); tap("Ajustos",3); shot("11-persisted")
    shell(f"rm -r /sdcard/Documents/cims"); tap("Cims",3); tap(s[1]["name"],3); tap("Afegeix una altra ascensió",3); tap("Desa",3); shell("input keyevent KEYCODE_BACK"); time.sleep(2); 
    start(10); tap("Ajustos",3); shot("12-folder-gone"); say("alive at end: "+shell(f"pidof {APP}").strip())
except BaseException as e:
    say("STOP "+repr(e)[:300]); shot("stop")
crash=subprocess.run("adb logcat -d -b crash | tail -25",shell=True,capture_output=True,text=True).stdout; say("crash log: "+(crash.strip() or "empty"))

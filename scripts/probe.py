import subprocess, os, json, time, urllib.request
from concurrent.futures import ThreadPoolExecutor
from PIL import Image, ImageDraw
UA="Mozilla/5.0 (Linux; Android 12; SmartTV) AppleWebKit/537.36 Chrome/120 Safari/537.36"
I=json.load(open("scripts/probe_input.json")); O="reports/k3/f2"; os.makedirs(O,exist_ok=True)
def ch(a):
    i,(n,u)=a; f=f"/tmp/c{i}.jpg"; err=""
    for k in range(2):
        try: err=subprocess.run(["ffmpeg","-loglevel","error","-y","-user_agent",UA,"-i",u,"-frames:v","1","-vf","scale=240:135",f],timeout=50,capture_output=True,text=True).stderr[-120:]
        except subprocess.TimeoutExpired: err="timeout"
        if os.path.exists(f): break
        time.sleep(3)
    return {"name":n,"url":u,"frame":os.path.exists(f),"err":err}
T=(0.15,0.35,0.5,0.7)
def fl(a):
    n,(i,u)=a; r={"id":i,"url":u,"n":n,"ok":False}
    try:
        p=json.loads(subprocess.run(["ffprobe","-v","error","-show_entries","format=duration,size:stream=codec_name,width,height","-of","json",u],capture_output=True,text=True,timeout=90).stdout)
        r["dur"]=float(p["format"]["duration"]); r["size"]=int(p["format"].get("size",0)); r["streams"]=[(s.get("codec_name"),s.get("height")) for s in p["streams"]]
        for k,t in enumerate(T):
            f=f"{O}/{n}_{k}.jpg"
            try: subprocess.run(["ffmpeg","-loglevel","error","-y","-ss",str(r["dur"]*t),"-i",u,"-frames:v","1","-vf","thumbnail=30,scale=480:270:force_original_aspect_ratio=increase,crop=480:270:(iw-480)/2:(ih-270)/3","-q:v","5",f],timeout=90,capture_output=True)
            except subprocess.TimeoutExpired: pass
            r["ok"]=r["ok"] or os.path.exists(f)
    except Exception as e: r["err"]=str(e)[:120]
    return r
with ThreadPoolExecutor(6) as ex: C=list(ex.map(ch,enumerate(I["L"])))
with ThreadPoolExecutor(12) as ex: R=list(ex.map(fl,enumerate(I["F"])))
json.dump({"C":C,"F":R},open("reports/probe.json","w"),indent=1)
G=[(i,o) for i,o in enumerate(C) if o["frame"]]
im=Image.new("RGB",(7*240,155*max(1,(len(G)+6)//7))); d=ImageDraw.Draw(im)
for p,(i,o) in enumerate(G): im.paste(Image.open(f"/tmp/c{i}.jpg"),(p%7*240,p//7*155)); d.text((p%7*240+4,p//7*155+138),o["name"],fill="yellow")
im.save("reports/k3/probe.jpg",quality=85)

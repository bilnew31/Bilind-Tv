import subprocess, os, json, time
from PIL import Image, ImageDraw
UA="Mozilla/5.0 (Linux; Android 12; SmartTV) AppleWebKit/537.36 Chrome/120 Safari/537.36"
L=[]
# لینکێ پەخشێ ژ ماڵپەرێ فەرمی یێ Asharq (کەنالێ بێ پارە)
import re, urllib.request
from urllib.parse import urljoin
def g(u):
    try: return urllib.request.urlopen(urllib.request.Request(u,headers={"User-Agent":UA}),timeout=20).read(4000000).decode("utf-8","ignore")
    except Exception as e: print("ERR",u,e); note.append([u,str(e)]); return ""
note=[]
for nm,pg in (("disc","https://now.asharq.com/live/discovery/"),("doc","https://now.asharq.com/live/documentary/")):
    h=g(pg); note.append([pg,len(h)])
    txt=h
    for j in re.findall(r'src="([^"]+\.js[^"]*)"',h)[:40]:
        if "asharq" in urljoin(pg,j): txt+=g(urljoin(pg,j))
    for u in sorted(set(re.findall(r'https?:[^"\'\s<>]+?\.m3u8[^"\'\s<>]*',txt.replace("\\u002F","/").replace("\\/","/")))):
        if u not in [x[1] for x in L] and len(L)<9: L.append((nm+" page",u))
note.append(["found",L[:]])
for n,u in (("live-discovery","https://live-discovery.asharq.com/asharq.m3u8"),("live-discovery2","https://live-discovery.asharq.com/discovery.m3u8"),
 ("live-documentary","https://live-documentary.asharq.com/asharq.m3u8"),("live-documentary2","https://live-documentary.asharq.com/documentary.m3u8"),
 ("news-disc","https://live-news.asharq.com/discovery.m3u8"),("news-doc","https://live-news.asharq.com/documentary.m3u8")): L.append((n,u))
L=L[:16]
im=Image.new("RGB",(4*400,4*250)); d=ImageDraw.Draw(im); out=[]
for i,(n,u) in enumerate(L):
    f=f"/tmp/p{i}.jpg"; err=""
    for k in range(2):
        try: err=subprocess.run(["ffmpeg","-loglevel","error","-y","-user_agent",UA,"-i",u,"-frames:v","1","-vf","scale=400:225",f],timeout=45,capture_output=True,text=True).stderr[-160:]
        except subprocess.TimeoutExpired: err="timeout"
        if os.path.exists(f): break
        time.sleep(5)
    if os.path.exists(f): im.paste(Image.open(f),(i%4*400,i//4*250))
    d.text((i%4*400+4,i//4*250+228),n,fill="yellow"); out.append({"name":n,"url":u,"frame":os.path.exists(f),"err":err})
os.makedirs("reports/k3",exist_ok=True); im.save("reports/k3/probe.jpg",quality=88); out.append({"name":"note","url":"","frame":False,"err":json.dumps(note)}); json.dump(out,open("reports/probe.json","w"),indent=1)

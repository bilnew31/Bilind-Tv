import subprocess, os, json, time, urllib.request, urllib.parse
from PIL import Image, ImageDraw
UA="Mozilla/5.0 (Linux; Android 12; SmartTV) AppleWebKit/537.36 Chrome/120 Safari/537.36"
def get(u,n=6_000_000,t=60): return urllib.request.urlopen(urllib.request.Request(u,headers={"User-Agent":UA}),timeout=t).read(n)
out={}
for n in ("Parwardayi_Duhok","Parwardayi_Hawler","Parwarda"):
    b=f"https://parwarda.unitedmixmedia.tv/{n}/"
    try:
        m=get(b+"index.m3u8").decode(); s=[l for l in m.splitlines() if l and l[0]!="#"][0]; u=urllib.parse.urljoin(b,s)
        v=get(u).decode(); seg=urllib.parse.urljoin(u,[l for l in v.splitlines() if l and l[0]!="#"][-1])
        t0=time.time()
        try: d=get(seg,t=90); out[n]=f"variant {s} seg {len(d)} bytes in {time.time()-t0:.1f}s"
        except Exception as e: out[n]=f"variant {s} segfail {e} after {time.time()-t0:.1f}s"
    except Exception as e: out[n]=f"fail {e}"
L=[("dunya","http://dunyahd.ddns.net/live/DunyaHd/index.m3u8"),("kurd7","http://avrstream.com:1935/live/Kurd7HD/playlist.m3u8"),("rehber","https://cdn4.yayin.com.tr/rehbertv/index.m3u8"),("trtarabi","https://tv-trtarabi.medya.trt.com.tr/master.m3u8")]
im=Image.new("RGB",(3*640,4*360))
for r,(n,u) in enumerate(L):
    for c in range(3):
        f=f"/tmp/{n}{c}.png"
        try: p=subprocess.run(["ffmpeg","-loglevel","error","-y","-user_agent",UA,"-i",u,"-frames:v","1","-update","1",f],timeout=60,capture_output=True,text=True); out.setdefault(n,p.stderr[-200:])
        except Exception as e: out[n]=str(e)[:80]
        if os.path.exists(f): im.paste(Image.open(f).convert("RGB").resize((640,360)),(c*640,r*360))
        time.sleep(25)
os.makedirs("reports/k3",exist_ok=True); im.save("reports/k3/probe.jpg",quality=88)
if os.path.exists("/tmp/kurd70.png"): Image.open("/tmp/kurd70.png").convert("RGB").save("reports/k3/kurd7.png")
if os.path.exists("/tmp/rehber0.png"): Image.open("/tmp/rehber0.png").convert("RGB").save("reports/k3/rehber.png")
json.dump(out,open("reports/probe.json","w"),indent=1); print(out)

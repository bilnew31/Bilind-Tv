"""تاقیکرنا هوور یا چەند لینکان: وێنە + ئەگەرێ خەلەتیێ. تنێ ڕاپۆرت."""
import subprocess, os, json, urllib.request
from PIL import Image, ImageDraw
UA="Mozilla/5.0 (Linux; Android 12; SmartTV) AppleWebKit/537.36 Chrome/120 Safari/537.36"
L=[("Parwarda Duhok","https://parwarda.unitedmixmedia.tv/Parwardayi_Duhok/tracks-v2a1/mono.m3u8"),
("Parwarda Duhok idx","https://parwarda.unitedmixmedia.tv/Parwardayi_Duhok/index.m3u8"),
("Parwarda Hawler","https://parwarda.unitedmixmedia.tv/Parwardayi_Hawler/tracks-v2a1/mono.m3u8"),
("Parwarda Slemani","https://parwarda.unitedmixmedia.tv/Parwarda/tracks-v2a1/mono.m3u8"),
("Kurd7","http://avrstream.com:1935/live/Kurd7HD/playlist.m3u8"),
("Hormzyar","http://avrstream.com:1935/live/HormzyarHD/playlist.m3u8"),
("Rehber","https://cdn4.yayin.com.tr/rehbertv/tracks-v1a1/mono.m3u8"),
("Bnar Family","https://cdn.karwan.tv/bnar-family/index.m3u8"),
("Bnar Action","https://cdn.karwan.tv/bnar-action/index.m3u8"),
("Dunya HD","http://dunyahd.ddns.net/live/DunyaHd/index.m3u8"),
("Benar (in app)","https://183.giatvcdn.com/ssh101/ssh101/binertvzaxo/playlist.m3u8"),
("Biner karwan","https://cdn.karwan.tv/biner-zaxo/index.m3u8")]
im=Image.new("RGB",(4*320,3*204)); d=ImageDraw.Draw(im); out=[]
for i,(n,u) in enumerate(L):
    f=f"/tmp/p{i}.jpg"; err=""
    try:
        t=urllib.request.urlopen(urllib.request.Request(u,headers={"User-Agent":UA}),timeout=15).read(3000).decode("utf8","ignore")
    except Exception as e: t=f"ERR {e}"
    try:
        r=subprocess.run(["ffmpeg","-loglevel","error","-y","-user_agent",UA,"-i",u,"-frames:v","1","-vf","scale=320:180",f],timeout=80,capture_output=True,text=True); err=r.stderr[-400:]
    except subprocess.TimeoutExpired: err="timeout"
    ok=os.path.exists(f)
    if ok: im.paste(Image.open(f),(i%4*320,i//4*204))
    d.text((i%4*320+4,i//4*204+184),n,fill="yellow")
    out.append({"name":n,"url":u,"frame":ok,"err":err,"head":t[:700]})
os.makedirs("reports/k3",exist_ok=True); im.save("reports/k3/probe.jpg"); json.dump(out,open("reports/probe.json","w"),ensure_ascii=False,indent=1)

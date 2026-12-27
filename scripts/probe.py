import subprocess, os, json, time
from PIL import Image, ImageDraw
UA="Mozilla/5.0 (Linux; Android 12; SmartTV) AppleWebKit/537.36 Chrome/120 Safari/537.36"
L=[("INEWS","https://live.i-news.tv/hls/stream.m3u8"),("Al Rasheed","https://media1.livaat.com/static/AL-RASHEED-HD/playlist.m3u8"),
("Mahdawioun","https://live.mahdawioun.tv/stream/mahdawioun/playlist.m3u8"),("Manu Chat","https://vmi747311.contaboserver.net/hls/livetv.m3u8"),
("Marjaeyat FA","https://livefa.marjaeyattv.com/mtv_fa/playlist.m3u8"),("Kurd7 http","http://avrstream.com:1935/live/Kurd7HD/playlist.m3u8"),
("Kurd7 https","https://avr.host247.net/live/Kurd7HD/playlist.m3u8"),("Rehber","https://cdn4.yayin.com.tr/rehbertv/index.m3u8")]
im=Image.new("RGB",(4*400,2*250)); d=ImageDraw.Draw(im); out=[]
for i,(n,u) in enumerate(L):
    f=f"/tmp/p{i}.jpg"; err=""
    for k in range(2):
        try: err=subprocess.run(["ffmpeg","-loglevel","error","-y","-user_agent",UA,"-i",u,"-frames:v","1","-vf","scale=400:225",f],timeout=45,capture_output=True,text=True).stderr[-160:]
        except subprocess.TimeoutExpired: err="timeout"
        if os.path.exists(f): break
        time.sleep(5)
    if os.path.exists(f): im.paste(Image.open(f),(i%4*400,i//4*250))
    d.text((i%4*400+4,i//4*250+228),n,fill="yellow"); out.append({"name":n,"url":u,"frame":os.path.exists(f),"err":err})
os.makedirs("reports/k3",exist_ok=True); im.save("reports/k3/probe.jpg",quality=88); json.dump(out,open("reports/probe.json","w"),indent=1)

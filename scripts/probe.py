import subprocess, os, json, time
from PIL import Image, ImageDraw
UA="Mozilla/5.0 (Linux; Android 12; SmartTV) AppleWebKit/537.36 Chrome/120 Safari/537.36"
L=[('Mostanad', 'https://ncdn.telewebion.ir/mostanad/live/playlist.m3u8'), ('Asharq Doc plain', 'https://svs.itworkscdn.net/asharqdocumentarylive/asharqdocumentary.smil/playlist.m3u8'), ('Asharq Disc plain', 'https://svs.itworkscdn.net/asharqdiscoverylive/asharqd.smil/playlist.m3u8'), ('Asharq Doc again', 'https://svs.itworkscdn.net/asharqdocumentarylive/asharqdocumentary.smil/playlist_dvr.m3u8'), ('Asharq Disc again', 'https://svs.itworkscdn.net/asharqdiscoverylive/asharqd.smil/playlist_dvr.m3u8'), ('Asharq News in app', 'https://live-news.asharq.com/asharq.m3u8'), ('AJ Doc thehlive', 'https://live-hls-web-ajd-fa.thehlive.com/AJD/index.m3u8'), ('AJ Doc v3', 'https://live-hls-apps-ajd-v3-fa.getaj.net/AJD/index.m3u8'), ('TRT Haber control', 'https://tv-trthaber.medya.trt.com.tr/master.m3u8'), ('TRT Belgesel again', 'https://tv-trtbelgesel.medya.trt.com.tr/master.m3u8'), ('Karbala Doc in app', 'https://ktvlive.online/stream/hls/ch3.m3u8'), ('Ch4Teen Doc in app', 'https://ch14.tv/live/ch4teendoc/playlist.m3u8')]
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
os.makedirs("reports/k3",exist_ok=True); im.save("reports/k3/probe.jpg",quality=88); json.dump(out,open("reports/probe.json","w"),indent=1)

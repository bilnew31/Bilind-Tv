import subprocess, os, json, time
from PIL import Image, ImageDraw
UA="Mozilla/5.0 (Linux; Android 12; SmartTV) AppleWebKit/537.36 Chrome/120 Safari/537.36"
L=[('Bahrain TV', 'https://5c7b683162943.streamlock.net/live/ngrp:bahraintvmain_all/playlist.m3u8'), ('Saudi Quran', 'https://cdn-globecast.akamaized.net/live/eds/saudi_quran/hls_roku/index.m3u8'), ('Saudi Sunnah', 'https://cdn-globecast.akamaized.net/live/eds/saudi_sunnah/hls_roku/index.m3u8'), ('Thikrayat', 'https://shd-gcp-live.edgenextcdn.net/live/bitmovin-thikrayat/8cfa8fe0c96275735745b89c683b27e3/index.m3u8'), ('Qatar TV', 'https://qatartv.akamaized.net/hls/live/20000609/qtv1/master.m3u8'), ('Qatar TV qna', 'https://streamer1.qna.org.qa/148133273_live/148133273_63.sdp/playlist.m3u8'), ('KTV1', 'https://cdn-globecast.akamaized.net/live/eds/kuwait_tv1/hls_roku/index.m3u8'), ('KTV News', 'https://cdn-globecast.akamaized.net/live/eds/ktv_al_akhbar/hls_roku/ktv_al_akhbar.m3u8'), ('IRIB 2', 'https://ncdn.telewebion.ir/tv2/live/playlist.m3u8'), ('IRIB 3', 'https://ncdn.telewebion.ir/tv3/live/playlist.m3u8'), ('IRIB 4', 'https://ncdn.telewebion.ir/tv4/live/playlist.m3u8'), ('Bir TV', 'https://edge2.taksimbilisim.com/birtv/bant1/playlist.m3u8'), ('GK+ again', 'https://live.host247.net/gk/gkplus/playlist.m3u8'), ('GK+ avr', 'https://avr.host247.net/gk/gkplus/playlist.m3u8')]
im=Image.new("RGB",(4*400,4*250)); d=ImageDraw.Draw(im); out=[]
for i,(n,u) in enumerate(L):
    f=f"/tmp/p{i}.jpg"; err=""
    for k in range(2):
        try: err=subprocess.run(["ffmpeg","-loglevel","error","-y","-user_agent",UA,"-i",u,"-frames:v","1","-vf","scale=400:225",f],timeout=45,capture_output=True,text=True).stderr[-160:]
        except subprocess.TimeoutExpired: err="timeout"
        if os.path.exists(f): break
        time.sleep(4)
    if os.path.exists(f): im.paste(Image.open(f),(i%4*400,i//4*250))
    d.text((i%4*400+4,i//4*250+228),n,fill="yellow"); out.append({"name":n,"url":u,"frame":os.path.exists(f),"err":err})
os.makedirs("reports/k3",exist_ok=True); im.save("reports/k3/probe.jpg",quality=88); json.dump(out,open("reports/probe.json","w"),indent=1)

import subprocess, os, json, time
from PIL import Image, ImageDraw
UA="Mozilla/5.0 (Linux; Android 12; SmartTV) AppleWebKit/537.36 Chrome/120 Safari/537.36"
L=[('Al Araby TV', 'https://live.kwikmotion.com/alaraby1live/alaraby_abr/playlist.m3u8'), ('Al Araby TV 2', 'https://live.kwikmotion.com/alaraby2live/alaraby2.smil/playlist.m3u8'), ('QBC', 'https://live.kwikmotion.com/qbusinesslive/qbusiness.smil/playlist.m3u8'), ('KTV Sport Plus', 'https://kwtsplta.cdn.mangomolo.com/spl/smil:spl.stream.smil/chunklist.m3u8'), ('Bahrain Intl', 'https://5c7b683162943.streamlock.net/live/ngrp:bahraininternational_all/playlist.m3u8'), ('Bahrain Quran', 'https://5c7b683162943.streamlock.net/live/ngrp:bahrainquran_all/playlist.m3u8'), ('Bahrain Sports 1', 'https://5c7b683162943.streamlock.net/live/ngrp:sportsone_all/playlist.m3u8'), ('Bahrain Sports 2', 'https://5c7b683162943.streamlock.net/live/ngrp:bahrainsportstwo_all/playlist.m3u8'), ('Oman Sports', 'https://partneta.cdn.mgmlcdn.com/omsport/smil:omsport.stream.smil/chunklist.m3u8'), ('Jordan TV', 'https://jrtv-live.ercdn.net/jordanhd/jordanhd.m3u8'), ('Jordan Sport', 'https://jrtv-live.ercdn.net/jordansporthd/jordansporthd.m3u8'), ('Jordan Tourism', 'https://playlist.fasttvcdn.com/pl/cc0blorawy1ibohhrupraa/Tourism/playlist.m3u8'), ('Jordan Drama', 'https://playlist.fasttvcdn.com/pl/cc0blorawy1ibohhrupraa/Drama/playlist.m3u8'), ('Jordan Comedy', 'https://playlist.fasttvcdn.com/pl/cc0blorawy1ibohhrupraa/Comedy/playlist.m3u8'), ('Jordan Kitchen', 'https://playlist.fasttvcdn.com/pl/cc0blorawy1ibohhrupraa/cooking/playlist.m3u8'), ('Al Thaqafeya', 'https://live-thaqafeyah.asharq.com/asharq.m3u8')]
note=[]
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

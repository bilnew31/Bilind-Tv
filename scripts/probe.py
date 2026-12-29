import subprocess, os, json, time
from PIL import Image, ImageDraw
UA="Mozilla/5.0 (Linux; Android 12; SmartTV) AppleWebKit/537.36 Chrome/120 Safari/537.36"
L=[("CGTN Documentary","https://english-livebkali.cgtn.com/live/doccgtn.m3u8"),("CGTN Doc 2","https://amg00405-rakutentv-cgtndocumentary-rakuten-0ql8j.amagi.tv/master.m3u8"),
("China Travel","https://fastlive.cctvplus.com/out/v1/ca6f9297b7314a63959435028af287fc/index.m3u8"),("TRT Belgesel","https://tv-trtbelgesel.medya.trt.com.tr/master.m3u8"),
("AJ Documentary app","https://live-hls-apps-ajd-fa.getaj.net/AJD/index.m3u8"),("AJ Documentary web","https://live-hls-web-ajd.getaj.net/AJD/index.m3u8"),
("RT Documentary","https://rt-rtd.rttv.com/live/rtdoc/playlist.m3u8"),("Discover Pakistan","https://livecdn.live247stream.com/discoverpakistan/web/playlist.m3u8"),
("Persiana Docs","https://scihls.persiana.live/hls/stream.m3u8"),("Dokusat","https://muc3.iptv-playoutcenter.de/dokusat/dokusat1/playlist.m3u8"),
("Nano","https://s1.tv-nano.com/Nano_rec/index.m3u8"),("Ecovision","https://streaming.grupomediosdelnorte.com:19360/ecovision/ecovision.m3u8"),
("Asharq Doc (in app)","https://svs.itworkscdn.net/asharqdocumentarylive/asharqdocumentary.smil/playlist_dvr.m3u8"),("Asharq Discovery (in app)","https://svs.itworkscdn.net/asharqdiscoverylive/asharqd.smil/playlist_dvr.m3u8"),
("Maah (in app)","https://hls.maahtv.live/hls/stream.m3u8"),("NASA","https://ntv1.akamaized.net/hls/live/2014075/NASA-NTV1-HLS/master.m3u8")]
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

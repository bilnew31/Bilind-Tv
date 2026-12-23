"""زێدەکرنا کەنالێت نوی: تنێ یێن ب ڕاستی ڤیدیۆ نیشان ددەن. پاشی fill_logos لۆگۆیان ددانیت."""
import json, os, subprocess
UA="Mozilla/5.0 (Linux; Android 12; SmartTV) AppleWebKit/537.36 Chrome/120 Safari/537.36"
KU=[("gksat","Gali Kurdistan – گەلی کوردستان","general","https://live.host247.net/gk/gksat/playlist.m3u8"),
("kurd7","Kurd7 HD – کورد٧","general","http://avrstream.com:1935/live/Kurd7HD/playlist.m3u8"),
("barinquran","Barin Quran – بارین قورئان","religion","http://baskhd.ddns.net:40/live/QURANHDTV/mono.m3u8")]
W=[("w-aliraqiya-iq","Al Iraqiya","ar_iq","https://imn-live.esite-lab.com/hls/iraqia-general.m3u8"),
("w-aliraqianews-iq","Al Iraqia News","ar_iq","https://imn-live.esite-lab.com/hls/iraqia-news.m3u8"),
("w-alsharqiya-iq","Al Sharqiya","ar_iq","http://ns8.indexforce.com:1935/home/mystream/playlist.m3u8"),
("w-ashursat-iq","Ashur Sat","ar_iq","https://5afd52b55ff79.streamlock.net/AshurSat/myStream2023-05/playlist.m3u8"),
("w-sharjahquran-ae","Sharjah Quran TV","ar_gulf","https://live.kwikmotion.com/sharjahtvquranlive/shqurantv.smil/playlist.m3u8"),
("w-rehbertv-tr","Rehber TV","tr","https://cdn4.yayin.com.tr/rehbertv/index.m3u8"),
("w-trtarabi-tr","TRT Arabi","world","https://tv-trtarabi.medya.trt.com.tr/master.m3u8"),
("w-aljazeeraenglish-qa","Al Jazeera English","world","https://live-hls-apps-aje-fa.getaj.net/AJE/index.m3u8"),
("w-dwenglish-de","DW English","world","https://dwamdstream102.akamaized.net/hls/live/2015525/dwstream102/master.m3u8")]
p="web/channels.json"; j=json.load(open(p,encoding="utf-8")); ids={c["id"] for c in j["channels"]}; rep={}
def ok(i,u):
    for k in range(2):
        f=f"/tmp/{i}.jpg"
        try: subprocess.run(["ffmpeg","-loglevel","error","-y","-user_agent",UA,"-i",u,"-frames:v","1","-vf","scale=320:180",f],timeout=60,capture_output=True)
        except Exception: pass
        if os.path.exists(f): return True
    return False
new=[]
for g in (KU,W):
    a=[]
    for i,n,c,u in g:
        if i in ids: continue
        rep[i]=ok(i,u)
        if rep[i]: a.append({"id":i,"name":n,"category":c,"logo":"","url":u})
    new.append(a)
last=max(k for k,c in enumerate(j["channels"]) if not c["id"].startswith("w-"))+1
j["channels"]=j["channels"][:last]+new[0]+j["channels"][last:]+new[1]
j["version"]=j.get("version",8)+1
json.dump(j,open(p,"w",encoding="utf-8"),ensure_ascii=False,indent=2)
json.dump(rep,open("reports/added.json","w"),indent=1); print(rep)

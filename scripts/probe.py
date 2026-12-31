import subprocess, os, json, time
from concurrent.futures import ThreadPoolExecutor
from PIL import Image, ImageDraw
UA="Mozilla/5.0 (Linux; Android 12; SmartTV) AppleWebKit/537.36 Chrome/120 Safari/537.36"
L=[('BBC News Arabic', 'https://vs-hls-pushb-ww-live.akamaized.net/x=4/i=urn:bbc:pips:service:bbc_arabic_tv/mobile_wifi_main_hd_abr_v2.m3u8'), ('Close-Up China', 'https://fastlive.cctvplus.com/out/v1/8b4721e0e55f41c0b6dc1f62a79f4a2d/index.m3u8'), ('RT Arabic', 'https://rt-arb.rttv.com/live/rtarab/playlist.m3u8'), ('Palestine Mubasher', 'https://pbc.furrera.ps/palestinelivehd/index.m3u8'), ('Althania Syria', 'https://live.kwikmotion.com/syriatv02live/syriatv02.smil/playlist.m3u8'), ('Al Jazeera Mubasher 2', 'https://live-hls-apps-ajm2-fa.getaj.net/AJM2/index.m3u8'), ('El Watania 1', 'https://sw1.tanitweb.net/TunisiaTV/_definst_/watania1/playlist.m3u8?DVR'), ('El Watania 2', 'https://sw1.tanitweb.net/TunisiaTV/_definst_/watania2/playlist.m3u8?DVR'), ('Chada TV', 'https://edge19.vedge.infomaniak.com/livecast/ik:chadatv/playlist.m3u8'), ('Yemen Today', 'https://video.yementdy.tv/hls/yementoday.m3u8'), ('Afghanistan International', 'https://hls.afintl.com/hls/stream.m3u8'), ('Hala TV', 'https://stream.panet.com/edge/halaTV/playlist.m3u8'), ('Kanal 7', 'https://kanal7-live.daioncdn.net/kanal7/kanal7.m3u8'), ('BRT 1', 'https://edge.kuzeykibrissmart.tv/brt1hd/bant1/chunks.m3u8'), ('TJK TV', 'https://tjktv-live.tjk.org/tjktv.m3u8'), ('Kanal Firat', 'https://live.artidijitalmedya.com/artidijital_kanalfirat/kanalfirat/playlist.m3u8'), ('Meltem TV', 'https://vhxyrsly.rocketcdn.com/meltemtv/playlist.m3u8'), ('Jordan Archive', 'https://playlist.fasttvcdn.com/pl/cc0blorawy1ibohhrupraa/Archive/playlist.m3u8'), ('Holy Quran Radio', 'https://live.kwikmotion.com/sbrksaquranradiolive/srpksaquranradio/playlist.m3u8'), ('Sharjah Quran Radio', 'https://live.kwikmotion.com/smcquranlive/quranradiolive/playlist.m3u8'), ('Falastini TV', 'https://rp.tactivemedia.com/palestiniantv_source/live/playlist.m3u8'), ('Cine 1', 'https://canliyayin.cine1.com.tr/memfs/cbaef080-a742-4644-9e9e-2b9f6a5103c3.m3u8'), ('Benguturk', 'https://tv.ensonhaber.com/benguturk/benguturk.m3u8'), ('Haberturk TV', 'https://tv.ensonhaber.com/haberturk/haberturk.m3u8')]
def t(a):
    i,(n,u)=a; f=f"/tmp/p{i}.jpg"; err=""
    for k in range(2):
        try: err=subprocess.run(["ffmpeg","-loglevel","error","-y","-user_agent",UA,"-i",u,"-frames:v","1","-vf","scale=240:135",f],timeout=50,capture_output=True,text=True).stderr[-160:]
        except subprocess.TimeoutExpired: err="timeout"
        if os.path.exists(f): break
        time.sleep(4)
    return {"name":n,"url":u,"frame":os.path.exists(f),"err":err}
with ThreadPoolExecutor(5) as ex: out=list(ex.map(t,enumerate(L)))
G=[(i,o) for i,o in enumerate(out) if o["frame"]]
im=Image.new("RGB",(7*240,155*((len(G)+6)//7 or 1))); d=ImageDraw.Draw(im)
for p,(i,o) in enumerate(G):
    im.paste(Image.open(f"/tmp/p{i}.jpg"),(p%7*240,p//7*155)); d.text((p%7*240+4,p//7*155+138),o["name"],fill="yellow")
os.makedirs("reports/k3",exist_ok=True); im.save("reports/k3/probe.jpg",quality=88); json.dump(out,open("reports/probe.json","w"),indent=1)

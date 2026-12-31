import subprocess, os, json, time
from concurrent.futures import ThreadPoolExecutor
from PIL import Image, ImageDraw
UA="Mozilla/5.0 (Linux; Android 12; SmartTV) AppleWebKit/537.36 Chrome/120 Safari/537.36"
L=[('Zoom News', 'https://live.zoomnews.info/live/Zoom_playlist.m3u8'), ('Aryen TV', 'https://aryen.tv/live/tv/playlist.m3u8'), ('West Azerbaijan TV', 'https://ncdn.telewebion.ir/azarbayjangharbi/live/playlist.m3u8'), ('Red Bull TV', 'https://freqsyndlin.redbull.com/644/vizio/hls/master/playlist.m3u8'), ('Tanzania Safari Channel', 'https://stream-134630.castr.net/5fe35eae8c53540cab83659a/live_12bb7dc0590211f1951119e8afeb4224/index.m3u8'), ('Maldives TV', 'https://lana.psm.mv/live/mtv.m3u8'), ('Living Asia Channel', 'https://cdn.vegasplus.us/vegas/lac/playlist.m3u8'), ('Peer TV South Tyrol', 'https://iptv.peer.biz/live/peertv-en.m3u8'), ('AKC TV Puppies', 'https://install.akctvcontrol.com/speed/broadcast/140/desktop-playlist.m3u8'), ('FunBox UHD', 'https://webtvstream.bhtelecom.ba/funbox.m3u8'), ('Classic Arts Showcase', 'https://classicarts.akamaized.net/hls/live/1024257/CAS/master.m3u8'), ('Shift TV', 'https://hls.shift.tv/live/shifttv/playlist.m3u8'), ('A Spor', 'https://rnttwmjcin.turknet.ercdn.net/lcpmvefbyo/aspor/aspor.m3u8'), ('CBC Sport', 'https://cbcsports-live.lg.mncdn.com/cbcsports_live/cbcsports/playlist.m3u8'), ('Betis TV', 'https://betistv-live.flumotion.com/amIKPhPFcG88HBZ85cpsVg/1797551083/betistv/live_all/playlist.m3u8'), ('Lazio Style Channel', 'https://distribution.sportitalialive.it/origin/laziostyle_abr/playlist.m3u8'), ('Al Hiwar TV', 'https://mn-nl.mncdn.com/alhiwar_live/smil:alhiwar.smil/playlist.m3u8'), ('Palestine Edu', 'https://pbc.furrera.ps/PalestineEDU/index.m3u8'), ('IRIB Omid', 'https://ncdn.telewebion.ir/omid/live/playlist.m3u8'), ('Show TV', 'https://rmtftbjlne.turknet.ercdn.net/bpeytmnqyp/showtv/showtv_1080p.m3u8'), ('Kanal 7', 'https://kanal7-live.daioncdn.net/kanal7/kanal7.m3u8'), ('Semerkand TV', 'https://b01c02nl.mediatriple.net/videoonlylive/mtisvwurbfcyslive/broadcast_58d915bd40efc.smil/playlist.m3u8'), ('Kanal 7 Avrupa', 'https://livetv.radyotvonline.net/kanal7live/kanal7avr/playlist.m3u8'), ('Arte', 'https://artesimulcast.akamaized.net/hls/live/2030993/artelive_de/index.m3u8'), ('Kent Turk', 'https://live.artidijitalmedya.com/artidijital_kentturktv/kentturktv/playlist.m3u8'), ('CCTV-9', 'https://xykt-fix.github.io/Y77.m3u8'), ('3sat', 'https://zdf-hls-18.akamaized.net/hls/live/2016501/dach/high/master.m3u8'), ('Al Masar TV', 'https://starmenajo.com/hls/almasar/index.m3u8'), ('Rai News 24', 'https://rainews1-live.akamaized.net/hls/live/598326/rainews1/rainews1/playlist.m3u8'), ('BRIDGE Vostok', 'https://bridgemedia-hls.cdnvideo.ru/hls/live/6aff1b6881d78600017e02c5/720p.m3u8')]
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

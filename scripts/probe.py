import json
JB=json.loads('[["caminandes-1", "https://archive.org/download/Caminandes1LlamaDrama/01_llama_drama_1080p.mp4", 0.5], ["caminandes-2", "https://archive.org/download/Caminandes2GranDillama/02_gran_dillama_1080p.mp4", 0.3], ["caminandes-3", "https://archive.org/download/CaminandesLlamigos/Caminandes_%20Llamigos-1080p.mp4", 0.3], ["glass-half", "https://archive.org/download/Glass_201703/Glass.mp4", 0.3], ["monkaa", "https://archive.org/download/Monkaa/Monkaa.mp4", 0.7], ["coffee-run", "https://archive.org/download/coffee-run/Coffee%20Run.mp4", 0.3], ["charge", "https://archive.org/download/charge-blender-open-movie-1608p/Charge%20-%20Blender%20Open%20Movie%201608p.mp4", 0.5], ["pepper-3", "https://archive.org/download/pepper-carrot-episode-3-the-secret-ingredients-english/79780d2c-419b-42a3-adb5-85ae2aea4d1e-1080.mp4", 0.3], ["pepper-4", "https://archive.org/download/pepper-carrot-episode-4-stroke-of-genius-1080p/Pepper%20%26%20Carrot%20Episode%204%3A%20Stroke%20of%20Genius%201080p.mp4", 0.3], ["pepper-6", "https://archive.org/download/peppercarrot-ep6/pepper-en-basic.mp4", 0.12], ["earth-4k-a", "https://images-assets.nasa.gov/video/jsc2023m000111_Earth_in_4K_Space_Station_Expedition_67_68_Edition/jsc2023m000111_Earth_in_4K_Space_Station_Expedition_67_68_Edition~large.mp4", 0.7], ["earth-4k-b", "https://images-assets.nasa.gov/video/jsc2022m000172_Earth_in_4K_Expedition_65_Edition/jsc2022m000172_Earth_in_4K_Expedition_65_Edition~large.mp4", 0.12], ["planetary-defenders", "https://images-assets.nasa.gov/video/Planetary%20Defenders%20Full%20Documentary/Planetary%20Defenders%20Full%20Documentary~large.mp4", 0.12], ["color-of-space", "https://images-assets.nasa.gov/video/NHQ_2022_0619_The%20Color%20of%20Space%20%20Stories%20of%20Inspiration%20from%20Black%20NASA%20Astronauts/NHQ_2022_0619_The%20Color%20of%20Space%20%20Stories%20of%20Inspiration%20from%20Black%20NASA%20Astronauts~large.mp4", 0.12], ["bennu", "https://images-assets.nasa.gov/video/GSFC_20141118_M20220_BennuHalfRes83/GSFC_20141118_M20220_BennuHalfRes83~large.mp4", 0.5], ["webb", "https://images-assets.nasa.gov/video/1511201_JWST_L-D_Apvd_Final/1511201_JWST_L-D_Apvd_Final~large.mp4", 0.7], ["mars-landing", "https://images-assets.nasa.gov/video/JPL-20210222-M2020f-0001-Perseverance%20Rover%E2%80%99s%20Descent%20and%20Touchdown%20on%20Mars/JPL-20210222-M2020f-0001-Perseverance%20Rover%E2%80%99s%20Descent%20and%20Touchdown%20on%20Mars~large.mp4", 0.5], ["arctic", "https://images-assets.nasa.gov/video/SecretsofArctic_1080/SecretsofArctic_1080~large.mp4", 0.12], ["outback", "https://images-assets.nasa.gov/video/DOCUMENTARY%20AUSTRALIAN%20OUTBACK%20AND%20SEARCH%20FOR%20LIFE%20ON%20MARS_4K/DOCUMENTARY%20AUSTRALIAN%20OUTBACK%20AND%20SEARCH%20FOR%20LIFE%20ON%20MARS_4K~large.mp4", 0.7]]')
import os, subprocess, concurrent.futures as cf
from PIL import Image, ImageDraw
UA="Mozilla/5.0 (Linux; Android 11; TV) BilindTV/6 ExoPlayer"
OFF=(-.09,-.045,0,.045,.09)
def fr(j):
    n,u,t=j; du=float(subprocess.run(["ffprobe","-v","error","-user_agent",UA,"-show_entries","format=duration","-of","csv=p=0",u],capture_output=True,text=True,timeout=90).stdout.strip() or 0); L=[]
    for k,o in enumerate(OFF):
        f="reports/k3/m/%s_%d.jpg"%(n,k)
        subprocess.run(["ffmpeg","-v","error","-y","-user_agent",UA,"-ss",str(max(1,du*(t+o))),"-i",u,"-frames:v","1","-vf","scale=960:-2","-q:v","4",f],timeout=150,capture_output=True); L.append(f)
    return n,round(du/60,1),L
os.makedirs("reports/k3/m",exist_ok=True)
with cf.ThreadPoolExecutor(6) as ex: R=list(ex.map(fr,JB))
S=Image.new("RGB",(2000,240*len(R)),"black"); d=ImageDraw.Draw(S)
for r,(n,m,L) in enumerate(R):
    d.text((4,r*240+1),"%s %s"%(n,m),fill="yellow")
    for k,f in enumerate(L):
        if os.path.exists(f): i=Image.open(f); i.thumbnail((396,224)); S.paste(i,(k*400,r*240+14))
S.save("reports/k3/probe.jpg",quality=78); json.dump([x[:2] for x in R],open("reports/probe.json","w"))

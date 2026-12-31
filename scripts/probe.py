import json, urllib.request, urllib.parse, os, subprocess, concurrent.futures as cf
UA={"User-Agent":"BilindTV/1.0 (bilindtv@gmail.com)"}
def g(u):
    try: return json.loads(urllib.request.urlopen(urllib.request.Request(u,headers=UA),timeout=60).read())
    except Exception as e: return {"error":str(e)}
out={"arch":{},"nasa":{},"wm":{},"nasas":{},"frames":{}}
A=["Caminandes1LlamaDrama","Caminandes2GranDillama","CaminandesLlamigos","Glass_201703","Monkaa","charge-blender-open-movie-1608p","coffee-run","agent327operationbarbershop","peppercarrot-ep6","pepper-carrot-episode-4-stroke-of-genius-1080p","pepper-carrot-episode-3-the-secret-ingredients-english","morevna-ep3","morevna-ep4","nasa_tv-First_8K_Video_from_Space_-_Ultra_HD","nasa_tv-The_Earth_from_Space","nasa_tv-NASA_s_Artemis_I_Moon_Mission_-_Launch_to_Splashdown_Highlights","nasa_tv-Ride_Along_with_Artemis_Around_the_Moon_Official_NASA_Video","nasa_tv-Apollo_13_Views_of_the_Moon_in_4K","nasa_tv-A_Total_Eclipse_of_the_Sun","nasa_tv-The_Artemis_II_Crew_is_Coming_Home","nasa_tv-Apollo_8_-_A_Story_of_Christmas_Around_the_Moon"]
J=[]
for i in A:
    m=g("https://archive.org/metadata/"+urllib.parse.quote(i)); md=m.get("metadata",{})
    fs=[[f["name"],int(f.get("size") or 0),f.get("height"),f.get("length")] for f in m.get("files",[]) if f["name"].lower().endswith((".mp4",".webm"))]
    out["arch"][i]={"lic":md.get("licenseurl"),"title":md.get("title"),"files":fs}
    c=sorted([f for f in fs if f[0].lower().endswith(".mp4")],key=lambda f:f[1])
    c=[f for f in c if int(f[2] or 0)>=700] or c[-1:]
    if c: J.append((i[:60],"https://archive.org/download/"+i+"/"+urllib.parse.quote(c[0][0])))
N=["DOCUMENTARY OUR ALIEN EARTH","Planetary Defenders Full Docum","SecretsofArctic_1080","DOCUMENTARY AUSTRALIAN OUTBACK","NHQ_2022_0619_The Color of Spa","GSFC_20141118_M20220_BennuHalf","jsc2023m000111","jsc2022m000172","1511201_JWST_L-D","JPL-20210222-M2020f-0001","12395-Top_Ten","GSFC_20161003_MusicVideo"]
ids={}
for q in ("documentary","4k earth","ultra hd","webb","mars","moon","planetary defenders","our alien earth","arctic","color of space","bennu","ocean","volcano","coral","ice","astronaut life space station","earth night","artemis"):
    r=g("https://images-api.nasa.gov/search?"+urllib.parse.urlencode({"q":q,"media_type":"video","page_size":100}))
    L=[]
    for d in r.get("collection",{}).get("items",[]):
        x=d["data"][0]; ids[x["nasa_id"]]=x["title"]
        L.append([x["nasa_id"],x["title"][:70],x.get("date_created","")[:4]])
    out["nasas"][q]=L
for n in N:
    for i,t in ids.items():
        if i.startswith(n):
            a=g("https://images-api.nasa.gov/asset/"+urllib.parse.quote(i)); fs=[x["href"] for x in a.get("collection",{}).get("items",[]) if x["href"].endswith(".mp4")]
            S=[]
            for u in fs:
                u2=urllib.parse.quote(u.replace("http://","https://"),safe=":/%~"); 
                try: S.append([u2,int(urllib.request.urlopen(urllib.request.Request(u2,method="HEAD",headers=UA),timeout=30).headers.get("Content-Length") or 0)])
                except Exception as e: S.append([u2,-1])
            out["nasa"][i]={"title":t,"files":S}
            c=[x for x in S if "~medium" in x[0]] or [x for x in S if "~small" in x[0]] or sorted(S,key=lambda x:x[1])[:1]
            if c: J.append((i[:60],c[0][0]))
W=["Joe Glow, the Firefly.webm","SINGULARITY - Blender Open Movie-full movie.webm","Charge - Blender Open Movie-full movie.webm","Coffee Run - Blender Open Movie-full movie.webm","Glass Half - 3D animation with OpenGL cartoon rendering.webm","The Day I Helped Save The World.webm","Yo te quiero! (I want it!) Stop Motion Short Film - 2014.webm","Award Winning Animated Short Film - Koji.webm","Little tombstone.ogv","Joy & Heron - Animated CGI Spot by Passion Pictures.webm","Afternoon Class - Animation Short Film (2014).webm","(OO) - Animation Short Film (2017).webm","Ivonne Castillo and Javier Hernández - Obsolete (2023).webm","Nature drone video of Alaska – Where The Snow is Never White.webm","Aerial imagery of fjords and rivers in Arctic Norway.webm","Aerial imagery of Sommarøy, Sommarøy Bridge and surrounding islands, Norway.webm","The Himalayan - Mt.Everest Base Camp trek HD Time Lapse.webm","Summer Solstice Alaska 2019 4K Creative Commons Epic.webm","Kodak 16mm film (nature documentary) - Nature of Australia.webm","National Geographic Endurance and Northern Ross Sea, Antarctica.webm","Northern Kenya- from the forest to the desert.webm","The Most Beautiful Drone Footage From Our Cross Country Bicycle Tour.webm","Elephant Haven vimeo.webm","Pepper&Carrot Episode 3 - The Secret Ingredients.ogv","Morevna Project - Pepper&Carrot (animated comic) - Episode 6 - The Potion Contest.webm"]
for w in W:
    r=g("https://commons.wikimedia.org/w/api.php?"+urllib.parse.urlencode({"action":"query","format":"json","titles":"File:"+w,"prop":"videoinfo","viprop":"size|url|extmetadata|derivatives"}))
    for p in r.get("query",{}).get("pages",{}).values():
        v=(p.get("videoinfo") or [{}])[0]; e=v.get("extmetadata",{})
        D=[[x.get("transcodekey"),x.get("height"),x.get("bandwidth"),x["src"]] for x in v.get("derivatives",[])]
        out["wm"][w]={"lic":e.get("LicenseShortName",{}).get("value"),"artist":e.get("Artist",{}).get("value","")[:200],"cats":e.get("Categories",{}).get("value","")[:400],"url":v.get("url"),"size":v.get("size"),"der":D,"dur":v.get("duration")}
        c=[x for x in D if x[1] and 700<=x[1]<=1100 and "webm" in (x[0] or "")] or [x for x in D if x[1] and x[1]>=400]
        u=c[0][3] if c else v.get("url")
        if u: J.append((w[:60],u))
from PIL import Image, ImageDraw
def fr(j):
    n,u=j; ims=[]; du=0
    try: du=float(subprocess.run(["ffprobe","-v","error","-user_agent",UA["User-Agent"],"-show_entries","format=duration","-of","csv=p=0",u],capture_output=True,text=True,timeout=60).stdout.strip() or 0)
    except Exception: pass
    for k,x in enumerate((.12,.3,.5,.7)):
        f=f"/tmp/fr_{abs(hash(n))}_{k}.jpg"
        try: subprocess.run(["ffmpeg","-v","error","-y","-user_agent",UA["User-Agent"],"-ss",str(max(1,du*x)),"-i",u,"-frames:v","1","-vf","scale=300:169:force_original_aspect_ratio=decrease,pad=300:169:-1:-1",f],timeout=90,capture_output=True)
        except Exception: pass
        ims.append(f if os.path.exists(f) else None)
    return n,u,du,ims
with cf.ThreadPoolExecutor(5) as ex: R=list(ex.map(fr,J))
os.makedirs("reports/k3",exist_ok=True)
H=190; S=Image.new("RGB",(1200,H*len(R)),"black"); dr=ImageDraw.Draw(S)
for r,(n,u,du,ims) in enumerate(R):
    out["frames"][n]=[u,round(du/60,1),sum(1 for i in ims if i)]
    dr.text((4,r*H+2),f"{r} {n.encode('ascii','replace').decode()} {du/60:.1f}min",fill="yellow")
    for k,i in enumerate(ims):
        if i: S.paste(Image.open(i),(k*300,r*H+18))
S.save("reports/k3/probe.jpg",quality=80); json.dump(out,open("reports/probe.json","w"),ensure_ascii=False)

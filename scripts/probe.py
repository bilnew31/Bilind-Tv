import json, urllib.request, urllib.parse, os
def g(u):
    try: return json.loads(urllib.request.urlopen(urllib.request.Request(u,headers={"User-Agent":"BilindTV/1.0 (bilindtv@gmail.com)"}),timeout=60).read())
    except Exception as e: return {"error":str(e)}
out={"S":{},"M":{},"W":{},"N":{}}
Q={"morevna":'mediatype:movies AND (title:(morevna) OR creator:(morevna) OR title:("pepper carrot") OR title:("fern flower") OR title:("tube open movie"))',
"blender2":'mediatype:movies AND (title:("charge") AND creator:(blender) OR title:("daily dweebs") OR title:("project gold" blender) OR title:("pet projects" blender) OR title:(singularity blender) OR title:(monkaa) OR title:("coffee run"))',
"nps":'mediatype:movies AND creator:("national park service") AND date:[2005-01-01 TO 2026-12-31]',
"noaa":'mediatype:movies AND creator:(noaa OR "ocean service" OR "fish and wildlife") AND date:[2008-01-01 TO 2026-12-31]',
"nasa4k":'mediatype:movies AND (creator:(nasa) OR creator:(goddard)) AND title:("4k" OR "ultra hd" OR "full documentary" OR ocean OR moon OR webb OR sun OR aurora OR "earth from space" OR artemis) AND date:[2012-01-01 TO 2026-12-31]',
"usgov":'mediatype:movies AND licenseurl:(*publicdomain\\/mark*) AND subject:(wildlife OR ocean OR "national park" OR volcano OR whales OR birds) AND date:[2008-01-01 TO 2026-12-31]'}
for k,q in Q.items():
    p=urllib.parse.urlencode({"q":q,"rows":70,"output":"json","sort[]":"downloads desc"})+"".join("&fl[]="+f for f in("identifier","title","year","licenseurl","downloads","creator"))
    out["S"][k]=[[d["identifier"],str(d.get("title"))[:80],d.get("year"),str(d.get("licenseurl"))[-20:],str(d.get("creator"))[:30]] for d in g("https://archive.org/advancedsearch.php?"+p).get("response",{}).get("docs",[])]
for i in ["Caminandes1LlamaDrama","Caminandes2GranDillama","CaminandesLlamigos","Glass_201703","agent327operationbarbershop","coffee-run","charge-blender-open-movie-1608p","youtube-RJnKaAtBPhA","Monkaa","jsc2023m000111_Earth_in_4K_Space_Station_Expedition_69_Edition.mp4","jsc2021m000138_4k_earth_views_extended_cut_for_earth_day_2021","HighDefinitionViewsOfEarth","TheLastMissionToHubble","ISSVideoResourceEarthViews720p"]:
    m=g("https://archive.org/metadata/"+urllib.parse.quote(i)); out["M"][i]=[[f["name"],f.get("size"),f.get("height"),f.get("length"),f.get("format")] for f in m.get("files",[]) if f["name"].lower().endswith((".mp4",".webm",".mkv",".mov"))]
for q in ("Blender Studio open movie filetype:video","animated short film filetype:video","Caminandes filetype:video","Charge Blender Studio filetype:video","Sprite Fright filetype:video","Morevna filetype:video","short film CC BY filetype:video 2015","Pepper & Carrot filetype:video","nature documentary filetype:video","open movie animation filetype:video","NASA documentary filetype:video"):
    r=g("https://commons.wikimedia.org/w/api.php?"+urllib.parse.urlencode({"action":"query","format":"json","generator":"search","gsrsearch":q+" filew:>1200","gsrnamespace":6,"gsrlimit":40,"prop":"videoinfo","viprop":"size|url|extmetadata"}))
    L=[]
    for p in r.get("query",{}).get("pages",{}).values():
        v=(p.get("videoinfo") or [{}])[0]; L.append([p["title"][5:],round(v.get("duration",0)/60,1),v.get("height"),round(v.get("size",0)/1e6),v.get("extmetadata",{}).get("LicenseShortName",{}).get("value"),v.get("url")])
    out["W"][q]=L
for q in ("4k earth","ultra hd","documentary","hubble","webb","moon","aurora","mars"):
    r=g("https://images-api.nasa.gov/search?"+urllib.parse.urlencode({"q":q,"media_type":"video","page_size":40}))
    out["N"][q]=[[d["data"][0]["nasa_id"],d["data"][0]["title"][:80],d["data"][0].get("date_created","")[:4]] for d in r.get("collection",{}).get("items",[])]
json.dump(out,open("reports/probe.json","w"),ensure_ascii=False)
from PIL import Image; os.makedirs("reports/k3",exist_ok=True); Image.new("RGB",(10,10)).save("reports/k3/probe.jpg")

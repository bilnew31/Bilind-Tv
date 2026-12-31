import json, urllib.request, urllib.parse, os
def g(u):
    try: return json.loads(urllib.request.urlopen(urllib.request.Request(u,headers={"User-Agent":"BilindTV/1.0 (bilindtv@gmail.com)"}),timeout=60).read())
    except Exception as e: return {"error":str(e)}
out={}
Q={"blender":'mediatype:movies AND (title:(blender open movie) OR creator:(blender foundation) OR creator:(blender studio) OR creator:(blender institute) OR title:(caminandes) OR title:("agent 327") OR title:("coffee run") OR title:("glass half") OR title:(charge blender) OR title:("cosmos laundromat") OR title:("big buck bunny") OR title:("dweebs") OR title:("project gold"))',
"anim":'mediatype:movies AND licenseurl:(*licenses\\/by\\/* OR *licenses\\/by-sa\\/* OR *publicdomain\\/zero*) AND (subject:(animation OR "animated short" OR "short film" OR cgi OR 3d OR cartoon)) AND date:[2005-01-01 TO 2026-12-31]',
"feature":'mediatype:movies AND licenseurl:(*licenses\\/by\\/* OR *licenses\\/by-sa\\/*) AND (subject:("feature film" OR "full movie" OR movie OR film)) AND date:[2005-01-01 TO 2026-12-31]',
"nature":'mediatype:movies AND licenseurl:(*licenses\\/by\\/* OR *licenses\\/by-sa\\/*) AND (subject:(nature OR wildlife OR documentary)) AND date:[2008-01-01 TO 2026-12-31]',
"nasa":'mediatype:movies AND (creator:(nasa) OR collection:(nasa)) AND (title:(documentary OR film OR "4k" OR earth OR apollo OR hubble OR mars OR webb)) AND date:[2008-01-01 TO 2026-12-31]'}
for k,q in Q.items():
    p=urllib.parse.urlencode({"q":q,"rows":130,"output":"json","sort[]":"downloads desc"})+"".join("&fl[]="+f for f in("identifier","title","year","licenseurl","downloads","runtime","creator","language"))
    out[k]=g("https://archive.org/advancedsearch.php?"+p).get("response",{}).get("docs",[])
for c in ("Blender Foundation films","Blender open movies","Videos of animated short films","CC-BY animated films","Animated films of the 2010s","Animated films of the 2020s","Creative Commons films","Short films of the 2010s","Short films of the 2020s","Films licensed under Creative Commons","Caminandes","Animated short films from Wikimedia Commons"):
    r=g("https://commons.wikimedia.org/w/api.php?"+urllib.parse.urlencode({"action":"query","format":"json","list":"categorymembers","cmtitle":"Category:"+c,"cmtype":"file|subcat","cmlimit":200}))
    out["wm:"+c]=[m["title"] for m in r.get("query",{}).get("categorymembers",[])]
os.makedirs("reports/k3",exist_ok=True); json.dump(out,open("reports/probe.json","w"),ensure_ascii=False,indent=0)
from PIL import Image; Image.new("RGB",(10,10)).save("reports/k3/probe.jpg")

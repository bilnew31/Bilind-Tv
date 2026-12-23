import subprocess, os, json, re, urllib.request, urllib.parse, concurrent.futures as cf
from PIL import Image, ImageDraw
UA="Mozilla/5.0 (Linux; Android 12; SmartTV) AppleWebKit/537.36 Chrome/120 Safari/537.36"
TOK=os.environ.get("GH_TOKEN","")
def get(u,n=4_000_000,t=20,api=False):
    h={"User-Agent":UA}
    if api and TOK: h["Authorization"]="Bearer "+TOK
    with urllib.request.urlopen(urllib.request.Request(u,headers=h),timeout=t) as r: return r.read(n)
REPOS=["Bashdarsarbaz/Kurdish-TV","serverblbas-svg/kamalblbas-TV-2027","koyarsaeed123-afk/koyar_tv_zone","hemnqader-ui/kurdistan","hemnqader-ui/Tazatrin","KaneenApp/NeuroSources","jamaladin24/el24","stvplus1/KURDISH","sieutv/livetv","kurdikebord/kurdikebord.github.io"]
app=json.load(open("web/channels.json"))["channels"]
hosts=set(c["url"].split("?")[0] for c in app)
names=set(re.sub(r"[^a-z0-9]|tv|hd","",c["name"].split(" – ")[0].lower()) for c in app)
BAD=re.compile(r"bein|osn|shahid|netflix|ssc\b|hbo|dazn|movie|cinema|film|drama|series|xxx|adult|radio|\bfm\b|\bmbc|sport|disney|cartoon|nick|discovery|nat ?geo|action|rotana",re.I)
XT=re.compile(r"/\w+/\w+/\d+(\.ts|\.m3u8)?$|get\.php|username=|password=|mac=|token=|/play/live\.php",re.I)
f={}
for repo in REPOS:
    try:
        br=json.loads(get(f"https://api.github.com/repos/{repo}",api=True)).get("default_branch","main")
        tr=json.loads(get(f"https://api.github.com/repos/{repo}/git/trees/{br}?recursive=1",api=True)).get("tree",[])
    except Exception as e: print("repo",repo,e); continue
    ps=[x["path"] for x in tr if x["type"]=="blob" and x.get("size",0)<4_000_000 and re.search(r"\.(m3u8?|json|txt|js|html?|php)$|^[^.]+$",x["path"],re.I)][:250]
    def rd(p):
        try: return get(f"https://raw.githubusercontent.com/{repo}/{br}/{urllib.parse.quote(p)}",t=10).decode("utf8","ignore")
        except Exception: return ""
    with cf.ThreadPoolExecutor(16) as ex: texts=list(ex.map(rd,ps))
    print(repo,len(ps),flush=True)
    for t in texts:
        info=None
        for l in t.splitlines():
            l=l.strip()
            if l.startswith("#EXTINF"): info=l
            elif l.startswith("http") and info:
                lg=(re.search(r'tvg-logo="([^"]*)"',info) or [0,""])[1]; g=(re.search(r'group-title="([^"]*)"',info) or [0,""])[1]
                tn=(re.search(r'tvg-name="([^"]*)"',info) or [0,""])[1]; nn=info.rsplit(",",1)[-1].strip(); f.setdefault(l.split("|")[0],(nn if not nn.startswith("#EXTINF") else tn,lg,g,repo)); info=None
        if "#EXTINF" not in t:
            for m in re.finditer(r"https?://[^\s\"'<>\\,)]+\.m3u8[^\s\"'<>\\,)]*",t):
                nm=re.findall(r"(?:name|title|label)[\"']?\s*[:=]\s*[\"'`]([^\"'`]{2,60})[\"'`]",t[max(0,m.start()-220):m.start()],re.I)
                if nm: f.setdefault(m.group(0),(nm[-1],"","",repo))
print("all",len(f))
c=[]
for u,(n,lg,g,repo) in f.items():
    k=re.sub(r"[^a-z0-9]|tv|hd","",n.lower())
    if u.split("?")[0] in hosts or (k and k in names) or BAD.search(n+" "+g) or XT.search(u): continue
    if repo in ("serverblbas-svg/kamalblbas-TV-2027","KaneenApp/NeuroSources","sieutv/livetv","koyarsaeed123-afk/koyar_tv_zone") and not re.search(r"kurd|k[uû]rd|کورد|كورد",n+" "+g+" "+u,re.I): continue
    c.append({"name":n,"url":u,"logo":lg,"group":g,"repo":repo})
print("new",len(c),{r:sum(1 for x in c if x["repo"]==r) for r in REPOS},flush=True)
def curl(u):
    return subprocess.run(["curl","-sL","-A",UA,"--max-time","10","--max-filesize","400000",u],capture_output=True,timeout=15).stdout[:60000].decode("utf8","ignore")
def test(e):
    try:
        t=curl(e["url"])
        if "#EXT-X-STREAM-INF" in t:
            q=[l for l in t.splitlines() if l and l[0]!="#"]; t=curl(urllib.parse.urljoin(e["url"],q[0]))
        return e if "#EXTINF" in t and "ENDLIST" not in t else None
    except Exception: return None
with cf.ThreadPoolExecutor(48) as ex: ok=[e for e in ex.map(test,c[:3000]) if e]
print("alive",len(ok),flush=True)
ok=[{"name":"KURD7 retest","url":"http://avrstream.com:1935/live/Kurd7HD/playlist.m3u8","logo":"","group":"","repo":""}]+sorted(ok,key=lambda e:(e["group"],e["name"]))[:119]
def shot(ie):
    i,e=ie
    try: subprocess.run(["ffmpeg","-loglevel","error","-y","-user_agent",UA,"-i",e["url"],"-frames:v","1","-vf","scale=320:180",f"/tmp/{i:03d}.jpg"],timeout=25,capture_output=True)
    except Exception: pass
    e["frame"]=os.path.exists(f"/tmp/{i:03d}.jpg")
with cf.ThreadPoolExecutor(12) as ex: list(ex.map(shot,enumerate(ok)))
for old in os.listdir("reports/k3"):
    if old.startswith("p4"): os.remove("reports/k3/"+old)
for p in range(0,len(ok),30):
    im=Image.new("RGB",(1600,1224)); d=ImageDraw.Draw(im)
    for k,e in enumerate(ok[p:p+30]):
        x,y=k%5*320,k//5*204
        if e["frame"]: im.paste(Image.open(f"/tmp/{p+k:03d}.jpg"),(x,y))
        d.text((x+4,y+184),f"{p+k} {e['name']}".encode("ascii","ignore").decode()[:48],fill="yellow")
    im.save(f"reports/k3/p4_{p//30}.jpg",quality=80)
for u,o in (("https://rebin4k.kanalakan.xyz/uploads/665f4cf967361a3f33cf375416d65e29.jpeg","kurd7logo.jpg"),("https://i.postimg.cc/Hk4T4PNm/Picsart-26-04-01-13-51-19-055.jpg","parwardalogo.jpg")):
    try: open("reports/k3/"+o,"wb").write(get(u))
    except Exception as e: print(o,e)
json.dump(ok,open("reports/probe.json","w"),ensure_ascii=False,indent=1); print("ok",len(ok))

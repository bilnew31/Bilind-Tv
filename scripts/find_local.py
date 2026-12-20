"""گەڕیان ل لینکێت کەنالێت ناڤخۆیی یێت کوردی (دهۆک، زاخۆ…) و تاقیکرنا وان. ئەنجام: reports/local.json"""
import json, os, re, urllib.request, urllib.parse, concurrent.futures as cf
UA = "Mozilla/5.0 (Linux; Android 12; SmartTV) AppleWebKit/537.36 Chrome/120 Safari/537.36"
TOKEN = os.environ.get("GH_TOKEN", "")
PAT = re.compile(r"duhok|dhok|dohuk|zakho|zaxo|dalal|\butv\b|nubar|nibar|nebar|nûbar|peshm|pêşm|دهۆک|دهوك|زاخۆ|زاخو|دلال|نوبار|پێشمەرگە|بێشمەرگە|پيشمرگ", re.I)
FILES = ["HeNy007/HeNy007.github.io:hls/duhok.m3u8", "sieutv/livetv:iq/duhok_tv/index.html", "stvplus1/KURDISH:Atv.m3u8",
         "jamaladin24/el24:iptv.m3u8", "HalowTV/Kurdish-Logo:HalowTV.m3u"]
REPOS = ["stvplus1/KURDISH", "HeNy007/HeNy007.github.io", "REDIN14/kurdish-tv-playlist", "jamaladin24/el24", "jamaladin24/page",
         "HalowTV/Kurdish-Logo", "mzerem18-cpu/AshteTV", "kurdikebord/kurdikebord.github.io"]
def get(url, n=4_000_000, t=20, api=False):
    h = {"User-Agent": UA}
    if api and TOKEN: h["Authorization"] = "Bearer " + TOKEN
    with urllib.request.urlopen(urllib.request.Request(url, headers=h), timeout=t) as r:
        return r.read(n).decode("utf-8", "ignore"), r.status
def tree(repo):
    try:
        info = json.loads(get(f"https://api.github.com/repos/{repo}", api=True)[0]); br = info.get("default_branch", "main")
        t = json.loads(get(f"https://api.github.com/repos/{repo}/git/trees/{br}?recursive=1", api=True)[0])
        return [f"{repo}:{x['path']}" for x in t.get("tree", []) if x["type"] == "blob" and x.get("size", 0) < 4_000_000
                and re.search(r"\.(m3u8?|json|txt|js|html?)$", x["path"], re.I)], br
    except Exception as e:
        print("tree fail", repo, e); return [], "main"
found = {}
def scan(spec, br="main"):
    repo, path = spec.split(":", 1)
    for b in ([br] if br else []) + ["main", "master"]:
        try:
            txt, _ = get(f"https://raw.githubusercontent.com/{repo}/{b}/{urllib.parse.quote(path)}"); break
        except Exception: txt = None
    if not txt: return
    lines = txt.splitlines()
    for i, l in enumerate(lines):
        if PAT.search(l) or (PAT.search(path) and ".m3u8" in l):
            ctx = " ".join(lines[max(0, i - 1): i + 3])
            for u in re.findall(r"https?://[^\s\"'<>,]+?\.m3u8[^\s\"'<>,]*", ctx):
                name = (re.search(r",([^,\n]+)$", l) or [None, l.strip()[:60]])[1] if l.startswith("#EXTINF") else l.strip()[:60]
                found.setdefault(u, {"name": name, "src": spec})
for f in FILES: scan(f)
for r in REPOS:
    fs, br = tree(r)
    for f in fs:
        if PAT.search(f) or True: scan(f, br)
def test(u):
    try:
        txt, st = get(u, n=20000, t=12)
        ok = "#EXTM3U" in txt
        if ok and "#EXT-X-STREAM-INF" in txt:
            sub = [l for l in txt.splitlines() if l and not l.startswith("#")]
            if sub:
                s2, _ = get(urllib.parse.urljoin(u, sub[0]), n=20000, t=12); ok = "#EXT" in s2
        return u, ok, st
    except Exception as e:
        return u, False, str(e)[:60]
with cf.ThreadPoolExecutor(16) as ex:
    res = list(ex.map(test, list(found)))
out = [{"name": found[u]["name"], "url": u, "src": found[u]["src"], "ok": ok, "status": st} for u, ok, st in res]
out.sort(key=lambda x: (not x["ok"], x["name"]))
os.makedirs("reports", exist_ok=True)
json.dump(out, open("reports/local.json", "w"), ensure_ascii=False, indent=1)
for x in out: print("OK " if x["ok"] else "BAD", x["name"][:50], x["url"][:100], x["src"])

"""
کۆمکرنا لینکێت کەنالێت کوردی ژ لیستێت گشتی یێت ل سەر GitHub و تاقیکرنا وان.
ئەنجام: reports/kurdish2.json  [{name, url, src}]  (تنێ یێت کار دکەن)
"""
import concurrent.futures as cf, json, os, re, urllib.parse, urllib.request

UA = "Mozilla/5.0 (Linux; Android 12; SmartTV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36"
TOKEN = os.environ.get("GH_TOKEN", "")
REPOS = ["REDIN14/kurdish-tv-playlist", "kurdikebord/kurdikebord.github.io", "HalowTV/Kurdish-Logo",
         "mzerem18-cpu/AshteTV", "sangarali/sangardalo", "jamaladin24/page"]
EXTRA = ["https://iptv-org.github.io/iptv/languages/kur.m3u", "https://iptv-org.github.io/iptv/languages/ckb.m3u",
         "https://iptv-org.github.io/iptv/languages/kmr.m3u"]
PAID = re.compile(r"bein|osn|shahid|netflix|ssc|tod\b|starz|hbo|sky sport|dazn|eurosport|tivibu|cinema|movie|film|series|xxx|adult", re.I)


def get(url, n=3_000_000, t=20, api=False):
    h = {"User-Agent": UA}
    if api and TOKEN: h["Authorization"] = "Bearer " + TOKEN
    r = urllib.request.urlopen(urllib.request.Request(url, headers=h), timeout=t)
    return r.read(n), r.geturl(), r.status


def files_of(repo):
    try:
        info = json.loads(get(f"https://api.github.com/repos/{repo}", api=True)[0])
        br = info.get("default_branch", "main")
        tree = json.loads(get(f"https://api.github.com/repos/{repo}/git/trees/{br}?recursive=1", api=True)[0])
        return [(f"https://raw.githubusercontent.com/{repo}/{br}/{urllib.parse.quote(x['path'])}", repo)
                for x in tree.get("tree", []) if x["type"] == "blob" and x.get("size", 0) < 3_000_000
                and re.search(r"\.(m3u8?|json|txt|js|html)$|^[^.]+$", x["path"], re.I)]
    except Exception as e:
        print("repo fail", repo, e); return []


def extract(text, src):
    out = []
    # m3u
    info = None
    for line in text.splitlines():
        line = line.strip()
        if line.startswith("#EXTINF"):
            info = line.rsplit(",", 1)[-1].strip()
        elif line.startswith("http") and info:
            out.append((info, line)); info = None
    # json
    try:
        def walk(o):
            if isinstance(o, dict):
                url = next((v for v in o.values() if isinstance(v, str) and ".m3u8" in v and v.startswith("http")), None)
                name = next((o[k] for k in ("name", "title", "channel", "label", "Name", "Title") if isinstance(o.get(k), str)), None)
                if url and name: out.append((name, url))
                for v in o.values(): walk(v)
            elif isinstance(o, list):
                for v in o: walk(v)
        walk(json.loads(text))
    except Exception:
        pass
    # js/html: name: "..", url: ".." نێزیکی ئێک
    for m in re.finditer(r"""(?:name|title)\s*[:=]\s*["']([^"']{2,60})["'][^{}]{0,300}?["'](https?://[^"'\s]+\.m3u8[^"'\s]*)["']""", text):
        out.append((m.group(1), m.group(2)))
    return [(n.strip(), u.strip(), src) for n, u in out]


def works(url):
    try:
        body, final, st = get(url, 20000, 12)
        txt = body.decode("utf-8", "ignore")
        if "#EXTM3U" not in txt[:300]: return False
        sub = next((l.strip() for l in txt.splitlines() if l.strip() and not l.startswith("#")), "")
        if not sub: return True
        _, _, st2 = get(urllib.parse.urljoin(final, sub), 4000, 12)
        return st2 == 200
    except Exception:
        return False


sources = sum((files_of(r) for r in REPOS), []) + [(u, "iptv-org") for u in EXTRA]
print("files", len(sources))
cands = {}
for url, src in sources:
    try:
        txt = get(url)[0].decode("utf-8", "ignore")
    except Exception:
        continue
    for n, u, s in extract(txt, src):
        if PAID.search(n): continue
        cands.setdefault(u, (n, s))
print("candidates", len(cands))
items = list(cands.items())
with cf.ThreadPoolExecutor(32) as ex:
    ok = list(ex.map(lambda kv: works(kv[0]), items))
good = [{"name": n, "url": u, "src": s} for (u, (n, s)), o in zip(items, ok) if o]
good.sort(key=lambda c: c["name"].lower())
os.makedirs("reports", exist_ok=True)
json.dump(good, open("reports/kurdish2.json", "w", encoding="utf-8"), ensure_ascii=False, indent=1)
print("working", len(good))

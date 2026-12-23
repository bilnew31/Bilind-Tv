"""گەڕیان ل کەنالێت کوردی یێت هێشتا د ئەپی دا نینن. تنێ ڕاپۆرت: channels.json ناگوهۆڕیت."""
import json, os, re, subprocess, urllib.request, urllib.parse, concurrent.futures as cf
UA = "Mozilla/5.0 (Linux; Android 12; SmartTV) AppleWebKit/537.36 Chrome/120 Safari/537.36"
PAT = re.compile(r"kurdmax|kurd ?max|speda|sp[eê]de|pelistank|p[eê]l[iî]stank|gulan|\bknn\b|\bvin ?tv|korek|new ?line|jamawar|\bnet ?tv\b|\brega\b|tishk|rudaw|kurdistan ?24|\bk24|aryen|badinan|bahdinan|parward|perwerde|hormzyar|hormizyar|rehber|dilok|\bamed\b|hawler|hewler|gali ?kurd|kurdsat|hengaw|kurd|zanko|\bchra\b|xendan|westga|shingal|[eê]zidi|lalish|duhok|dhok|zakho|zaxo|dalal|nubar|pe[sş]hm|slemani|sulaim|erbil|soran\b|garmian|raparin|chamchamal|kalar|korek|zarok|pepule|kanal ?4|roj ?news|کورد|هەولێر|سلێمان|دهۆک|زاخۆ|پەروەرد|سپێدە|گولان|پێشمەرگ", re.I)
BAD = re.compile(r"bein|osn|shahid|netflix|ssc\b|hbo|dazn|movie|cinema|film|drama|series|xxx|adult|radio|\bfm\b|kurdu|kurdele|kurdela|kurdish movie", re.I)
XT = re.compile(r"/(live/)?[^/]+/[^/]+/\d+(\.ts|\.m3u8)?$|/get\.php|username=|password=", re.I)
def get(u, n=4_000_000, t=20):
    with urllib.request.urlopen(urllib.request.Request(u, headers={"User-Agent": UA}), timeout=t) as r:
        return r.read(n).decode("utf-8", "ignore")
app = json.load(open("web/channels.json"))["channels"]
have = {c["url"] for c in app}
found = {}
def scan(spec):
    repo, path = spec.split("\t", 1)
    try: txt = get(f"https://raw.githubusercontent.com/{repo}/HEAD/{urllib.parse.quote(path)}")
    except Exception: return []
    out, info = [], None
    for l in txt.splitlines():
        l = l.strip()
        if l.startswith("#EXTINF"): info = l
        elif l.startswith("http") and info:
            lg = (re.search(r'tvg-logo="([^"]*)"', info) or [0, ""])[1]
            out.append((info.rsplit(",", 1)[-1].strip(), l.split("|")[0], lg)); info = None
    if not out:
        for m in re.finditer(r"https?://[^\s\"'<>\\,)]+\.m3u8[^\s\"'<>\\,)]*", txt):
            ctx = txt[max(0, m.start() - 160): m.start()]
            nm = re.findall(r"(?:name|title|label)[\"']?\s*[:=]\s*[\"']([^\"']{2,60})[\"']", ctx, re.I)
            if nm: out.append((nm[-1], m.group(0), ""))
    return [(n, u, lg, repo) for n, u, lg in out if (PAT.search(n)) and not BAD.search(n)]
with cf.ThreadPoolExecutor(24) as ex:
    for rs in ex.map(scan, json.load(open("scripts/kurdish3_files.json"))):
        for n, u, lg, repo in rs:
            if u in have or XT.search(u.split("?")[0]) or XT.search(u): continue
            e = found.setdefault(u, {"name": n, "url": u, "logo": lg, "src": []})
            if repo not in e["src"]: e["src"].append(repo)
            e["logo"] = e["logo"] or lg
print("candidates", len(found))
def test(e):
    u = e["url"]
    try:
        t = get(u, 40000, 12)
        if "#EXTM3U" not in t: return None
        if "#EXT-X-STREAM-INF" in t:
            s = [l for l in t.splitlines() if l and not l.startswith("#")]
            t = get(urllib.parse.urljoin(u, s[0]), 40000, 12)
        if "#EXTINF" not in t: return None
        e["vod"] = "#EXT-X-ENDLIST" in t
        return e
    except Exception: return None
with cf.ThreadPoolExecutor(32) as ex: ok = [e for e in ex.map(test, found.values()) if e and not e["vod"]]
ok.sort(key=lambda e: e["name"].lower())
os.makedirs("reports/k3", exist_ok=True)
def shot(ie):
    i, e = ie
    try:
        subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-user_agent", UA, "-i", e["url"], "-frames:v", "1", "-vf", "scale=320:180", f"/tmp/{i:03d}.jpg"], timeout=60)
    except Exception: pass
    e["frame"] = os.path.exists(f"/tmp/{i:03d}.jpg")
with cf.ThreadPoolExecutor(6) as ex: list(ex.map(shot, enumerate(ok)))
json.dump(ok, open("reports/kurdish3.json", "w"), ensure_ascii=False, indent=1)
from PIL import Image, ImageDraw
for p in range(0, len(ok), 30):
    im = Image.new("RGB", (5 * 320, 6 * 204), "black"); d = ImageDraw.Draw(im)
    for k, e in enumerate(ok[p:p + 30]):
        x, y = k % 5 * 320, k // 5 * 204
        if e["frame"]:
            try: im.paste(Image.open(f"/tmp/{p + k:03d}.jpg"), (x, y))
            except Exception: pass
        d.text((x + 4, y + 184), f"{p + k} {e['name']}".encode("ascii", "ignore").decode()[:48], fill="yellow")
    im.save(f"reports/k3/sheet{p // 30}.jpg", quality=80)
print("working", len(ok))

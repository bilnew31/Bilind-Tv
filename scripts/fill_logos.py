"""
دانانا لۆگۆیان بۆ هەمی کەنالێت بێ لۆگۆ:
 ١) ب لینکێ پەخشێ ل لیستێت iptv-org و لیستێت کوردی (tvg-logo)
 ٢) ب tvg-id ← iptv-org/api/logos.json
 ٣) ب ناڤێ کەنالی ← iptv-org/api/channels.json + logos.json
 ٤) ئەگەر چ نەبوو: لۆگۆیەکێ نڤیسینی یێ جوان (ناڤێ کەنالی)
"""
import concurrent.futures as cf, io, json, os, re, urllib.request, urllib.parse, hashlib
from PIL import Image, ImageDraw, ImageFont

UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36"
TOKEN = os.environ.get("GH_TOKEN", "")
BASE = "https://iptv-org.github.io/iptv/"
LISTS = ["countries/iq", "countries/sa", "countries/ae", "countries/kw", "countries/qa", "countries/bh", "countries/om",
         "countries/eg", "countries/lb", "countries/tr", "countries/ir", "countries/sy", "languages/kur", "languages/ckb",
         "languages/kmr", "languages/fas", "categories/news", "categories/sports", "categories/kids", "categories/religious", "categories/documentary", "countries/cn", "countries/pk", "countries/do", "countries/de", "countries/jo", "countries/ps", "countries/ly", "countries/sd", "countries/dz", "countries/ma", "countries/az", "countries/fr", "countries/it", "countries/kr", "countries/es", "countries/at", "countries/ph", "countries/tn", "countries/ye", "countries/uk", "countries/ru", "countries/af", "countries/cy"]
KREPOS = ["HalowTV/Kurdish-Logo", "jamaladin24/page", "mzerem18-cpu/AshteTV", "kurdikebord/kurdikebord.github.io"]
MANUAL = {"zagros24": "logos/zagros.png", "imkquran": "logos/imk.png"}


def get(url, n=4_000_000, t=25, api=False):
    h = {"User-Agent": UA}
    if api and TOKEN: h["Authorization"] = "Bearer " + TOKEN
    return urllib.request.urlopen(urllib.request.Request(url, headers=h), timeout=t).read(n)


norm = lambda u: u.replace("//live//DB//", "/live/DB/").replace("//HLS//", "/HLS/").split("?")[0].rstrip("/")
key = lambda s: re.sub(r"[^a-z0-9]", "", re.sub(r"\s*\((\d{3,4}p|SD|HD|FHD)\)|\[[^\]]*\]|\bhd\b|\btv\b", "", s.lower().split(" – ")[0]))

# ---- کۆمکرنا لۆگۆیان ژ لیستان ----
by_url, by_id = {}, {}
def scan_m3u(text):
    info = None
    for line in text.splitlines():
        line = line.strip()
        if line.startswith("#EXTINF"): info = line
        elif line.startswith("http") and info:
            lg = (re.search(r'tvg-logo="([^"]*)"', info) or [None, ""])[1]
            tid = (re.search(r'tvg-id="([^"@]*)', info) or [None, ""])[1]
            if lg.startswith("http"): by_url.setdefault(norm(line), lg)
            if tid: by_id.setdefault(norm(line), tid)
            info = None

for l in LISTS:
    try: scan_m3u(get(BASE + l + ".m3u").decode("utf-8", "ignore"))
    except Exception as e: print("list", l, e)
for repo in KREPOS:
    try:
        info = json.loads(get(f"https://api.github.com/repos/{repo}", api=True)); br = info.get("default_branch", "main")
        tree = json.loads(get(f"https://api.github.com/repos/{repo}/git/trees/{br}?recursive=1", api=True))
        for x in tree.get("tree", []):
            if x["type"] == "blob" and re.search(r"\.(m3u8?|json|txt|js|html)$|^[^.]+$", x["path"]) and x.get("size", 0) < 3_000_000:
                txt = get(f"https://raw.githubusercontent.com/{repo}/{br}/{urllib.parse.quote(x['path'])}").decode("utf-8", "ignore")
                scan_m3u(txt)
                try:
                    def walk(o):
                        if isinstance(o, dict):
                            u = next((v for v in o.values() if isinstance(v, str) and ".m3u8" in v and v.startswith("http")), None)
                            lg = next((o[k] for k in ("logo", "image", "icon", "img") if isinstance(o.get(k), str) and o[k].startswith("http")), None)
                            if u and lg: by_url.setdefault(norm(u), lg)
                            for v in o.values(): walk(v)
                        elif isinstance(o, list):
                            for v in o: walk(v)
                    walk(json.loads(txt))
                except Exception: pass
    except Exception as e: print("repo", repo, e)
print("urls with logo", len(by_url))

api_logos = json.loads(get("https://iptv-org.github.io/api/logos.json", 60_000_000, 120))
api_ch = json.loads(get("https://iptv-org.github.io/api/channels.json", 60_000_000, 120))
logo_of_id = {}
for x in sorted(api_logos, key=lambda x: -(x.get("width") or 0)):
    if x.get("format") != "SVG" or x["channel"] not in logo_of_id:
        logo_of_id.setdefault(x["channel"], x["url"])
name_to_id = {}
for c in api_ch:
    for n in [c.get("name", "")] + (c.get("alt_names") or []):
        if n: name_to_id.setdefault(key(n), c["id"])

# ---- لۆگۆ بۆ هەر کەنالەکێ بێ لۆگۆ ----
data = json.load(open("web/channels.json", encoding="utf-8"))
todo = [c for c in data["channels"] if not c["logo"]]
print("without logo", len(todo))


def save(c, url):
    raw = get(url, 6_000_000, 25)
    if url.lower().endswith(".svg") or raw[:200].lstrip().startswith((b"<svg", b"<?xml")):
        import cairosvg
        raw = cairosvg.svg2png(bytestring=raw, output_height=240)
    im = Image.open(io.BytesIO(raw)).convert("RGBA")
    bb = im.getbbox()
    if bb: im = im.crop(bb)
    if im.width < 24 or im.height < 12: raise ValueError("tiny")
    im.thumbnail((400, 240))
    sub = "logos/w/" if c["id"].startswith("w-") else "logos/"
    path = sub + c["id"].removeprefix("w-") + ".png"
    os.makedirs("web/" + sub, exist_ok=True)
    im.save("web/" + path)
    return path


def find(c):
    if c["id"] in MANUAL and os.path.exists("web/" + MANUAL[c["id"]]): return MANUAL[c["id"]]
    cands = []
    u = norm(c["url"])
    if u in by_url: cands.append(by_url[u])
    tid = by_id.get(u)
    if tid and tid in logo_of_id: cands.append(logo_of_id[tid])
    nid = name_to_id.get(key(c["name"]))
    if nid and nid in logo_of_id: cands.append(logo_of_id[nid])
    cands = [x for x in cands if "rebin4k" not in x]   # لۆگۆیێ خەلەت
    for url in cands:
        try: return save(c, url)
        except Exception: continue
    return ""


with cf.ThreadPoolExecutor(16) as ex:
    found = list(ex.map(find, todo))
n_real = 0
for c, f in zip(todo, found):
    if f: c["logo"] = f; n_real += 1
print("real logos found", n_real)

# ---- لۆگۆیێ نڤیسینی بۆ یێت مای ----
FONT = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
COLORS = [(255, 61, 90), (47, 107, 255), (18, 163, 107), (255, 138, 0), (139, 92, 246), (14, 165, 183), (225, 29, 116), (100, 116, 139)]
n_text = 0
for c in data["channels"]:
    if c["logo"]: continue
    label = re.sub(r"\s*\((\d{3,4}p|SD|HD)\)", "", c["name"].split(" – ")[0]).strip()
    words = label.split()
    lines = [" ".join(words[:2]), " ".join(words[2:4])] if len(words) > 2 else [label]
    col = COLORS[int(hashlib.md5(label.encode()).hexdigest(), 16) % len(COLORS)]
    W, H = 400, 240
    im = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.rounded_rectangle([0, 0, W - 1, H - 1], 40, fill=col + (255,))
    d.rounded_rectangle([0, H * 0.62, W - 1, H - 1], 40, fill=tuple(int(v * .8) for v in col) + (255,))
    size = 64
    while size > 22:
        f = ImageFont.truetype(FONT, size)
        if all(d.textlength(l, font=f) < W - 40 for l in lines) and size * len(lines) * 1.15 < H - 40: break
        size -= 2
    total = len(lines) * size * 1.15
    y = (H - total) / 2
    for l in lines:
        d.text((W / 2, y + size * .55), l, font=f, fill="white", anchor="mm")
        y += size * 1.15
    sub = "logos/w/" if c["id"].startswith("w-") else "logos/"
    path = sub + "t-" + c["id"].removeprefix("w-") + ".png"
    os.makedirs("web/" + sub, exist_ok=True)
    im.save("web/" + path)
    c["logo"] = path; n_text += 1
print("text logos", n_text)
json.dump(data, open("web/channels.json", "w", encoding="utf-8"), ensure_ascii=False, indent=2)

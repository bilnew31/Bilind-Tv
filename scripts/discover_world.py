"""
گەڕیان ل کەنالێت بێ بەرامبەر یێت عەرەبی، تورکی، فارسی، وەرزش و نووچەیێت جیهانی (iptv-org)،
تاقیکرنا هەر لینکەکی، و نڤیسینا reports/world.json + web/logos/w/<id>.png
"""
import concurrent.futures as cf, io, json, os, re, urllib.request, urllib.parse

UA = "Mozilla/5.0 (Linux; Android 12; SmartTV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36"
BASE = "https://iptv-org.github.io/iptv/"

# پۆل ← لیست
GROUPS = [
    ("ar_iq", "عیراقی", ["countries/iq"]),
    ("ar_gulf", "خەلیجی", ["countries/sa", "countries/ae", "countries/kw", "countries/qa", "countries/bh", "countries/om"]),
    ("ar_eg", "میسری", ["countries/eg"]),
    ("ar_lb", "لوبنانی", ["countries/lb"]),
    ("tr", "تورکی", ["countries/tr"]),
    ("fa", "فارسی", ["countries/ir", "languages/fas"]),
]
SPORT_SRC = ["categories/sports"]
NEWS_SRC = ["categories/news"]
WORLD_NEWS = ["al jazeera", "france 24", "dw ", "dw (", "dw english", "dw arabic", "euronews", "trt world", "sky news arabia",
              "al arabiya", "alarabiya", "cgtn", "nhk world", "bloomberg", "cna", "i24news", "rt arabic", "bbc arabic",
              "trt arabi", "al hadath", "asharq", "abc news", "cbs news", "nbc news", "cnn"]
SPORT_KEEP_LANG = re.compile(r"\.(iq|sa|ae|kw|qa|bh|om|eg|lb|tr|ir|ma|dz|tn|jo|sy)@", re.I)
SKIP = re.compile(r"xxx|adult|\+18|18\+|erotic|playboy|hustler|\[Geo-blocked\]|\[Not 24/7\]", re.I)
SKIP_ID = {"kurd", "rudaw", "kurdsat", "kurdistan", "zagros", "waar", "payam", "nrt", "k24", "channel8"}


def get(url, n=20000, t=12):
    r = urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": UA}), timeout=t)
    return r.status, r.read(n), r.geturl()


def parse(m3u):
    out, info = [], None
    for line in m3u.splitlines():
        if line.startswith("#EXTINF"):
            info = line
        elif line.startswith("http") and info:
            a = lambda k: (re.search(k + r'="([^"]*)"', info) or [None, ""])[1]
            name = info.rsplit(",", 1)[-1].strip()
            out.append({"name": name, "url": line.strip(), "logo": a("tvg-logo"), "tvgid": a("tvg-id"), "group": a("group-title")})
            info = None
    return out


def fetch_list(path):
    try:
        return parse(urllib.request.urlopen(BASE + path + ".m3u", timeout=60).read().decode("utf-8", "ignore"))
    except Exception as e:
        print("list fail", path, e); return []


def works(url):
    try:
        st, body, final = get(url)
        txt = body.decode("utf-8", "ignore")
        if "#EXTM3U" not in txt[:200]:
            return False
        sub = next((l.strip() for l in txt.splitlines() if l.strip() and not l.startswith("#")), "")
        if not sub:
            return True
        st2, b2, _ = get(urllib.parse.urljoin(final, sub), 4000)
        return st2 == 200
    except Exception:
        return False


def clean(name):
    return re.sub(r"\s*\((\d{3,4}p|SD|HD)\)|\s*\[[^\]]*\]", "", name).strip()


def key(c):
    return (c["tvgid"].split("@")[0] or clean(c["name"])).lower()


cands = []
for gid, gname, paths in GROUPS:
    for p in paths:
        for c in fetch_list(p):
            c["cat"] = gid; cands.append(c)
for c in sum((fetch_list(p) for p in SPORT_SRC), []):
    if SPORT_KEEP_LANG.search(c["tvgid"] + "@"):
        c["cat"] = "sport"; cands.append(c)
for c in sum((fetch_list(p) for p in NEWS_SRC), []):
    n = c["name"].lower() + " "
    if any(w in n for w in WORLD_NEWS):
        c["cat"] = "world"; cands.append(c)

# Sports ژ لیستا وەلاتان ژی
for c in cands:
    if "sport" in c["group"].lower() and c["cat"].startswith(("ar_", "tr", "fa")):
        c["cat"] = "sport"

seen, uniq = set(), []
for c in cands:
    k = key(c)
    if SKIP.search(c["name"] + " " + c["group"]) or k in seen or any(s in k for s in SKIP_ID):
        continue
    seen.add(k); uniq.append(c)
print("candidates", len(uniq))

with cf.ThreadPoolExecutor(32) as ex:
    ok = list(ex.map(lambda c: works(c["url"]), uniq))
good = [c for c, o in zip(uniq, ok) if o]
print("working", len(good))

# لۆگۆ
os.makedirs("web/logos/w", exist_ok=True)
from PIL import Image


def logo(c):
    if not c["logo"].startswith("http"):
        return ""
    cid = c["id"]
    try:
        _, data, _ = get(c["logo"], 3_000_000, 15)
        im = Image.open(io.BytesIO(data)).convert("RGBA")
        bbox = im.getbbox()
        if bbox: im = im.crop(bbox)
        im.thumbnail((320, 200))
        im.save(f"web/logos/w/{cid}.png")
        return f"logos/w/{cid}.png"
    except Exception:
        return ""


ids = set()
for c in good:
    base = re.sub(r"[^a-z0-9]+", "-", key(c)).strip("-")[:40] or "ch"
    cid, i = base, 2
    while cid in ids:
        cid = f"{base}-{i}"; i += 1
    ids.add(cid); c["id"] = cid
with cf.ThreadPoolExecutor(16) as ex:
    logos = list(ex.map(logo, good))

out = [{"id": "w-" + c["id"], "name": clean(c["name"]), "category": c["cat"], "logo": l, "url": c["url"]}
       for c, l in zip(good, logos)]
out.sort(key=lambda c: (c["category"], c["name"].lower()))
os.makedirs("reports", exist_ok=True)
json.dump(out, open("reports/world.json", "w", encoding="utf-8"), ensure_ascii=False, indent=1)
from collections import Counter
print(Counter(c["category"] for c in out))
print("with logo", sum(1 for c in out if c["logo"]))

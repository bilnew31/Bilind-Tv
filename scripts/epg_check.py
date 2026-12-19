"""پشکنین: کیژ کەنالێت کوردی EPG (ڕێبەرێ پرۆگرامان) هەیە د ژێدەرێت گشتی دا."""
import json, re, gzip, io, urllib.request, datetime, xml.etree.ElementTree as ET

UA = {"User-Agent": "Mozilla/5.0 BilindTV-EPG-check"}
def get(url, timeout=60):
    req = urllib.request.Request(url, headers=UA)
    with urllib.request.urlopen(req, timeout=timeout) as r:
        data = r.read()
    if url.endswith(".gz") or data[:2] == b"\x1f\x8b":
        data = gzip.decompress(data)
    return data

def norm(s):
    s = s.lower().split(" – ")[0]
    s = re.sub(r"\b(tv|hd|channel|kanal|kurdistan|kurdish|kurd)\b", lambda m: m.group(0), s)
    return re.sub(r"[^a-z0-9]", "", s)

chs = json.load(open("web/channels.json"))["channels"]
ku = [c for c in chs if not c["id"].startswith("w-")]
names = {c["id"]: c["name"].split(" – ")[0].strip() for c in ku}
keys = {cid: norm(n) for cid, n in names.items()}
report = {"iptv_org": {}, "xmltv": {}, "sources": {}}

# 1) iptv-org: channels + guides
try:
    ich = json.loads(get("https://iptv-org.github.io/api/channels.json"))
    gd = json.loads(get("https://iptv-org.github.io/api/guides.json"))
    by_ch = {}
    for g in gd:
        if g.get("channel"): by_ch.setdefault(g["channel"], []).append(g)
    for c in ich:
        if c.get("country") not in ("IQ", "TR", "IR", "SY", "DE", "SE", "GB", "NL", "FR", None) and not re.search("kurd", c.get("name", ""), re.I):
            continue
        k = norm(c["name"])
        for cid, kk in keys.items():
            if kk and (k == kk or k == kk + "tv" or kk == k + "tv"):
                report["iptv_org"].setdefault(cid, []).append({"iptv_id": c["id"], "name": c["name"], "guides": by_ch.get(c["id"], [])})
    report["sources"]["iptv-org"] = "ok"
except Exception as e:
    report["sources"]["iptv-org"] = f"error {e}"

# 2) XMLTV فایلێت گشتی
urls = [
    "https://epg.pw/xmltv/epg_IQ.xml.gz", "https://epg.pw/xmltv/epg_TR.xml.gz", "https://epg.pw/xmltv/epg_IQ.xml",
    "https://www.open-epg.com/files/iraq1.xml.gz", "https://www.open-epg.com/files/iraq2.xml.gz",
    "https://www.open-epg.com/files/turkey1.xml.gz", "https://www.open-epg.com/files/kurdistan1.xml.gz",
    "https://iptv-epg.org/files/epg-iq.xml.gz", "https://iptv-epg.org/files/epg-tr.xml.gz",
]
try:
    idx = get("https://epgshare01.online/epgshare01/").decode("utf-8", "ignore")
    for f in sorted(set(re.findall(r'href="([^"]+\.xml\.gz)"', idx))):
        if re.search(r"(IQ|TR|KURD|ARAB|ALL_SOURCES1)", f, re.I):
            urls.append("https://epgshare01.online/epgshare01/" + f.split("/")[-1])
    report["sources"]["epgshare01-index"] = "ok"
except Exception as e:
    report["sources"]["epgshare01-index"] = f"error {e}"

now = datetime.datetime.utcnow()
for u in urls:
    try:
        data = get(u, timeout=180)
    except Exception as e:
        report["sources"][u] = f"error {e}"; continue
    report["sources"][u] = f"ok {len(data)//1024} KB"
    try:
        root = ET.fromstring(data)
    except Exception as e:
        report["sources"][u] += f" parse-error {e}"; continue
    xch = {}
    for c in root.iter("channel"):
        dn = [d.text or "" for d in c.findall("display-name")]
        xch[c.get("id")] = dn
    matched = {}
    for xid, dns in xch.items():
        for dn in dns + [xid]:
            k = norm(dn)
            for cid, kk in keys.items():
                if kk and len(kk) >= 3 and (k == kk or k == kk + "tv" or kk == k + "tv"):
                    matched.setdefault(cid, set()).add(xid)
    for cid, xids in matched.items():
        for xid in xids:
            progs = [p for p in root.iter("programme") if p.get("channel") == xid]
            last = max((p.get("stop", "")[:14] for p in progs), default="")
            sample = [(p.get("start", "")[:12], (p.findtext("title") or "")[:40]) for p in progs[:3]]
            report["xmltv"].setdefault(cid, []).append({"src": u, "xml_id": xid, "names": xch[xid], "programmes": len(progs), "until": last, "sample": sample})

json.dump(report, open("reports/epg.json", "w"), ensure_ascii=False, indent=1)
print("iptv-org matches:", {k: [(x["iptv_id"], len(x["guides"])) for x in v] for k, v in report["iptv_org"].items()})
print("xmltv matches:", {k: [(x["xml_id"], x["programmes"], x["until"]) for x in v] for k, v in report["xmltv"].items()})
for k, v in report["sources"].items(): print(k, v)

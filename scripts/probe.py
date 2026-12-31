# هەمی لینکێن web/channels.json تاقی دکەت (تنێ ڕاپۆرت، چ ناگوهۆڕیت)
import json, subprocess, os
from concurrent.futures import ThreadPoolExecutor
UA="Mozilla/5.0 (Linux; Android 12; SmartTV) AppleWebKit/537.36 Chrome/120 Safari/537.36"
C=json.load(open("web/channels.json",encoding="utf-8"))["channels"]
def t(c):
    st=""
    for k in range(2):
        cmd=["curl","-sL","--max-time","20","-A",c.get("userAgent") or UA,"-w","\n%{http_code}"]
        if c.get("referer"): cmd+=["-e",c["referer"]]
        try:
            o=subprocess.run(cmd+["--max-filesize","3000000",c["url"]],capture_output=True,timeout=30).stdout.decode("utf-8","ignore")
        except Exception as e: st="err"; continue
        body,_,code=o.rpartition("\n"); st=code
        if "#EXTM3U" in body[:300]: return {"id":c["id"],"ok":True,"code":code}
    return {"id":c["id"],"ok":False,"code":st}
with ThreadPoolExecutor(24) as ex: R=list(ex.map(t,C))
os.makedirs("reports/k3",exist_ok=True)
json.dump(R,open("reports/probe.json","w"),indent=0)
print(sum(r["ok"] for r in R),"/",len(R))

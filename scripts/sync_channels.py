"""web/channels.json ← کۆپی بۆ assets یێن ئەپی و FALLBACK یا وێبێ"""
import json
d=json.load(open("web/channels.json",encoding="utf-8"))
json.dump(d,open("android/app/src/main/assets/channels.json","w",encoding="utf-8"),ensure_ascii=False,indent=2)
s=open("web/index.html",encoding="utf-8").read(); a=s.index("const FALLBACK = "); b=s.index("\n",a)
old=json.loads(s[a+17:b].rstrip().rstrip(";")); n={k:d[k] for k in old if k in d}
s=s[:a]+"const FALLBACK = "+json.dumps(n,ensure_ascii=False,separators=(",",":"))+";"+s[b:]
open("web/index.html","w",encoding="utf-8").write(s); print(len(d["channels"]))

import json, re, sys, unicodedata, urllib.request, socket
socket.setdefaulttimeout(12)
UA = "LietuviskasRadijas/1.0 (Android)"
def get(url):
    r = urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": UA}), timeout=20)
    return r.read()
lst = None
for h in ["all.api.radio-browser.info","de1.api.radio-browser.info","de2.api.radio-browser.info","fi1.api.radio-browser.info"]:
    try:
        lst = json.loads(get(f"https://{h}/json/stations/bycountrycodeexact/LT?hidebroken=false&limit=2000")); break
    except Exception as e: print("RB fail", h, e)
print("RB stations:", len(lst))
noise = set("fm radijas radio radijo stotis lt mp3 aac aacp hq lq online live lithuania lietuva kbps 64 128 160 192 256 320".split())
def norm(n):
    s = unicodedata.normalize("NFD", n.lower()); s = "".join(c for c in s if not unicodedata.combining(c)).replace("-", "")
    return frozenset(w for w in re.sub(r"[^a-z0-9]+", " ", s).split() if w not in noise)
src = open(sys.argv[1], encoding="utf-8").read()
defs = re.findall(r'StationDef\(\s*"(\w+)",\s*"([^"]+)",.*?listOf\(([^)]*)\)\s*,?\s*(?:"([^"]+)")?', src, re.S)
def probe(url):
    try:
        req = urllib.request.Request(url, headers={"User-Agent": UA, "Icy-MetaData": "1"})
        r = urllib.request.urlopen(req, timeout=12)
        h = r.headers; data = r.read(4000)
        return f"HTTP {r.status} type={h.get('Content-Type')} icy-name={h.get('icy-name')!r} final={r.geturl()} bytes={len(data)}"
    except Exception as e:
        return f"FAIL {type(e).__name__}: {e}"
codec = {"MP3":3,"AAC":2,"AAC+":1}
for sid, name, aliases, fb in defs:
    keys = {norm(a) for a in re.findall(r'"([^"]+)"', aliases)} - {frozenset()}
    hits = sorted([s for s in lst if norm(s["name"]) in keys], key=lambda s: (-s["lastcheckok"], -codec.get(s["codec"].upper(),0), -(s["votes"]+s["clickcount"])))
    print(f"\n=== {sid} ({name}) keys={[sorted(k) for k in keys]}")
    seen=set()
    for s in hits:
        u = s["url_resolved"] or s["url"]
        if u in seen: continue
        seen.add(u)
        print(f"  RB '{s['name']}' ok={s['lastcheckok']} {s['codec']} {s['bitrate']} v={s['votes']} url={u}")
        print("     ->", probe(u))
    if fb: print(f"  FALLBACK {fb}\n     ->", probe(fb))
print("\n\n=== VISOS LT STOTYS (RB) ===")
for s in sorted(lst, key=lambda s: s["name"].lower()):
    print(f"{s['name']!r} ok={s['lastcheckok']} {s['codec']} {s['bitrate']} v={s['votes']} {s['url_resolved'] or s['url']}")
# Paieška be šalies filtro
for q in ["classic rock", "extra fm", "pukas", "saules", "start fm", "m-1", "m1"]:
    try:
        res = json.loads(get("https://de1.api.radio-browser.info/json/stations/byname/" + urllib.parse.quote(q) + "?limit=40"))
    except Exception as e:
        print("search fail", q, e); continue
    print(f"\n=== search '{q}' ===")
    for s in res:
        if s.get("countrycode") in ("LT",) or "lt" in (s.get("homepage") or ""):
            u = s["url_resolved"] or s["url"]
            print(f"  {s['name']!r} cc={s['countrycode']} ok={s['lastcheckok']} {u} home={s['homepage']}")
            print("     ->", probe(u))

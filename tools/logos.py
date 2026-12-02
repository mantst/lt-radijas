import re, os, json, io, hashlib, urllib.request, urllib.parse, socket
from PIL import Image, ImageDraw, ImageFont
socket.setdefaulttimeout(12)
UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36"
def get(url, n=3_000_000):
    r = urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": UA}), timeout=15)
    return r.read(n), r.geturl()
SITES = {
 "lrt_radijas": ["https://www.lrt.lt/mediateka/tiesiogiai/lrt-radijas"], "lrt_klasika": ["https://www.lrt.lt/mediateka/tiesiogiai/lrt-klasika"],
 "lrt_opus": ["https://www.lrt.lt/mediateka/tiesiogiai/lrt-opus"], "m1": ["https://www.m-1.fm/"], "m1_plius": ["https://www.m-1.fm/plius/", "https://m1plius.lt/"],
 "m1_dance": ["https://www.m-1.fm/dance/"], "lietus": ["https://www.lietus.fm/", "https://lietus.lt/"], "laluna": ["https://www.laluna.lt/"],
 "power_hit": ["https://www.powerhitradio.lt/", "https://powerhitradio.tv3.lt/"], "radiocentras": ["https://www.rc.lt/"], "zip_fm": ["https://www.zipfm.lt/"],
 "relax_fm": ["https://www.relaxfm.lt/"], "gold_fm": ["https://www.goldfm.lt/"], "kelyje": ["https://www.kelyje.lt/"], "european_hit": ["https://www.ehr.lt/"],
 "easy_fm": ["https://www.easyfm.lt/"], "classic_rock": ["https://www.rockfm.lt/"], "ziniu": ["https://www.ziniuradijas.lt/"], "extra_fm": ["https://radio3.tv3.lt/"],
 "geras_fm": ["https://www.gerasfm.lt/"], "saules": ["https://www.saulesradijas.lt/", "https://saulesradijas.lt/"], "jazz_fm": ["https://www.jazzfm.lt/"],
 "pukas": ["https://www.pukas.lt/"], "pukas2": ["https://www.pukas.lt/"], "start_fm": ["https://www.startfm.lt/"], "marijos": ["https://www.marijosradijas.lt/"],
}
ORB = {"lrt_radijas":"lrtradijas","lrt_klasika":"lrtklasika","lrt_opus":"lrtopus","m1":"m1","m1_plius":"m1plius","m1_dance":"m1dance","lietus":"lietus","laluna":"laluna",
 "power_hit":"powerhit","radiocentras":"radiocentras","zip_fm":"zipfm","relax_fm":"relaxfm","gold_fm":"goldfm","kelyje":"kelyje","european_hit":"ehr","easy_fm":"easyfm",
 "classic_rock":"rockfm","ziniu":"ziniuradijas","extra_fm":"radio3","geras_fm":"gerasfm","saules":"saules","jazz_fm":"jazzfm","pukas":"pukas","pukas2":"pukas2","start_fm":"startfm","marijos":"marijosradijas"}
rb = {}
try:
    lst = json.loads(get("https://de1.api.radio-browser.info/json/stations/bycountrycodeexact/LT?limit=2000")[0])
except Exception as e: lst = []; print("rb fail", e)
os.makedirs("out/cand", exist_ok=True)
def candidates(sid):
    c = []
    for site in SITES.get(sid, []):
        try:
            html, final = get(site); html = html.decode("utf-8", "replace")
        except Exception as e: print(sid, "site fail", site, e); continue
        for m in re.finditer(r'<link[^>]+>', html, re.I):
            tag = m.group(0)
            if re.search(r'rel="[^"]*(apple-touch-icon|icon)[^"]*"', tag, re.I):
                h = re.search(r'href="([^"]+)"', tag)
                if h: c.append(("site-icon", urllib.parse.urljoin(final, h.group(1))))
        for m in re.finditer(r'<meta[^>]+(?:og:image|twitter:image)[^>]*>', html, re.I):
            h = re.search(r'content="([^"]+)"', m.group(0))
            if h: c.append(("og", urllib.parse.urljoin(final, h.group(1))))
        for m in re.finditer(r'<img[^>]+>', html, re.I):
            tag = m.group(0)
            if re.search(r'logo', tag, re.I):
                h = re.search(r'src="([^"]+)"', tag)
                if h: c.append(("img-logo", urllib.parse.urljoin(final, h.group(1))))
    slug = ORB.get(sid)
    if slug:
        try:
            html = get(f"https://onlineradiobox.com/lt/{slug}/")[0].decode("utf-8","replace")
            for h in re.findall(r'(https?:)?(//cdn\.onlineradiobox\.com/img/l/[^"\s]+)', html)[:2]:
                c.append(("orb", "https:" + h[1]))
        except Exception as e: print(sid, "orb fail", e)
    return c
results = {}
for sid in SITES:
    seen = set(); got = []
    for src, url in candidates(sid):
        if url in seen or url.lower().endswith(".svg") or "data:" in url: continue
        seen.add(url)
        try:
            data, _ = get(url)
            im = Image.open(io.BytesIO(data)); im.load()
            w, h = im.size
            if w < 48 or h < 48: continue
            fn = f"out/cand/{sid}__{len(got)}.png"
            im.convert("RGBA").save(fn)
            got.append({"src": src, "url": url, "w": w, "h": h, "file": fn})
        except Exception as e: pass
        if len(got) >= 6: break
    results[sid] = got
    print(sid, [(g["src"], g["w"], g["h"]) for g in got])
json.dump(results, open("out/cand/index.json", "w"), indent=1)
# kontaktų lapas
rows = list(results.items()); cell = 140
sheet = Image.new("RGB", (cell * 7 + 160, cell * len(rows)), "white"); d = ImageDraw.Draw(sheet)
for r, (sid, got) in enumerate(rows):
    d.text((4, r * cell + 60), sid, fill="black")
    for i, g in enumerate(got[:6]):
        im = Image.open(g["file"]); im.thumbnail((cell - 20, cell - 30))
        bg = Image.new("RGB", (cell - 10, cell - 10), (200, 200, 200)); bg.paste(im, (5, 5), im)
        sheet.paste(bg, (160 + i * cell, r * cell + 5))
        d.text((160 + i * cell, r * cell + cell - 22), f"{i} {g['src']} {g['w']}x{g['h']}", fill="black")
sheet.save("out/sheet.png")

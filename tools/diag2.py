import json, re, urllib.request, urllib.parse, socket
socket.setdefaulttimeout(12)
UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36"
def get(url, n=600000):
    r = urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": UA}), timeout=15)
    return r.read(n).decode("utf-8", "replace")
def probe(url):
    try:
        r = urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": UA, "Icy-MetaData": "1"}), timeout=12)
        d = r.read(3000)
        return f"HTTP {r.status} type={r.headers.get('Content-Type')} icy-name={r.headers.get('icy-name')!r} final={r.geturl()}"
    except Exception as e: return f"FAIL {e}"
pat = re.compile(r'https?://[^\s"\'<>\\]+?(?:\.mp3|\.aac|\.m3u8|\.pls|\.m3u|/stream|/live|/;|:\d{4}/[^\s"\'<>\\]*)', re.I)
for site in ["https://saulesradijas.lt/", "https://www.saulesradijas.lt/", "https://extrafm.lt/", "https://www.extrafm.lt/", "https://pukas.lt/", "https://www.rockfm.lt/", "https://rockfm.lt/"]:
    try:
        html = get(site)
        urls = set(pat.findall(html))
        scripts = re.findall(r'<script[^>]+src="([^"]+)"', html)
        print(f"\n### {site} len={len(html)} urls={len(urls)} scripts={len(scripts)}")
        for s in scripts[:25]:
            s = urllib.parse.urljoin(site, s)
            if any(x in s for x in ["jquery","google","facebook","gtag","cookie"]): continue
            try: urls |= set(pat.findall(get(s)))
            except Exception: pass
        for u in sorted(urls)[:30]:
            if any(x in u.lower() for x in [".js",".css","youtube","facebook","google"]): continue
            print("  ", u, "->", probe(u))
    except Exception as e: print(f"\n### {site} FAIL {e}")
for q in ["Saules Radijas", "Extra FM Lithuania", "Pukas", "Classic Rock FM Lithuania", "Rock FM Lithuania", "Kelyje"]:
    try:
        res = json.loads(get("https://opml.radiotime.com/Search.ashx?render=json&query=" + urllib.parse.quote(q)))
    except Exception as e: print("tunein fail", q, e); continue
    print(f"\n=== TuneIn '{q}'")
    for it in res.get("body", [])[:6]:
        if it.get("item") != "station": continue
        sid = it.get("guide_id"); print("  ", it.get("text"), sid, it.get("subtext"))
        try:
            t = json.loads(get(f"https://opml.radiotime.com/Tune.ashx?render=json&id={sid}"))
            for b in t.get("body", [])[:4]:
                u = b.get("url"); print("      ", b.get("media_type"), b.get("bitrate"), u, "->", probe(u) if u else "")
        except Exception as e: print("      tune fail", e)
for u in ["https://stream.extrafm.lt/extrafm.mp3","https://stream2.extrafm.lt/extrafm128.mp3","http://stream.extrafm.lt:8000/extrafm","https://stream2.rockfm.lt/crf128.mp3","https://stream1.rockfm.lt/crf128.mp3","https://stream2.rockfm.lt/rockfm128.mp3","http://stream.saulesradijas.lt:8000/live","http://saulesradijas.lt:8000/stream"]:
    print("guess", u, "->", probe(u))

import re, urllib.request, socket
socket.setdefaulttimeout(12)
UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36"
def get(url): return urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": UA}), timeout=15).read(800000).decode("utf-8","replace")
def probe(url):
    try:
        r = urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": UA, "Icy-MetaData": "1"}), timeout=12); r.read(3000)
        return f"HTTP {r.status} type={r.headers.get('Content-Type')} icy-name={r.headers.get('icy-name')!r} final={r.geturl()}"
    except Exception as e: return f"FAIL {e}"
for page in ["https://onlineradiobox.com/lt/saules/", "https://onlineradiobox.com/lt/extrafm/", "https://onlineradiobox.com/lt/radio3/", "https://onlineradiobox.com/lt/rockfm/", "https://onlineradiobox.com/lt/classicrock/", "https://radio3.tv3.lt/", "https://saulesradijas.lt/"]:
    try:
        h = get(page)
        streams = set(re.findall(r'stream="([^"]+)"', h)) | set(re.findall(r'(https?://[^\s"\'<>\\]+?(?:\.mp3|\.aac|\.m3u8|/stream|/live|revma\.com/[a-z0-9]+))', h, re.I))
        title = re.search(r"<title>(.*?)</title>", h, re.S)
        print(f"\n### {page} title={title.group(1).strip()[:80] if title else None} len={len(h)}")
        for s in sorted(streams)[:12]: print("  ", s, "->", probe(s))
    except Exception as e: print(f"\n### {page} FAIL {e}")
for u in ["https://n23-eu.rcs.revma.com/8cwskd80zxcwv"]: print("probe", u, probe(u))

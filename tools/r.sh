#!/bin/bash
UA="Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36"
probe() { u="$1"; printf "%s -> " "$u"; curl -sS -m 8 -A "LietuviskasRadijas/1.0 (Android)" -H "Icy-MetaData: 1" -L -o /dev/null -D /tmp/h.txt --max-filesize 60000 "$u" 2>&1 | head -1 | cut -c1-50 | tr -d '\n'; grep -iE "^HTTP|content-type|icy-name" /tmp/h.txt 2>/dev/null | tr -d '\r' | tr '\n' ' '; echo; rm -f /tmp/h.txt; }
mkdir -p out
for pg in https://radior.lt/online/ https://radior.lt/ https://www.radior.lt/; do
  echo "### $pg"; curl -sSL -m 15 -A "$UA" "$pg" -o /tmp/p.html -w "%{http_code} %{url_effective}\n"
  grep -oiE "(https?:)?//[^\"' <>()]+(\.mp3|\.aac|\.m3u8|\.pls|/stream[^\"' <>()]*|/live[^\"' <>()]*|:[0-9]{4}/[^\"' <>()]*|/listen/[^\"' <>()]*|radio\.co[^\"' <>()]*|zeno\.fm[^\"' <>()]*)" /tmp/p.html | sort -u | head -20 | tee -a /tmp/urls.txt
  grep -oiE '<(link|meta)[^>]+(icon|og:image)[^>]*>' /tmp/p.html | head -8
  for s in $(grep -oiE '<script[^>]+src="[^"]+"' /tmp/p.html | sed -E 's/.*src="([^"]+)"/\1/' | grep -viE "google|jquery|facebook|gtag|cookie" | head -15); do
    case "$s" in http*) ;; //*) s="https:$s";; *) s="https://radior.lt/${s#/}";; esac
    curl -sSL -m 10 -A "$UA" "$s" | grep -oiE "https?://[^\"' <>()]+(\.mp3|\.aac|\.m3u8|/stream[^\"' <>()]*|:[0-9]{4}/[^\"' <>()]*|/listen/[^\"' <>()]*)" | sort -u | head -5 | tee -a /tmp/urls.txt
  done
done
echo "### orb"; for slug in radior r radio-r; do curl -sSL -m 12 -A "$UA" "https://onlineradiobox.com/lt/$slug/" | grep -oE 'stream="[^"]+"|cdn\.onlineradiobox\.com/img/l/[^"]+' | sort -u | head -4 | sed "s/^/$slug: /"; done
echo "### RB"; curl -s "https://de1.api.radio-browser.info/json/stations/bycountrycodeexact/LT?limit=2000" | python3 -c "
import json,sys
for s in json.load(sys.stdin):
    n=s['name'].lower()
    if 'radio r' in n or n.strip() in ('r','radior','radijas r') or 'radior' in n.replace(' ',''): print(repr(s['name']), s['lastcheckok'], s['codec'], s['url_resolved'] or s['url'], s['favicon'], s['homepage'])"
echo "### probes"; sort -u /tmp/urls.txt | sed -E 's#^//#https://#' | while read u; do probe "$u"; done

#!/bin/bash
UA="Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36"
probe() { u="$1"; printf "%s -> " "$u"; curl -sS -m 8 -A "LietuviskasRadijas/1.0 (Android)" -H "Icy-MetaData: 1" -L -o /tmp/b.bin -D /tmp/h.txt --max-filesize 120000 "$u" 2>&1 | head -1 | cut -c1-40 | tr -d '\n'; grep -iE "^HTTP|content-type|icy-name|icy-description|icy-url" /tmp/h.txt 2>/dev/null | tr -d '\r' | tr '\n' ' '; t=$(strings /tmp/b.bin 2>/dev/null | grep -o "StreamTitle='[^']*'" | head -1); echo " $t"; rm -f /tmp/h.txt /tmp/b.bin; }
echo "### RB power hit"
for cc in LT LV EE; do curl -s "https://de1.api.radio-browser.info/json/stations/bycountrycodeexact/$cc?limit=3000" | python3 -c "
import json,sys
for s in json.load(sys.stdin):
    n=s['name'].lower()
    if 'power' in n or 'phr' in n: print('$cc', repr(s['name']), s['lastcheckok'], s['codec'], s['bitrate'], s['url_resolved'] or s['url'], s['homepage'])"; done | tee /tmp/rb.txt
echo "### sites"
for pg in https://powerhitradio.tv3.lt/ https://www.powerhitradio.lt/ https://tv3.lt/radijas https://www.tv3.lt/ https://radio3.tv3.lt/ https://onlineradiobox.com/lt/powerhit/ https://onlineradiobox.com/lt/phr/; do
  echo "--- $pg"; curl -sSL -m 15 -A "$UA" "$pg" -o /tmp/p.html -w "%{http_code} %{url_effective}\n"
  grep -oiE '(https?:)?//[^"'"'"' <>()\\]+(\.mp3|\.aac|\.m3u8|revma\.com/[a-z0-9]+|leviracloud\.eu/[^"'"'"' <>()\\]+|/stream[^"'"'"' <>()\\]*)|stream="[^"]+"' /tmp/p.html | sort -u | head -12 | tee -a /tmp/urls.txt
done
echo "### probes"
(grep -oE "https?://[^ ]+" /tmp/rb.txt; grep -oE "https?://[^\" ]+|//[^\" ]+" /tmp/urls.txt | sed -E 's#^//#https://#'; echo https://ice.leviracloud.eu/phr192-mp3; echo https://n02a-eu.rcs.revma.com/f31w7e0fveuvv; echo https://ice.leviracloud.eu/phrlt128-mp3; echo https://ice.leviracloud.eu/phr-lt-128.mp3; echo https://stream.powerhitradio.lt/phr128.mp3) | grep -viE "\.(js|css|png|jpg)$|homepage|tv3.lt/?$|powerhitradio.lt/?$" | sort -u | while read u; do probe "$u"; done

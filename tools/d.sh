#!/bin/bash
UA="LietuviskasRadijas/1.0 (Android)"
probe() { u="$1"; printf "%s -> " "$u"; curl -sS -m 8 -A "$UA" -H "Icy-MetaData: 1" -L -o /dev/null -D /tmp/h.txt --max-filesize 100000 "$u" 2>&1 | head -1 | tr -d '\n'; grep -iE "^HTTP|content-type|icy-name" /tmp/h.txt 2>/dev/null | tr -d '\r' | tr '\n' ' '; echo; rm -f /tmp/h.txt; }
echo "### RB byname"
for q in saul saules "saulės"; do
  curl -s -A "$UA" "https://de1.api.radio-browser.info/json/stations/byname/$(python3 -c "import urllib.parse,sys;print(urllib.parse.quote(sys.argv[1]))" "$q")?limit=50" | python3 -c "
import json,sys
for s in json.load(sys.stdin): print(repr(s['name']), s['countrycode'], s['lastcheckok'], s['codec'], s['bitrate'], s['url_resolved'] or s['url'], s['homepage'])"
done | sort -u > /tmp/rb.txt; cat /tmp/rb.txt
echo "### probe RB urls"
grep -oE "https?://[^ ]+" /tmp/rb.txt | grep -v "saulesradijas.lt/\?$" | sort -u | while read u; do probe "$u"; done
echo "### TuneIn"
curl -s "https://opml.radiotime.com/Search.ashx?render=json&query=Saules%20Radijas" | python3 -c "
import json,sys
for it in json.load(sys.stdin).get('body',[]):
    if it.get('item')=='station': print(it.get('guide_id'), it.get('text'))" | while read id rest; do
  echo "$id $rest"; curl -s "https://opml.radiotime.com/Tune.ashx?render=json&id=$id" | python3 -c "
import json,sys
for b in json.load(sys.stdin).get('body',[]): print('  ', b.get('url'))" | while read u; do probe "$u"; done
done
echo "### vinlita ports"
getent hosts saule-mp3.vinlita.lt
for p in 80 443 8000 8008 8010 8080; do timeout 4 bash -c "</dev/tcp/saule-mp3.vinlita.lt/$p" 2>/dev/null && echo "port $p OPEN" || echo "port $p closed"; done
echo "### site"
curl -sSL -m 12 -A "Mozilla/5.0" -o /tmp/site.html -w "%{http_code} %{url_effective}\n" https://www.saulesradijas.lt/; wc -c /tmp/site.html; grep -oiE "(https?:)?//[^\"' <>]+(stream|\.mp3|\.aac|\.m3u8|:80[0-9]{2})[^\"' <>]*" /tmp/site.html | sort -u | head

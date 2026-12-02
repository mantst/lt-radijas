#!/bin/bash
UA="LietuviskasRadijas/1.0 (Android)"
probe() {
  u="$1"; echo "=== $u"
  curl -sS -m 12 -A "$UA" -H "Icy-MetaData: 1" -L -o /tmp/s.bin -D /tmp/h.txt --max-filesize 400000 -r 0- "$u" 2>&1 | head -2
  grep -iE "^HTTP|content-type|icy-name|location|icy-br|server" /tmp/h.txt | tr -d '\r' | sed 's/^/   /'
  ls -la /tmp/s.bin 2>/dev/null | awk '{print "   bytes="$5}'
  ffprobe -v error -show_entries stream=codec_name,sample_rate,channels,bit_rate -of compact /tmp/s.bin 2>&1 | head -2 | sed 's/^/   ffprobe: /'
  h=$(echo "$u" | sed -E 's#https?://([^/:]+).*#\1#'); if [[ "$u" == https* ]]; then
    echo | timeout 8 openssl s_client -connect $h:443 -servername $h 2>/dev/null | grep -E "Verify return code|depth|s:|i:" | head -6 | sed 's/^/   tls: /'; fi
  rm -f /tmp/s.bin /tmp/h.txt
}
for u in https://stream2.zipfm.lt/zipfm128.mp3 https://stream1.zipfm.lt/zipfm128.mp3 http://stream2.zipfm.lt/zipfm128.mp3 https://stream2.rc.lt/rc128.mp3 https://stream1.rc.lt/rc128.mp3 http://stream2.rc.lt/rc128.mp3 http://saule-mp3.vinlita.lt:8008/stream; do probe $u; done
echo; echo "### RB entries"
curl -s -A "$UA" "https://de1.api.radio-browser.info/json/stations/bycountrycodeexact/LT?limit=2000" | python3 -c "
import json,sys
for s in json.load(sys.stdin):
    n=s['name'].lower()
    if any(k in n for k in ['zip','radiocentr','rc ','saul']): print(repr(s['name']), s['lastcheckok'], s['codec'], s['url_resolved'] or s['url'])"
echo; echo "### zipfm.lt / rc.lt players"
for site in https://www.zipfm.lt/ https://www.rc.lt/ https://www.rc.lt/klausyk https://www.zipfm.lt/klausyk https://www.saulesradijas.lt/ http://www.saulesradijas.lt/ ; do
  echo "--- $site"; curl -sSL -m 12 -A "Mozilla/5.0" "$site" | grep -oE "https?://[^\"' <>]+(\.mp3|\.aac|\.m3u8|/stream|:[0-9]{4}/[^\"' <>]*)" | sort -u | head -12
done

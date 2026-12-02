#!/bin/bash
UA="LietuviskasRadijas/1.0 (Android)"
probe() { u="$1"; printf "%s -> " "$u"; curl -sS -k -m 8 -A "$UA" -H "Icy-MetaData: 1" -L -o /tmp/b.bin -D /tmp/h.txt --max-filesize 60000 "$u" 2>&1 | head -1 | cut -c1-60 | tr -d '\n'; grep -iE "^HTTP|content-type|icy-name|server:" /tmp/h.txt 2>/dev/null | tr -d '\r' | tr '\n' ' '; echo; rm -f /tmp/h.txt; }
for base in http://saule-mp3.vinlita.lt https://saule-mp3.vinlita.lt; do
  for p in /status-json.xsl / /stream /stream.mp3 /saule /saule.mp3 /live /radio "/;" /saules /saules.mp3 /128 /mp3; do probe "$base$p"; done
done
echo "### status json"; curl -sk -m 8 http://saule-mp3.vinlita.lt/status-json.xsl | head -c 1500; echo
echo "### orb"; for pg in https://onlineradiobox.com/lt/saules/ https://onlineradiobox.com/lt/saules/?cs=lt.saules; do curl -sSL -m 12 -A "Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/120" "$pg" | grep -oiE 'stream="[^"]+"|data-stream[^ >]+|https?://[^"'"'"' <>]*vinlita[^"'"'"' <>]*' | sort -u | head; done
echo "### tunein id lookup"; curl -s "https://opml.radiotime.com/Search.ashx?render=json&query=Saul%C4%97s%20radijas" | python3 -c "
import json,sys
for it in json.load(sys.stdin).get('body',[]): print(it.get('guide_id'), it.get('text'), it.get('URL'))" | head
for id in s47549 s97474 s23393; do curl -s "https://opml.radiotime.com/Tune.ashx?render=json&id=$id" | head -c 400; echo; done

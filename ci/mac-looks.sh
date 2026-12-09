#!/bin/bash
# What a person would look at: the live map in a real browser window, the menu, and a warning dialog. Pictures only.
OUT="$PWD/ci-out"; mkdir -p "$OUT"
limited() { local s=$1; shift; "$@" & local j=$!; ( sleep "$s"; kill "$j" 2>/dev/null ) >/dev/null 2>&1 & local g=$!; wait "$j"; local rc=$?; kill "$g" 2>/dev/null; return $rc; }
shot() { limited 20 screencapture -x "$OUT/$1.png"; }
keys() { limited 20 osascript -e "tell application \"System Events\" to $1" >> "$OUT/looks.txt" 2>&1; sleep 2; }
swiftc -o /tmp/click ci/click.swift

cp "$1" /tmp/rammon && chmod +x /tmp/rammon && /tmp/rammon install
R="$HOME/.local/bin/rammon"
"$R" web --no-open > "$OUT/web2.txt" 2>&1 &
WEB=$!
for i in $(seq 1 30); do grep -q '^http' "$OUT/web2.txt" && break; sleep 1; done
"/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" --user-data-dir=/tmp/chrome-looks --no-first-run \
    --no-default-browser-check --window-position=0,25 --window-size=1024,680 "$(grep -m1 '^http' "$OUT/web2.txt")" > /dev/null 2>&1 &
CHROME=$!
curl -fsS "$(grep -m1 '^http' "$OUT/web2.txt")data" > "$OUT/map-data.json"
sysctl -n hw.memsize > "$OUT/memsize.txt"
sleep 25; shot 04-map-window
kill $CHROME $WEB; sleep 3

open "$HOME/Applications/rammon.app"; sleep 15
at=$(limited 20 osascript -e 'tell application "System Events" to tell process "rammon" to get position of menu bar item 1 of menu bar 2')
echo "icon at $at" >> "$OUT/looks.txt"
x=$(( ${at%%,*} + 12 ))
/tmp/click $x 12; sleep 2; shot 05-menu
keys 'keystroke "Quit or restart"'; keys 'key code 124'; shot 06-apps-submenu
keys 'key code 53'; keys 'key code 53'
/tmp/click $x 12; sleep 2; keys 'keystroke "Squeeze"'; keys 'key code 36'; sleep 3; shot 07-squeeze-warning
keys 'key code 53'
"$R" quit
"$R" uninstall
exit 0

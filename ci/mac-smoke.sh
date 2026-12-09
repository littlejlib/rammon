#!/bin/bash
# Installs the built Mac program on a runner and drives it. Needs site/ served on https://localhost:8443 with a newer
# version under latest/download. Prints "ok" or "FAIL" per check; logs and screenshots go to ci-out/.
OUT="$PWD/ci-out"; mkdir -p "$OUT"
FAILS=0
check() { if [ "$2" = "0" ]; then echo "ok    $1"; else echo "FAIL  $1"; FAILS=$((FAILS+1)); fi; }
APP="$HOME/Applications/rammon.app"
R="$HOME/.local/bin/rammon"
DATA="$HOME/littlejlib/rammon"
# macOS has no timeout(1): stop whatever waits for a person who is not there
limited() { local s=$1; shift; "$@" & local j=$!; ( sleep "$s"; kill "$j" 2>/dev/null ) >/dev/null 2>&1 & local g=$!; wait "$j"; local rc=$?; kill "$g" 2>/dev/null; return $rc; }
shot() { limited 20 screencapture -x "$OUT/$1.png" 2>>"$OUT/screencapture.err"; }

cp "$1" /tmp/rammon && chmod +x /tmp/rammon
/tmp/rammon install > "$OUT/install.txt" 2>&1; check "install" $?
cat "$OUT/install.txt"
[ -d "$APP" ]; check "the .app is in ~/Applications" $?
plutil -lint "$APP/Contents/Info.plist" > /dev/null; check "Info.plist is valid" $?
codesign --verify --strict "$APP"; check "signature verifies after install" $?
[ -L "$R" ]; check "rammon is linked into ~/.local/bin" $?

"$R" help > "$OUT/help.txt" 2>&1; grep -q "squeeze" "$OUT/help.txt"; check "help" $?
"$R" stats > "$OUT/stats.txt" 2>&1; grep -Eq "^RAM [0-9]+%" "$OUT/stats.txt"; check "stats" $?
"$R" stats --json > "$OUT/stats.json" 2>&1; grep -q '"pressure"' "$OUT/stats.json"; check "stats --json" $?
"$R" top 15 > "$OUT/top.txt" 2>&1; grep -q "FOOTPRINT_MB" "$OUT/top.txt"; check "top" $?
"$R" sample > "$OUT/sample.txt" 2>&1; check "sample" $?
"$R" report > "$OUT/report.md" 2>&1; grep -q "Largest apps now" "$OUT/report.md"; check "report" $?
! grep -qiwE "windows|handles" "$OUT/report.md"; check "report has no Windows wording" $?
"$R" map --no-open > "$OUT/map.txt" 2>&1; cp "$(tail -1 "$OUT/map.txt")" "$OUT/map.svg"; check "map" $?

"$R" web --no-open > "$OUT/web.txt" 2>&1 &
WEB=$!
for i in $(seq 1 30); do grep -q '^http' "$OUT/web.txt" && break; sleep 1; done
URL=$(grep -m1 '^http' "$OUT/web.txt")
curl -fsS "${URL}data" > "$OUT/web-data.json"; grep -q "Installed RAM" "$OUT/web-data.json"; check "live map serves data" $?
curl -fsS "${URL}page.js" > /dev/null; check "live map serves its script" $?
limited 40 "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" --headless=new --user-data-dir=/tmp/chrome-shot --window-size=1400,900 --timeout=12000 --screenshot="$OUT/01-live-map.png" "$URL" > "$OUT/chrome.txt" 2>&1
kill $WEB

open "$APP"
for i in $(seq 1 30); do [ -f "$DATA/menubar.pid" ] && break; sleep 1; done
sleep 10
[ -f "$DATA/menubar.pid" ] && kill -0 "$(cat "$DATA/menubar.pid")"; check "the menu bar app is running" $?
lsappinfo list | grep -A6 -i '"rammon"' > "$OUT/lsappinfo.txt"; check "macOS lists it as rammon" $?
shot 02-menubar
limited 30 osascript -e 'tell application "System Events" to tell process "rammon" to click menu bar item 1 of menu bar 2' > "$OUT/click.txt" 2>&1
sleep 2; shot 03-menu
limited 20 osascript -e 'tell application "System Events" to key code 53' >> "$OUT/click.txt" 2>&1
"$R" > /dev/null 2>&1; check "a second start leaves quietly" $?

open -a TextEdit; sleep 5
OLD=$(pgrep -x TextEdit)
limited 90 "$R" restart TextEdit > "$OUT/restart.txt" 2>&1; cat "$OUT/restart.txt"; grep -q "was restarted" "$OUT/restart.txt"; check "restart an app" $?
sleep 3; NEW=$(pgrep -x TextEdit); [ -n "$NEW" ] && [ "$NEW" != "$OLD" ]; check "it is a new process" $?
limited 90 "$R" close TextEdit > "$OUT/close.txt" 2>&1; grep -q "was quit" "$OUT/close.txt"; check "close an app" $?
"$R" close NoSuchApp > /dev/null 2>&1; [ $? = 3 ]; check "no such app is exit 3" $?

"$R" squeeze > "$OUT/squeeze-asks.txt" 2>&1; [ $? = 2 ]; check "squeeze without --yes does nothing" $?
"$R" squeeze --yes > "$OUT/squeeze.txt" 2>&1; check "squeeze" $?
cat "$OUT/squeeze.txt"
sudo /usr/bin/memory_pressure -S -l warn > "$OUT/release-command.txt" 2>&1; check "the command behind release works for an administrator" $?

"$R" quit; sleep 3
! pgrep -f "rammon.app" > /dev/null; check "quit stops the menu bar app" $?
"$R" update > "$OUT/update.txt" 2>&1; check "update" $?
cat "$OUT/update.txt"
grep -q "0.6.0 -> 99.0.0" "$OUT/update.txt"; check "updated to the newer test version" $?
"$R" stats > /dev/null 2>&1; check "runs after the update" $?
codesign --verify --strict "$APP"; check "signature verifies after the update" $?

"$R" install --startup > "$OUT/startup.txt" 2>&1; check "install --startup" $?
PL=$(grep -l rammon "$HOME"/Library/LaunchAgents/*.plist 2>/dev/null | head -1)
[ -n "$PL" ] && plutil -lint "$PL" > /dev/null; check "a LaunchAgent starts it at login" $?
cp "$PL" "$OUT/launchagent.plist" 2>/dev/null
"$R" uninstall > "$OUT/uninstall.txt" 2>&1; check "uninstall" $?
[ ! -d "$APP" ] && [ ! -e "$R" ]; check "app and command are gone" $?

cp "$DATA"/*.log "$DATA"/*.txt "$OUT/" 2>/dev/null
echo "---- $FAILS check(s) failed"
exit $FAILS

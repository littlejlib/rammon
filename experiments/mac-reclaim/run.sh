#!/bin/bash
# run.sh <method>: start idle victims, apply one method, record what left RAM and what it cost to come back.
# Meant for a throwaway CI machine: it uses sudo and creates memory pressure.
method=$1
here=$(cd "$(dirname "$0")" && pwd)
out=${OUT:-$PWD/mac-reclaim-out}
mkdir -p "$out/bin"
for f in victim meter reclaim; do clang -O2 -Wall -o "$out/bin/$f" "$here/$f.c" || exit 1; done
cp "$out/bin/victim" "$out/bin/victim-hardened"
codesign --force --options runtime -s - "$out/bin/victim-hardened"

{
    sw_vers
    csrutil status
    sysctl hw.memsize
    memory_pressure | tail -3
} 2>&1 | tee "$out/system.txt"

"$out/bin/victim" 600 plain > "$out/plain.txt" 2>&1 & plain=$!
"$out/bin/victim" 400 listen > "$out/listen.txt" 2>&1 & listen=$!
"$out/bin/victim-hardened" 400 plain > "$out/hardened.txt" 2>&1 & hardened=$!
chrome="/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"
urls=()
for i in 1 2 3 4 5 6; do urls+=("file://$here/page.html?$i"); done
"$chrome" --user-data-dir="$out/profile" --remote-debugging-port=9222 --no-first-run --no-default-browser-check \
    "${urls[@]}" > "$out/chrome.txt" 2>&1 &
sleep 60

chromepids() { pgrep -f "$out/profile" | tr '\n' ' '; }

printf 'when\twho\tresident\tfootprint\tfree\tcompressor\tswap\tlevel\n' > "$out/table.tsv"
sample() {
    local when=$1
    for who in plain listen hardened; do
        printf '%s\t%s\t%s\n' "$when" "$who" "$("$out/bin/meter" ${!who})" >> "$out/table.tsv"
    done
    printf '%s\tchrome\t%s\n' "$when" "$("$out/bin/meter" $(chromepids))" >> "$out/table.tsv"
}

# stop a command that would otherwise stay: macOS has no timeout(1)
limited() {
    local secs=$1; shift
    "$@" & local job=$!
    ( sleep "$secs"; sudo kill "$job" 2>/dev/null ) & local guard=$!
    wait "$job"; local rc=$?
    kill "$guard" 2>/dev/null
    return $rc
}

# macOS compresses idle memory by itself within the first minute here, so bring it all back into RAM first
kill -USR1 $plain $listen $hardened
node "$here/wake.mjs" > /dev/null 2>&1
sleep 8
sample before
started=$(date +%s)
{
    case $method in
        control) echo "nothing done" ;;
        warn) limited 30 sudo memory_pressure -S -l warn ;;
        critical) limited 30 sudo memory_pressure -S -l critical ;;
        warn-noroot) limited 30 memory_pressure -S -l warn ;;
        squeeze) limited 240 "$out/bin/reclaim" squeeze ;;
        pageout) sudo "$out/bin/reclaim" pageout $plain $listen $hardened $(chromepids) ;;
        deactivate) sudo "$out/bin/reclaim" deactivate $plain $listen $hardened $(chromepids) ;;
        pageout-noroot) "$out/bin/reclaim" pageout $plain $hardened ;;
        purge) sudo purge ;;
        *) echo "unknown method $method"; exit 2 ;;
    esac
    echo "exit $? after $(($(date +%s) - started))s"
} > "$out/method.txt" 2>&1
cat "$out/method.txt"

sample after
sleep 30; sample after30s
sleep 150; sample after3m

kill -USR1 $plain $listen $hardened
node "$here/wake.mjs" > "$out/chrome-wake.txt" 2>&1
sleep 10
sample woken

kill $plain $listen $hardened $(chromepids) 2>/dev/null
{
    echo "## $method"
    echo '```'
    cat "$out/system.txt" "$out/method.txt"
    echo
    column -t "$out/table.tsv"
    echo
    for f in plain listen hardened chrome-wake; do echo "[$f]"; grep -E 'wake|pressure_event|pages alive|rror' "$out/$f.txt"; done
    echo '```'
} | tee "$out/summary.md" >> "${GITHUB_STEP_SUMMARY:-/dev/null}"
cat "$out/summary.md"
rm -rf "$out/profile" "$out/bin" 2>/dev/null
exit 0

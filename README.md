# rammon

What uses your Windows PC, in one window: processor, RAM, graphics cards and disk. A card in the taskbar shows load, memory and heat; without the card, the tray icon shows the RAM in use as a 2-digit percent (`99` on red at 100%). The same is on the command line, as text and as JSON. There is also a [macOS version](#macos-apple-silicon-macos-13-or-later), with a menu bar icon.

The sections below are about Windows unless they say otherwise.

Hover for used and total GB, committed memory and kernel pool (paged and non-paged).

![The icon at 16 and 24 px, dark and light taskbar](docs/icons.png)

![The menu](docs/menu.png)

## Install (Windows x64)

    curl.exe -fLo rammon.exe https://github.com/littlejlib/rammon/releases/latest/download/rammon.exe
    .\rammon.exe install

`rammon.exe` is a 660 KB launcher ([jr](https://github.com/jarrunner/jr)). On first run it downloads the app as a native library, checks it, and needs no Java. Where Windows cannot load that library (a PC without Microsoft's Visual C++ runtime), it runs the same program on Java instead, and offers to download that (about 50 MB) if there is none. `rammon install --startup` also starts it at sign-in; `rammon uninstall` removes it.

It updates itself: it checks once a day, and the menu then offers "Update now and restart". From a terminal: `rammon update`.

## Memory use

Version 0.9.0, with the taskbar card: 38 MB of its own RAM in use and 144 MB committed while nothing is open (measured once, two minutes after the start); with the window open 70 MB and 190 MB. The download is the 660 KB launcher and a 14.7 MB library, 37 MB on disk.

The table below is for 0.8.2, which had no card. Measured on one Windows 11 PC (x64, 15.4 GB RAM), side by side with RamIcon 2.6.0, a .NET tray app that draws RAM use as a graph. Ranges cover repeated samples over a few minutes.

| | rammon | RamIcon 2.6.0 |
|---|---|---|
| Private bytes (committed to the process) | 21–24 MB | 22–27 MB |
| Private working set (its own RAM in use) | 2–6 MB | 11–15 MB |
| Working set (including shared pages) | 5–9 MB | 48–52 MB |
| Download | 660 KB launcher, then 5.1 MB library on first run and on update | |
| On disk | 12.7 MB library plus launcher, no Java needed | 39 KB, needs .NET |

rammon hands unused pages back to Windows shortly after start and after the menu closes, which is part of why its working set is low.

## Startup time

20 launches of each, alternating, on the same PC (Ryzen 7 5800H). Timed from process launch until Windows has the tray icon. These are warm starts; a first start right after boot reads from disk and takes longer.

| | rammon | RamIcon 2.6.0 |
|---|---|---|
| Launch to tray icon, median | 240 ms | 620 ms |
| Range | 160–277 ms | 567–767 ms |
| CPU time used to get there, median | 78 ms | 516 ms |

The program itself starts fast: `rammon stats` (launcher, native library, one reading, exit) takes 54 ms from launch to exit. Most of the tray figure is spent after that, creating and registering the icon.

## The window: the whole PC, or one part of it

Click the tray icon (or choose "Open rammon", or run `rammon` again). One window with two modes and one list of apps for everything.

**All** shows every map at once: the PC (processor and RAM), each graphics card (load and memory) and the system disk (who reads and writes, what fills it), with their temperatures. Each map fills from the left like a bar, so it says how full and who. The app you choose is lit in all of them.

![All maps at once, invented data](docs/window-all.png)

**Focus** makes one map large: a bar that says how full, a map that says who, down to the processes of an app or the folders of the disk.

![The focus on RAM, invented data](docs/window-focus.png)

- `Enter` or `F11` goes from all maps to the chosen one, `Backspace` or `F11` back. `F1` processor, `F3` RAM, `F7` graphics (again for the next one), `F12` disk go straight there. A click on a figure of the taskbar card does the same.
- The line on top says whether heavy work may start now, why not, and who uses most.
- Type to search. `Tab` moves between maps and list. A click on a heading sorts by it.
- The window reads only while it is open: about 1% of a 16-thread processor.
- Menu key or right-click on an app or process: `Del` end, `F8` end the whole app, `F6` trim, `F4` file location, `F9` properties, `F10` copy details.
- Ending always asks first (`F2` confirms). Processes that Windows needs cannot be ended.
- When memory is almost full (under 5% of RAM available, or committed memory above 90% of its limit, for 20 seconds) a notification appears; clicking it opens the window.

## Every figure in one table, and a comparison

`F2` in the window opens one table with every figure of every app side by side: RAM, committed, what is not in RAM, RAM with what is shared, each graphics card's own and borrowed memory, processor and card load, disk, processes and running time. The cursor is in the filter box: type a regular expression over app and process names, for example `whatsapp|telegram`, and only those are shown, with their sum and who of them costs the PC most. A name that matches nothing is said.

![The table, invented data](docs/window-table.png)

`F2` again, with 2 to 8 apps filtered, compares them: apps are columns, figures are rows. `F4` shows, hides and reorders the figures (on the other lists too); the choice is kept. A mouse can drag them as well.

![The comparison, invented data](docs/window-compare.png)

The same on the command line: `rammon apps "whatsapp|telegram"`, with `--json` for programs. Windows gives no figure for how much of one app is compressed, so rammon shows what is committed and not in RAM, and says so. An app rammon trimmed in the last hour is marked, because its RAM figure reads low.

## Keyboard

`Win+B` moves to the tray, arrows reach the icon. `Enter` opens the window and the menu key opens the menu. In the menu, arrows move and `Enter` runs.

## Journal and alerts

- Every 30 minutes rammon notes memory figures and the largest apps (names and sizes only; no command lines, window titles or paths) in `~/littlejlib/rammon/journal`, kept 7 days. Nothing leaves your PC. Switch it off from the tray menu.
- It shows a notification when something looks wrong: memory held by Windows or drivers climbing or high, too many security tokens, RAM nearly full for an hour, or one app growing for hours. Each alert saves a plain-language file with the evidence in `~/littlejlib/rammon/alerts`. The tray icon also gets an orange dot, and the menu shows the alert at the top, until you open it, so Do Not Disturb cannot hide it.
- `rammon report` prints a written summary of the last 24 hours, for you or an AI assistant.

## RAM picture

`rammon map` draws all of installed RAM as one picture: apps, Windows and drivers, cache and free. Apps are measured by private working set. Also in the tray menu.

`rammon web` opens a live, zoomable map of all your RAM in the browser, served only to this computer and read-only; it stops itself a few minutes after you close the page.

![The live map, shown here with invented data](docs/map-live.png)

![The saved picture from `rammon map`, invented data](docs/map.png)

- In `rammon web`, Claude Code sessions appear by their session names, each with the programs it started (shown only on the live page, never saved).
- Press `N` there to name browser pages and extensions per process. This needs [cdpgate](https://github.com/cdpai/gate) (`cdpg`) and one line, your browser profile's name, in `~/littlejlib/rammon/browser-profile.txt`; cdpgate asks you to approve. Without it, browser processes are shown by type.

## Idle trim

When Vivaldi has been out of front for 3 minutes, rammon moves its idle memory out of RAM, once per idle period. Nothing is closed or lost; the memory comes back as the browser is used. It waits while any sound is playing or recording, or while a program drives the browser through [cdpgate](https://github.com/cdpai/gate). Results go to `~/littlejlib/rammon/autotrim.log`. Switch it off from the tray menu.

## Command line

```
rammon - what uses this Windows PC: processor, RAM, graphics cards, disk. Every reading command accepts --json.

  rammon all [--top N] [--json]    the whole PC on one page: may heavy work start, who uses the processor, RAM, graphics cards and disk
  rammon focus <figure> [--json]   one of them: cpu, ram, gpu, nvidia.load, amd.memory, disk.load, disk.space ...
  rammon app <name> [--json]       one app: everything it uses, and its processes
  rammon now [--json]              may heavy work start now? go, careful or no, with the reasons
  rammon window [<figure>]         open the window of the running tray, on all maps or on one
  rammon window apps [<regex>]     open it on the table of every figure; "window compare" on the comparison
  rammon apps ["<regex>"]          every figure of the matching apps in one table (--json too)
  rammon claude install            tell every Claude Code session in one line whether this PC has room for heavy work
  rammon stats [--json]            RAM, committed memory and kernel pool right now
  rammon top [N] [--json]          the N apps (default 10) using the most RAM; all processes of one app are summed
  rammon leak [--seconds N] [--json]
                                   watch the kernel pool for N seconds (default 60), then say if it looks like a leak
  rammon trim <app> [--dry-run] [--wait N] [--json]
                                   move one app's idle memory out of RAM; nothing is closed or lost, it returns when used.
                                   <app> is a name from `rammon top`. Run with --dry-run first. Do not trim during a call.
                                   Reports RAM before, after, and N seconds later (default 10).
  rammon report                    markdown summary of the last 24 hours of samples
  rammon map [--no-open]           draw all installed RAM as one SVG picture
  rammon web [--no-open]           live RAM map in the browser, this computer only
  rammon audio                     is any program playing or recording sound
  rammon test-alert                show a sample notification from the running tray
                                   The tray also trims Vivaldi by itself after 3 minutes out of front
                                   (never during sound; switch it off in the tray menu).
  rammon                           start the tray icon        rammon quit    stop it
  rammon update [--check]          rammon install [--startup]                rammon uninstall

Exit codes: 0 ok, 1 failed, 2 wrong usage, 3 no such app, 4 nothing could be trimmed.
Apps never to trim: one name per line in ~/littlejlib/rammon/never-trim.txt
```

## macOS (Apple silicon, macOS 13 or later)

    curl -fLo /tmp/rammon https://github.com/littlejlib/rammon/releases/download/v0.8.2/rammon-macos-arm64 && chmod +x /tmp/rammon && /tmp/rammon install
    open ~/Applications/rammon.app

The Mac version is 0.8.2; version 0.9.0 is for Windows only.

`install --startup` also starts it at login; `rammon uninstall` removes it. It needs Java 25 and fetches one by itself if the Mac has none. The `rammon` command is linked into `~/.local/bin`.

New and tested on a GitHub Mac runner only: no person has used it on their own Mac yet. The app is not signed with an Apple Developer ID, so install it with the line above; a browser download is blocked by macOS.

What it does:

- A menu bar icon with the 2-digit percent, green, amber or red as macOS's own memory pressure is normal, high or critical.
- `stats`, `top`, `report`, `map`, `web`, the journal and alerts, as on Windows. Apps are measured by memory footprint, helpers included.
- Quit or restart the app that holds the memory, from the menu or with `rammon close <app>` and `rammon restart <app>`. The app may ask you to save; nothing is forced.

### Squeeze and release (experimental)

macOS gives an ordinary program no way to trim another app, so neither of these is as good as trimming on Windows.

- **Squeeze all** (`rammon squeeze --yes`) takes memory until macOS reports pressure, then gives it back, which makes macOS compress idle apps. It cannot choose an app, nothing is truly freed, and the Mac may feel slow while it runs and while apps wake up. Not during a call or a recording.
- **Ask apps to release memory** (`rammon release --yes`, administrator password) tells every app that memory is short. Only apps that listen free anything.

Measured once per method on a GitHub runner (7 GB, System Integrity Protection off) with idle test programs: squeeze moved nearly all of their 1.4 GB out of RAM at once but little of a browser's; the release request freed a cache only in the program written to listen, and nothing in the browser. Your Mac may differ. The experiment is in `experiments/mac-reclaim`.

## Build

JDK 25: `mvn package`. The release (Oracle GraalVM 25 and MSVC) is built by GitHub Actions: `mvn -Pnative package`, copy `target/rammon.dll` to `build/native/`, then `mvn -Djrexe -Djr.source=url package`. Pushing a `v*` tag publishes it, the Mac program included. The Mac workflow (started by hand) installs and drives the Mac program on a runner.

## Layout

`littlejlib.rammon` holds what every OS shares; `littlejlib.rammon.win` is the Windows side, plain FFM with no UI toolkit; `littlejlib.rammon.mac` is the Mac side, which reads macOS's own tools and uses AWT for the menu bar.

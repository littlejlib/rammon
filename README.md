# rammon

A Windows tray icon that shows physical RAM in use as a 2-digit percent. At 100% it shows `99` on red.

Hover for used and total GB, committed memory and kernel pool (paged and non-paged).

![The icon at 16 and 24 px, dark and light taskbar](docs/icons.png)

![The menu](docs/menu.png)

## Install (Windows x64)

    curl.exe -fLo rammon.exe https://github.com/littlejlib/rammon/releases/latest/download/rammon.exe
    .ammon.exe install

`rammon.exe` is a 660 KB launcher ([jr](https://github.com/jarrunner/jr)). On first run it downloads the app as a native library, checks it, and needs no Java. `rammon install --startup` also starts it at sign-in; `rammon uninstall` removes it.

It updates itself: it checks once a day, and the menu then offers "Update now and restart". From a terminal: `rammon update`.

## Memory use

Measured on one Windows 11 PC (x64, 15.4 GB RAM), side by side with RamIcon 2.6.0, a .NET tray app that draws RAM use as a graph. Ranges cover repeated samples over a few minutes.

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

## Keyboard

`Win+B` moves to the tray, arrows reach the icon, `Enter` opens the menu. In the menu: `T` Task Manager, `R` Resource Monitor, `P` RAM picture, `M` live map, `V` idle trim, `F` alerts folder, `J` journal, `U` update, `X` exit.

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
rammon - RAM use on this Windows PC. Every reading command accepts --json.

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

## Build

JDK 25: `mvn package`. The release (Oracle GraalVM 25 and MSVC) is built by GitHub Actions: `mvn -Pnative package`, copy `target/rammon.dll` to `build/native/`, then `mvn -Djrexe -Djr.source=url package`. Pushing a `v*` tag publishes it.

## Layout

`littlejlib.rammon` holds what every OS shares (`MemoryProbe`, `Tray`, `Display`); `littlejlib.rammon.win` is the Windows side, plain FFM with no UI toolkit.

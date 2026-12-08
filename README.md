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

`Win+B` moves to the tray, arrows reach the icon, `Enter` opens the menu. In the menu: `T` Task Manager, `R` Resource Monitor, `X` exit.

## Command line

`rammon` starts the icon (a second start does nothing). `rammon quit` ends it, `rammon stats` prints one reading, `rammon update --check` asks for a newer release.

## Build

JDK 25: `mvn package`. The release (Oracle GraalVM 25 and MSVC) is built by GitHub Actions: `mvn -Pnative package`, copy `target/rammon.dll` to `build/native/`, then `mvn -Djrexe -Djr.source=url package`. Pushing a `v*` tag publishes it.

## Layout

`littlejlib.rammon` holds what every OS shares (`MemoryProbe`, `Tray`, `Display`); `littlejlib.rammon.win` is the Windows side, plain FFM with no UI toolkit.

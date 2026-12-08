# rammon

A Windows tray icon that shows physical RAM in use as a 2-digit percent. At 100% it shows `99` on red.

Hover for used and total GB, committed memory and kernel pool (paged and non-paged).

![The icon at 16 and 24 px, dark and light taskbar](docs/icons.png)

![The menu](docs/menu.png)

## Memory use

Measured on one Windows 11 PC (x64, 15.4 GB RAM), side by side with RamIcon 2.6.0, a .NET tray app that draws RAM use as a graph. Ranges cover repeated samples over a few minutes.

| | rammon | RamIcon 2.6.0 |
|---|---|---|
| Private bytes (committed to the process) | 16–20 MB | 22–27 MB |
| Private working set (its own RAM in use) | 3–7 MB | 11–15 MB |
| Working set (including shared pages) | 6–11 MB | 48–52 MB |
| CPU time per 5 minutes | 0.47 s | 0.52 s |
| File on disk | 17.4 MB, self-contained (7.1 MB zipped) | 39 KB, needs .NET |

rammon hands unused pages back to Windows shortly after start and after the menu closes, which is part of why its working set is low.

## Keyboard

`Win+B` moves to the tray, arrows reach the icon, `Enter` opens the menu. In the menu: `T` Task Manager, `R` Resource Monitor, `X` exit.

## Command line

`rammon` starts the icon (a second start does nothing). `rammon --quit` ends it. `rammon --stats` prints one reading (redirect or pipe it: the exe has no console).

## Build

JDK 25: `mvn package`, then `java -jar target/littlejlib-rammon-0.1-SNAPSHOT.jar`.

Native exe: Oracle GraalVM 25.4 with the MSVC build tools in the environment, then `mvn -Pnative package`; the result is `target/rammon.exe`. GitHub Actions builds the same exe on every push to `main` and keeps it as the `rammon-windows-x64` artifact.

## Layout

`littlejlib.rammon` holds what every OS shares (`MemoryProbe`, `Tray`, `Display`); `littlejlib.rammon.win` is the Windows side, plain FFM with no UI toolkit.

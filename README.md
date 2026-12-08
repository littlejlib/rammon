# rammon

A Windows tray icon that shows physical RAM in use as a 2-digit percent. At 100% it shows `99` on red.

Hover for used and total GB, committed memory and kernel pool (paged and non-paged).

## Keyboard

`Win+B` moves to the tray, arrows reach the icon, `Enter` opens the menu. In the menu: `T` Task Manager, `R` Resource Monitor, `X` exit.

## Command line

`rammon` starts the icon (a second start does nothing). `rammon --quit` ends it. `rammon --stats` prints one reading (redirect or pipe it: the exe has no console).

## Build

JDK 25: `mvn package`, then `java -jar target/littlejlib-rammon-0.1-SNAPSHOT.jar`.

Native exe: Oracle GraalVM 25.4 with the MSVC build tools in the environment, then `mvn -Pnative package`; the result is `target/rammon.exe`.

## Layout

`littlejlib.rammon` holds what every OS shares (`MemoryProbe`, `Tray`, `Display`); `littlejlib.rammon.win` is the Windows side, plain FFM with no UI toolkit.

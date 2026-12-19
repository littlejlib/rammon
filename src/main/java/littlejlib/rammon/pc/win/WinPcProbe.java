package littlejlib.rammon.pc.win;

import littlejlib.rammon.Swap;
import littlejlib.rammon.journal.*;
import littlejlib.rammon.journal.win.*;
import littlejlib.rammon.pc.*;
import littlejlib.rammon.picture.win.WinRamPicture;
import littlejlib.rammon.win.WinMemoryProbe;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;

/** Reads the whole PC. It remembers the reading before and the last minute of every process, so keep one for as long as a window is open. */
public final class WinPcProbe implements PcSource {

    static final long MINUTE = 60_000_000_000L, AVERAGED_MS = 1000;

    final Folders folders = new Folders(Journal.defaultDir().resolve("disk"), Path.of(System.getenv().getOrDefault("SystemDrive", "C:") + "\\"));
    final WinSensorProbe sensors = new WinSensorProbe();
    final WinDiskProbe disk = new WinDiskProbe();
    final Map<Long, ArrayDeque<double[]>> minute = new HashMap<>();
    Map<Long, long[]> io;
    long ioAt;

    public WinPcProbe() {
        try { folders.open(); } catch (IOException | RuntimeException unreadable) { System.err.println("rammon: the saved disk scan cannot be read: " + unreadable.getMessage()); }
    }

    @Override public Folders folders() { return folders; }

    @Override public Pc read() { return read(AVERAGED_MS); }

    /** Takes a little longer than `millis`, the time the first reading's rates are averaged over; later ones reach back to the one before. */
    public synchronized Pc read(long millis) {
        if (io == null) transferred();
        var before = io;
        var since = ioAt;
        var s = sensors.sense(millis);
        transferred();
        var processes = s.to().processes();
        var cards = s.vitals().graphics().adapters();
        var held = WinGpuMemory.read();
        var values = Figures.values(s.from(), s.to(), minute(s.from(), s.to()), cards, s.engines(), held.get(0), held.get(1), before, io, (ioAt - since) / 1e9);
        var pageFile = WinPageFile.read();
        return Pc.of(new Reading(Instant.now(), new WinMemoryProbe().read(), new Swap(pageFile.total(), pageFile.used()), s.vitals(), s.to().cores(), processes,
            Figures.columns(cards), values, WinRamPicture.roles(processes), WinRamPicture.tree(processes), folders.parts(List.of()), folders.scanned()));
    }

    void transferred() {
        io = disk.io();
        ioAt = System.nanoTime();
    }

    /** The average load of each process over the last minute, or over the time this probe has been reading. */
    Map<Long, Double> minute(CpuReading from, CpuReading to) {
        var now = Figures.loadOf(from, to);
        var out = new HashMap<Long, Double>();
        now.forEach((pid, load) -> {
            var seen = minute.computeIfAbsent(pid, k -> new ArrayDeque<>());
            seen.addLast(new double[] {to.nanos(), load});
            while (to.nanos() - seen.getFirst()[0] > MINUTE) seen.removeFirst();
            out.put(pid, seen.stream().mapToDouble(d -> d[1]).average().orElse(load));
        });
        minute.keySet().retainAll(now.keySet());
        return out;
    }

    @Override public void close() { folders.close(); }
}

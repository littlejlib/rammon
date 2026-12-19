package littlejlib.rammon.journal;

import littlejlib.rammon.MemoryStats;
import littlejlib.rammon.picture.AppGroups;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/// The whole PC in one line, for the Claude Code hook: may heavy work start, why not, how much room there is, and who uses most.
/// Written by the tray once a minute, because a hook must answer at once and reading the sensors takes a second.
public final class Brief {

    static final String FILE = "pc-brief.txt";
    static final double GB = 1L << 30;

    static void write(Path dir, MemoryStats ram, Vitals v, List<ProcessInfo> processes, long nowMs) {
        if (!v.sensors().known()) return;
        try {
            Files.createDirectories(dir);
            var tmp = dir.resolve(FILE + ".tmp");
            Files.writeString(tmp, nowMs + "\n" + of(ram, v, processes));
            Files.move(tmp, dir.resolve(FILE), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException ignored) { }
    }

    /// Empty when the file is missing or older than `maxAgeMs`.
    public static String read(Path dir, long nowMs, long maxAgeMs) {
        try {
            var lines = Files.readAllLines(dir.resolve(FILE));
            return lines.size() < 2 || nowMs - Long.parseLong(lines.get(0)) > maxAgeMs ? "" : lines.get(1);
        } catch (IOException | NumberFormatException unavailable) { return ""; }
    }

    static String of(MemoryStats ram, Vitals v, List<ProcessInfo> processes) {
        var s = v.sensors();
        var room = Headroom.of(ram, s);
        var free = room.cpuWork() == Headroom.Verdict.GO && room.gpuWork() == Headroom.Verdict.GO;
        var out = new StringBuilder("This PC: ").append(free ? "room for heavy work. " : "heavy work: processor " + word(room.cpuWork()) + ", graphics " + word(room.gpuWork())
            + " (" + String.join("; ", room.reasons()) + "). ");
        out.append(String.join(", ", figures(ram, v))).append('.');
        if (free) return out.toString();
        out.append(" Most RAM: ").append(most(processes));
        s.busy().stream().max(Comparator.comparingInt(AppLoad::cpu)).filter(a -> a.cpu() >= 50).ifPresent(a -> out.append("; most CPU: ").append(a.name()).append(' ').append(Math.round(a.cpu() / 10f)).append('%'));
        out.append(room.cpuWork() == Headroom.Verdict.NO ? ". Wait with heavy builds, local models and parallel jobs" : ". One heavy job at a time");
        return out.append("; ask again with: rammon now. Who uses what: rammon all").toString();
    }

    static List<String> figures(MemoryStats ram, Vitals v) {
        var s = v.sensors();
        var out = new ArrayList<>(List.of("CPU " + Math.round(s.cpu() / 10f) + "%" + celsius(s.thermal().processorC()), text("RAM %.1f of %.1f GB free", ram.available() / GB, ram.total() / GB)));
        for (var a : v.graphics().adapters()) {
            var g = a.sensors();
            if (a.vendor() != GpuAdapter.NVIDIA && v.graphics().adapters().size() > 1) continue;
            out.add((a.vendor() == GpuAdapter.NVIDIA ? "NVIDIA" : a.name()) + " " + Math.round(v.graphics().adapterPercent().getOrDefault(a.luid(), 0.0)) + "%" + celsius(a.tempC())
                + (g.memoryFree() < 0 ? "" : text(" with %.1f of %.1f GB free", g.memoryFree() / GB, g.memoryTotal() / GB)));
        }
        s.volumes().stream().filter(Vitals::system).findFirst().ifPresent(d -> out.add(text("%s %.0f GB free", d.root(), d.free() / GB)));
        return out;
    }

    static String most(List<ProcessInfo> processes) {
        return AppGroups.of(processes).entrySet().stream().map(e -> Map.entry(e.getKey(), e.getValue().stream().mapToLong(ProcessInfo::privateWorkingSet).sum()))
            .max(Map.Entry.comparingByValue()).map(e -> e.getKey() + text(" %.1f GB", e.getValue() / GB)).orElse("not known");
    }

    static String celsius(int c) { return c < 0 ? "" : " at " + c + " C"; }

    static String word(Headroom.Verdict v) { return v.name().toLowerCase(Locale.ROOT); }

    static String text(String format, Object... values) { return String.format(Locale.ROOT, format, values); }
}

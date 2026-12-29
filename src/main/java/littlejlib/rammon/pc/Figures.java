package littlejlib.rammon.pc;

import littlejlib.rammon.journal.*;

import java.util.*;
import java.util.stream.Collectors;

import static littlejlib.rammon.pc.Unit.*;

/// The figures of every process in one order, for the window, the command line and agents alike.
public final class Figures {

    public static final String CPU = "cpu", KERNEL = "kernel", MINUTE = "minute", RAM = "ram", COMMITTED = "committed", BORROWED = "borrowed",
        DISK = "disk.load", READ = "read", WRITE = "write", SPACE = "disk.space";
    static final int FIXED = 5;

    public static String load(String card) { return card + ".load"; }

    public static String memory(String card) { return card + ".memory"; }

    public static String borrowed(String card) { return card + ".borrowed"; }

    public static List<Column> columns(List<GpuAdapter> cards) {
        var out = new ArrayList<>(List.of(
            new Column(CPU, "PC", "Load %", PERCENT, "Share of the whole processor now"),
            new Column(KERNEL, "PC", "Kernel %", PERCENT, "The part of the load spent in Windows on the app's behalf"),
            new Column(MINUTE, "PC", "1 min %", PERCENT, "Average load over the last minute, while this window was open"),
            new Column(RAM, "PC", "RAM GB", MEMORY, "RAM the app holds for itself"),
            new Column(COMMITTED, "PC", "Committed", MEMORY, "Memory Windows promised the app, in RAM or in the page file, in GB")));
        for (var i = 0; i < cards.size(); i++) {
            var brand = Cards.brand(cards.get(i));
            out.add(new Column(load(Cards.id(cards, i)), brand, "Load %", PERCENT, brand + ": load"));
            out.add(new Column(memory(Cards.id(cards, i)), brand, "GB", MEMORY, brand + ": memory held on the card itself"));
        }
        out.addAll(List.of(
            new Column(BORROWED, "", "Borrowed", MEMORY, "Ordinary RAM the graphics cards borrowed for the app, in GB"),
            new Column(DISK, "Disk", "MB/s", RATE, "Read and written now: files, pipes and network, not only the disk"),
            new Column(READ, "Disk", "Read", RATE, "Read now, in MB/s"),
            new Column(WRITE, "Disk", "Write", RATE, "Written now, in MB/s")));
        for (var i = 0; i < cards.size(); i++) {
            var brand = Cards.brand(cards.get(i));
            out.add(new Column(borrowed(Cards.id(cards, i)), brand, "Borrowed", MEMORY, brand + ": ordinary RAM it borrowed for the app"));
        }
        return List.copyOf(out);
    }

    /// `dedicated` and `shared` are bytes by process and then by card; `before` and `after` the {read, written} bytes so far, `seconds` apart.
    public static Map<Long, double[]> values(CpuReading from, CpuReading to, Map<Long, Double> minute, List<GpuAdapter> cards, List<GpuEngine> engines,
        Map<Long, Map<String, Long>> dedicated, Map<Long, Map<String, Long>> shared, Map<Long, long[]> before, Map<Long, long[]> after, double seconds) {
        var all = all(from, to);
        var loads = loads(engines);
        var out = new HashMap<Long, double[]>();
        for (var p : to.processes()) {
            var pid = p.pid();
            var kernel = gained(from.kernel(), to.kernel(), pid);
            var v = new double[FIXED + 3 * cards.size() + 4];
            v[0] = 100.0 * (kernel + gained(from.user(), to.user(), pid)) / all;
            v[1] = 100.0 * kernel / all;
            v[2] = minute.getOrDefault(pid, v[0]);
            v[3] = p.privateWorkingSet();
            v[4] = p.privateBytes();
            var at = FIXED;
            for (var c : cards) {
                v[at++] = loads.getOrDefault(pid, Map.of()).getOrDefault(c.luid(), 0.0);
                v[at++] = dedicated.getOrDefault(pid, Map.of()).getOrDefault(c.luid(), 0L);
            }
            v[at++] = shared.getOrDefault(pid, Map.of()).values().stream().mapToLong(b -> b).sum();
            for (var i = 0; i < cards.size(); i++) v[at + 3 + i] = shared.getOrDefault(pid, Map.of()).getOrDefault(cards.get(i).luid(), 0L);
            var was = before.get(pid);
            var now = after.get(pid);
            if (was != null && now != null) {
                v[at + 1] = Math.max(0, now[0] - was[0]) / seconds;
                v[at + 2] = Math.max(0, now[1] - was[1]) / seconds;
                v[at] = v[at + 1] + v[at + 2];
            }
            out.put(pid, v);
        }
        return out;
    }

    static long all(CpuReading from, CpuReading to) { return Math.max(1, to.kernelAll() - from.kernelAll() + to.userAll() - from.userAll()); }

    /// Each process's share of the whole processor between two readings, in percent.
    public static Map<Long, Double> loadOf(CpuReading from, CpuReading to) {
        var out = new HashMap<Long, Double>();
        for (var p : to.processes()) out.put(p.pid(), 100.0 * (gained(from.kernel(), to.kernel(), p.pid()) + gained(from.user(), to.user(), p.pid())) / all(from, to));
        return out;
    }

    static long gained(Map<Long, Long> before, Map<Long, Long> after, long pid) { return Math.max(0, after.getOrDefault(pid, 0L) - before.getOrDefault(pid, 0L)); }

    /// Task Manager's rule: within one card, a process's busiest engine type counts.
    static Map<Long, Map<String, Double>> loads(List<GpuEngine> engines) {
        var out = new HashMap<Long, Map<String, Double>>();
        engines.stream().collect(Collectors.groupingBy(GpuEngine::pid, Collectors.groupingBy(GpuEngine::luid, Collectors.groupingBy(GpuEngine::type,
            Collectors.summingDouble(GpuEngine::percent))))).forEach((pid, cards) -> cards.forEach((luid, types) ->
                out.computeIfAbsent(pid, k -> new HashMap<>()).put(luid, types.values().stream().mapToDouble(d -> d).max().orElse(0))));
        return out;
    }
}

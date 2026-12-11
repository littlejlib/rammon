package littlejlib.rammon.journal;

import littlejlib.rammon.picture.AppGroups;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/// CPU use between two readings: the machine, and each app with all its processes summed, as RAM does.
public record CpuUse(double total, double privileged, double interrupt, double dpc, int mhz, int maxMhz, int limitMhz, int cores,
    List<AppCpu> apps) {

    public static CpuUse between(CpuReading a, CpuReading b) {
        var all = Math.max(1, b.kernelAll() - a.kernelAll() + b.userAll() - a.userAll());
        var busy = all - (b.idle() - a.idle());
        var apps = AppGroups.of(b.processes()).entrySet().stream().map(e -> app(e.getKey(), e.getValue(), a, b, all))
            .sorted(Comparator.comparingDouble(AppCpu::cpu).reversed()).toList();
        return new CpuUse(pct(busy, all), pct(b.kernelAll() - a.kernelAll() - (b.idle() - a.idle()), all),
            pct(b.interrupt() - a.interrupt(), all), pct(b.dpc() - a.dpc(), all), b.mhz(), b.maxMhz(), b.limitMhz(), b.cores(), apps);
    }

    static AppCpu app(String name, List<ProcessInfo> ps, CpuReading a, CpuReading b, long all) {
        var user = 0L;
        var kernel = 0L;
        for (var p : ps) {
            user += gained(a.user(), b.user(), p.pid());
            kernel += gained(a.kernel(), b.kernel(), p.pid());
        }
        return new AppCpu(name, ps.size(), pct(user + kernel, all), pct(kernel, all));
    }

    /// A process that appeared between the readings counts from zero; a reused pid never goes below zero.
    static long gained(Map<Long, Long> before, Map<Long, Long> after, long pid) {
        return Math.max(0, after.getOrDefault(pid, 0L) - before.getOrDefault(pid, 0L));
    }

    static double pct(long part, long whole) { return Math.max(0, 100.0 * part / whole); }
}

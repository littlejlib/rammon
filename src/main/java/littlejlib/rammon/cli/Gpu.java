package littlejlib.rammon.cli;

import littlejlib.rammon.journal.*;

import java.util.stream.Collectors;

import static littlejlib.rammon.cli.Json.map;

public final class Gpu {

    public static String run(GpuUse use, int limit, boolean json) {
        var apps = use.apps().stream().limit(limit).toList();
        if (json) return Json.of(map("adapters", use.adapters().stream().map(a -> map("name", a.name(), "luid", a.luid(),
            "percent", Cpu.round(use.adapterPercent().get(a.luid())), "tempC", a.tempC(), "milliWatts", a.sensors().milliWatts(), "mhz", a.sensors().mhz(),
            "maxMhz", a.sensors().maxMhz(), "slowsItselfAtC", a.sensors().slowdownC(), "slowedBy", a.sensors().slowedBy(), "memoryTotalBytes", a.sensors().memoryTotal(), "memoryFreeBytes", a.sensors().memoryFree())).toList(), "apps", apps.stream().map(a -> map("app", a.name(), "percent", Cpu.round(a.percent()),
            "engine", a.engine(), "adapter", a.adapter())).toList()));
        var head = use.adapters().stream().map(a -> adapter(a, use.adapterPercent().get(a.luid()))).collect(Collectors.joining("\n"));
        return head + String.format("%n%-28s %6s  %-12s %s%n", "APP", "GPU%", "ENGINE", "ADAPTER")
            + apps.stream().map(a -> String.format("%-28s %6.1f  %-12s %s", a.name(), a.percent(), a.engine(), a.adapter()))
                .collect(Collectors.joining("\n"));
    }

    static String adapter(GpuAdapter a, double percent) {
        var s = new StringBuilder(String.format("%-36s %5.1f%% busy", a.name(), percent));
        if (a.tempC() >= 0) s.append(String.format("  %d C", a.tempC()));
        var g = a.sensors();
        if (g.milliWatts() >= 0) s.append(String.format("  %.0f W", g.milliWatts() / 1000.0));
        if (g.mhz() >= 0) s.append(String.format("  %d of %d MHz", g.mhz(), g.maxMhz()));
        if (g.memoryFree() >= 0) s.append(String.format("  %.1f of %.1f GB free", g.memoryFree() / (double) (1L << 30), g.memoryTotal() / (double) (1L << 30)));
        if (!g.slowedBy().isEmpty()) s.append("  SLOWED by ").append(g.slowedBy());
        return s.toString();
    }
}

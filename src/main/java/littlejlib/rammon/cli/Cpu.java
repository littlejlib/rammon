package littlejlib.rammon.cli;

import littlejlib.rammon.journal.CpuUse;

import java.util.stream.Collectors;

import static littlejlib.rammon.cli.Json.map;

public final class Cpu {

    public static String run(CpuUse use, int limit, boolean json) {
        var apps = use.apps().stream().limit(limit).toList();
        if (json) return Json.of(map("percent", round(use.total()), "privilegedPercent", round(use.privileged()),
            "interruptPercent", round(use.interrupt()), "dpcPercent", round(use.dpc()), "mhz", use.mhz(), "maxMhz", use.maxMhz(),
            "limitMhz", use.limitMhz(), "threads", use.cores(), "apps", apps.stream().map(a -> map("app", a.name(), "processes", a.processes(),
                "percent", round(a.cpu()), "privilegedPercent", round(a.privileged()))).toList()));
        var clock = use.maxMhz() == 0 ? "" : String.format("  clock %.1f of %.1f GHz%s", use.mhz() / 1000.0, use.maxMhz() / 1000.0,
            use.limitMhz() > 0 && use.limitMhz() < use.maxMhz() ? " (limited to " + String.format("%.1f", use.limitMhz() / 1000.0) + ")" : "");
        return apps.stream().map(a -> String.format("%-28s %5.1f %6.1f %5d", a.name(), a.cpu(), a.privileged(), a.processes()))
            .collect(Collectors.joining("\n", String.format("CPU %.0f%%  privileged %.0f%%  interrupts %.1f%%%s  (%d threads)%n%-28s %5s %6s %5s%n",
                use.total(), use.privileged(), use.interrupt(), clock, use.cores(), "APP", "CPU%", "PRIV%", "PROCS"), ""));
    }

    static double round(double v) { return Math.round(v * 10) / 10.0; }
}

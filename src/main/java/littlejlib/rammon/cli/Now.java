package littlejlib.rammon.cli;

import littlejlib.rammon.MemoryStats;
import littlejlib.rammon.journal.*;

import java.util.*;
import java.util.stream.Collectors;

import static littlejlib.rammon.cli.Json.map;

/// `rammon now`: may heavy work start, and the figures behind the answer.
public final class Now {

    static final double GB = 1L << 30;

    public static String run(MemoryStats ram, Vitals v, boolean json) {
        var s = v.sensors();
        var t = s.thermal();
        var room = Headroom.of(ram, s);
        if (json) return Json.of(map("cpuWork", word(room.cpuWork()), "gpuWork", word(room.gpuWork()), "reasons", room.reasons(),
            "ram", map("percent", ram.percent(), "availableBytes", ram.available(), "totalBytes", ram.total()),
            "cpu", map("percent", s.cpu() / 10.0, "tempC", t.processorC(), "tempIsDie", t.cpuC() >= 0, "milliWatts", t.cpuMilliWatts(),
                "fastestCoreMhz", t.fastestMhz(), "ratedMhz", s.maxMhz(), "heldBack", s.heldBack(), "slowedByWindows", t.throttled()),
            "gpus", v.graphics().adapters().stream().map(a -> gpu(a, v)).toList(), "hottestDiskC", t.diskC()));
        var out = new ArrayList<>(List.of("Processor work: " + word(room.cpuWork()) + "    Graphics work: " + word(room.gpuWork())));
        room.reasons().forEach(r -> out.add("  because " + r));
        out.add(String.format(Locale.ROOT, "RAM        %3d%%  %.1f of %.1f GB available", ram.percent(), ram.available() / GB, ram.total() / GB));
        out.add(String.format(Locale.ROOT, "Processor  %3.0f%%  %s%s  fastest core %.1f of %.1f GHz", s.cpu() / 10.0, celsius(t.processorC()),
            t.cpuMilliWatts() < 0 ? "" : String.format(Locale.ROOT, "  %.0f W", t.cpuMilliWatts() / 1000.0), t.fastestMhz() / 1000.0, s.maxMhz() / 1000.0));
        for (var a : v.graphics().adapters()) out.add(String.format(Locale.ROOT, "Graphics   %3.0f%%  %s%s  %s", v.graphics().adapterPercent().get(a.luid()),
            celsius(a.tempC()), a.sensors().memoryFree() < 0 ? "" : String.format(Locale.ROOT, "  %.1f of %.1f GB free", a.sensors().memoryFree() / GB, a.sensors().memoryTotal() / GB), a.name()));
        if (t.diskC() >= 0) out.add("Hottest disk " + celsius(t.diskC()));
        return String.join("\n", out);
    }

    static Map<String, Object> gpu(GpuAdapter a, Vitals v) {
        var g = a.sensors();
        return map("name", a.name(), "percent", Cpu.round(v.graphics().adapterPercent().get(a.luid())), "tempC", g.tempC(), "milliWatts", g.milliWatts(),
            "memoryFreeBytes", g.memoryFree(), "memoryTotalBytes", g.memoryTotal(), "slowsItselfAtC", g.slowdownC(), "slowedBy", g.slowedBy());
    }

    static String word(Headroom.Verdict v) { return v.name().toLowerCase(Locale.ROOT); }

    static String celsius(int c) { return c < 0 ? " ? C" : c + " C"; }
}

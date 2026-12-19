package littlejlib.rammon.journal.win;

import littlejlib.rammon.journal.GpuEngine;

import java.util.*;

/** Per process GPU use from the "GPU Engine" performance counters: every vendor, no elevation. */
final class WinPdhGpu {

    static final String COUNTER = "\\GPU Engine(*)\\Utilization Percentage";

    /** Utilisation of every engine instance averaged over the given interval. */
    static List<GpuEngine> read(long millis) {
        return WinPdh.read(millis, COUNTER).getFirst().entrySet().stream().flatMap(e -> parse(e.getKey(), e.getValue()).stream()).toList();
    }

    /** Bytes of its own memory in use, by adapter. */
    static Map<String, Long> memory() {
        var out = new HashMap<String, Long>();
        WinPdh.available(0, "\\GPU Adapter Memory(*)\\Dedicated Usage").getFirst().forEach((name, bytes) -> {
            var phys = name.indexOf("_phys_");
            if (name.startsWith("luid_") && phys > 0) out.merge(luid(name.substring(5, phys)), bytes.longValue(), Long::sum);
        });
        return out;
    }

    static String luid(String s) { return s.toUpperCase(Locale.ROOT).replace("0X", "0x"); }

    /** `pid_1234_luid_0x00000000_0x0000AB12_phys_0_eng_0_engtype_3D`. */
    static Optional<GpuEngine> parse(String name, double percent) {
        var pid = name.indexOf("pid_");
        var luid = name.indexOf("_luid_");
        var phys = name.indexOf("_phys_");
        var type = name.indexOf("_engtype_");
        if (pid != 0 || luid < 0 || phys < luid || type < 0) return Optional.empty();
        try {
            return Optional.of(new GpuEngine(Long.parseLong(name.substring(4, luid)), luid(name.substring(luid + 6, phys)), name.substring(type + 9), percent));
        } catch (NumberFormatException e) { return Optional.empty(); }
    }
}

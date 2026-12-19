package littlejlib.rammon.journal.win;

import java.util.*;

/** The memory each process holds on each card, and what the cards borrowed from RAM for it. No elevation. */
public final class WinGpuMemory {

    static final String DEDICATED = "\\GPU Process Memory(*)\\Dedicated Usage", SHARED = "\\GPU Process Memory(*)\\Shared Usage";

    /** Bytes by process and then by card: first on the card itself, then borrowed. */
    public static List<Map<Long, Map<String, Long>>> read() { return WinPdh.available(0, DEDICATED, SHARED).stream().map(WinGpuMemory::byProcess).toList(); }

    /** `pid_1234_luid_0x00000000_0x0000AB12_phys_0` to bytes, by process and then by adapter. */
    static Map<Long, Map<String, Long>> byProcess(Map<String, Double> counter) {
        var out = new HashMap<Long, Map<String, Long>>();
        counter.forEach((name, bytes) -> {
            var luid = name.indexOf("_luid_");
            var phys = name.indexOf("_phys_");
            if (!name.startsWith("pid_") || luid < 0 || phys < luid) return;
            try {
                out.computeIfAbsent(Long.parseLong(name.substring(4, luid)), k -> new HashMap<>())
                    .merge(WinPdhGpu.luid(name.substring(luid + 6, phys)), bytes.longValue(), Long::sum);
            } catch (NumberFormatException ignored) { }
        });
        return out;
    }
}

package littlejlib.rammon.journal.win;

import littlejlib.rammon.journal.Thermal;

import java.util.Map;

/** The processor's heat, power and real speed from performance counters and the AMD driver; needs no elevation. */
public final class WinThermal {

    static final String ZONE = "\\Thermal Zone Information(*)\\High Precision Temperature", PASSIVE = "\\Thermal Zone Information(*)\\% Passive Limit",
        CLOCK = "\\Processor Information(*)\\Actual Frequency", FLAGS = "\\Processor Information(*)\\Performance Limit Flags",
        POWER = "\\Energy Meter(*)\\Power", DISK_IDLE = "\\PhysicalDisk(_Total)\\% Idle Time";

    /** The heat, and how busy the disks are in percent (-1 when unknown), measured over the same interval. */
    record Reading(Thermal thermal, int diskLoad) {}

    static Reading read(long millis, int diskC, boolean gpuSlowedByHeat) {
        var v = WinPdh.available(millis, ZONE, PASSIVE, CLOCK, FLAGS, POWER, DISK_IDLE);
        var idle = v.get(5).getOrDefault("_Total", -1.0);
        return new Reading(thermal(v, diskC, gpuSlowedByHeat), idle < 0 ? -1 : (int) Math.round(Math.clamp(100 - idle, 0, 100)));
    }

    static Thermal thermal(java.util.List<Map<String, Double>> v, int diskC, boolean gpuSlowedByHeat) {
        return new Thermal(WinAdl.read()[0], zone(v.get(0)), whole(v.get(1).values().stream().mapToDouble(d -> d).min().orElse(-1)), diskC,
            whole(v.get(4).entrySet().stream().filter(e -> e.getKey().endsWith("_PKG")).mapToDouble(Map.Entry::getValue).filter(w -> w > 0).max().orElse(-1)),
            whole(v.get(2).entrySet().stream().filter(e -> !e.getKey().contains("_Total")).mapToDouble(Map.Entry::getValue).max().orElse(-1)),
            v.get(3).getOrDefault("_Total", 0.0) != 0, gpuSlowedByHeat);
    }

    /** The hottest believable zone; a firmware without a sensor often reports a fixed nonsense value. */
    static int zone(Map<String, Double> deciKelvin) {
        return whole(deciKelvin.values().stream().mapToDouble(v -> v / 10 - 273.15).filter(c -> c > 0 && c < 150).max().orElse(-1));
    }

    static int whole(double v) { return (int) Math.round(v); }
}

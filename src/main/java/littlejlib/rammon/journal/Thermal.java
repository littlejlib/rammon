package littlejlib.rammon.journal;

/// Heat and what it does to speed. Temperatures in C; -1 means unknown.
/// `cpuC` is the processor die, `zoneC` the firmware's thermal zone, `passiveLimit` the speed Windows itself still allows in percent,
/// `fastestMhz` the real clock of the fastest core, `limited` the processor's own "I am being limited" flag.
public record Thermal(int cpuC, int zoneC, int passiveLimit, int diskC, int cpuMilliWatts, int fastestMhz, boolean limited, boolean gpuSlowedByHeat) {

    public static final Thermal NONE = new Thermal(-1, -1, -1, -1, -1, -1, false, false);

    public boolean throttled() { return passiveLimit >= 0 && passiveLimit < 100; }

    /// The die where the driver reports it, else the thermal zone.
    public int processorC() { return cpuC >= 0 ? cpuC : zoneC; }
}

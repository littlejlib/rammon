package littlejlib.rammon.journal;

/// What a graphics card's own driver reports; -1 means unknown. `reasons` are NVML's clock reasons, 0 when unknown.
public record GpuSensors(int tempC, int milliWatts, int mhz, int maxMhz, int slowdownC, long reasons, long memoryTotal, long memoryFree) {

    static final long POWER_CAP = 0x4, HARDWARE = 0x8, HEAT_SOFT = 0x20, HEAT_HARD = 0x40, POWER_BRAKE = 0x80;

    public static final GpuSensors UNKNOWN = new GpuSensors(-1, -1, -1, -1, -1, 0, -1, -1);

    public static GpuSensors temperature(int tempC) { return new GpuSensors(tempC, -1, -1, -1, -1, 0, -1, -1); }

    public boolean slowedByHeat() { return (reasons & (HEAT_SOFT | HEAT_HARD)) != 0; }

    /// Why the card runs below its speed, or empty.
    public String slowedBy() {
        return slowedByHeat() ? "heat" : (reasons & (POWER_CAP | POWER_BRAKE)) != 0 ? "its power limit" : (reasons & HARDWARE) != 0 ? "the hardware" : "";
    }
}

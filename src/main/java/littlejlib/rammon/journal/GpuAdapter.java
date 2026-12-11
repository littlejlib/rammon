package littlejlib.rammon.journal;

/// A graphics adapter. The vendor library fills the last five fields where it exists; -1 means unknown.
public record GpuAdapter(String luid, String name, int vendor, long dedicatedBytes, int tempC, int milliWatts, int mhz, int maxMhz) {

    public static final int NVIDIA = 0x10DE, AMD = 0x1002, INTEL = 0x8086;

    public GpuAdapter withSensors(int tempC, int milliWatts, int mhz, int maxMhz) {
        return new GpuAdapter(luid, name, vendor, dedicatedBytes, tempC, milliWatts, mhz, maxMhz);
    }
}

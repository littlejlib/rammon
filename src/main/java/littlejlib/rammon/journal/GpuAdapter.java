package littlejlib.rammon.journal;

/// A graphics adapter and what its driver reports about it.
public record GpuAdapter(String luid, String name, int vendor, long dedicatedBytes, GpuSensors sensors) {

    public static final int NVIDIA = 0x10DE, AMD = 0x1002, INTEL = 0x8086;

    public int tempC() { return sensors.tempC(); }
}

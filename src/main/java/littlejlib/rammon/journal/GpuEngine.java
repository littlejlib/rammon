package littlejlib.rammon.journal;

/// One process's utilisation of one engine type (3D, Compute, VideoDecode, Copy ...) of one adapter, from the Windows GPU Engine counters.
public record GpuEngine(long pid, String luid, String type, double percent) {}

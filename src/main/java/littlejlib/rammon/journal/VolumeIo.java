package littlejlib.rammon.journal;

/// One volume now: capacity, transfer rates in bytes per second, the queue, and the change of used space since boot (null when unknown).
public record VolumeIo(String root, long free, long total, double readBps, double writeBps, double queue, Long grownSinceBoot) {}

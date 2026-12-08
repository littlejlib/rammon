package littlejlib.rammon.picture;

/** Bytes of physical RAM by what holds them. usable is installed minus what hardware keeps. */
public record PhysicalMemory(long installed, long usable, long free, long standby, long modified, long nonPagedPool,
    long pagedPoolResident, long driversAndKernel, long fileCache) {}

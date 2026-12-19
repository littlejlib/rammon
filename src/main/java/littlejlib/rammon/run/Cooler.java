package littlejlib.rammon.run;

/// Decides when guarded work pauses and goes on. It pauses at a limit and goes on a few degrees below it: a narrow band, because
/// large repeated temperature swings wear solder joints more than a steady warm card does.
/// A sensor that worked at the start and then stops answering also pauses the work, since nothing is guarding it any more.
public final class Cooler {

    static final int BLIND_READINGS = 5;
    static final long MIN_PAUSE_MS = 3000;

    final int gpuMax, cpuMax, band;
    final boolean needGpu, needCpu;
    boolean paused;
    long pausedAt, pausedMs;
    int blind, pauses, highestGpu = -1, highestCpu = -1;
    String why = "";

    /// `first` is the first reading, {graphics, processor} in C with -1 for unknown: what is unknown then is not waited for later.
    public Cooler(int gpuMax, int cpuMax, int band, int[] first) {
        this.gpuMax = gpuMax;
        this.cpuMax = cpuMax;
        this.band = band;
        needGpu = first[0] >= 0;
        needCpu = first[1] >= 0;
    }

    /// Takes a reading and returns whether the work should be paused now.
    public boolean pause(int gpu, int cpu, long nowMs) {
        highestGpu = Math.max(highestGpu, gpu);
        highestCpu = Math.max(highestCpu, cpu);
        blind = needGpu && gpu < 0 || needCpu && cpu < 0 ? blind + 1 : 0;
        var hot = gpu >= gpuMax ? "graphics card at " + gpu + " C" : cpu >= cpuMax ? "processor at " + cpu + " C"
            : blind >= BLIND_READINGS ? "a temperature can no longer be read" : "";
        if (!paused && !hot.isEmpty()) {
            paused = true;
            why = hot;
            pausedAt = nowMs;
            pauses++;
        } else if (paused && blind == 0 && gpu <= gpuMax - band && cpu <= cpuMax - band && nowMs - pausedAt >= MIN_PAUSE_MS) {
            paused = false;
            pausedMs += nowMs - pausedAt;
        }
        return paused;
    }

    public String why() { return why; }

    public long pausedMs(long nowMs) { return pausedMs + (paused ? nowMs - pausedAt : 0); }

    public String summary(long nowMs) {
        return "highest graphics " + (highestGpu < 0 ? "unknown" : highestGpu + " C") + ", processor " + (highestCpu < 0 ? "unknown" : highestCpu + " C")
            + (pauses == 0 ? ", never paused" : ", paused " + pauses + (pauses == 1 ? " time" : " times") + " for " + pausedMs(nowMs) / 1000 + " s in total");
    }
}

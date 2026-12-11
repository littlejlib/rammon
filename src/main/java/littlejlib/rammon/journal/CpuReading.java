package littlejlib.rammon.journal;

import java.util.List;
import java.util.Map;

/// What the CPU views need from one instant: each process's user and kernel time, the whole machine's times and the clock.
/// Times are 100 ns units; the machine times are summed over all logical processors and kernel time includes idle.
public record CpuReading(long nanos, int cores, List<ProcessInfo> processes, Map<Long, Long> user, Map<Long, Long> kernel,
    long idle, long kernelAll, long userAll, long dpc, long interrupt, int mhz, int maxMhz, int limitMhz) {}

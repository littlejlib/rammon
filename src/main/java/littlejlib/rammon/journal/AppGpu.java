package littlejlib.rammon.journal;

/// One app's GPU use: the percentage of its busiest engine type, summed over its processes, and where.
public record AppGpu(String name, double percent, String engine, String adapter) {}

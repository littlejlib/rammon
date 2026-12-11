package littlejlib.rammon.journal;

/// One busy app: its share of the whole CPU and of its busiest GPU, in tenths of a percent.
public record AppLoad(String name, int cpu, int gpu) {}

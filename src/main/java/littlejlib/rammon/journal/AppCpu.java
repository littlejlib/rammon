package littlejlib.rammon.journal;

/// One app's CPU over an interval, as a percentage of the whole machine (100 = every logical processor busy).
public record AppCpu(String name, int processes, double cpu, double privileged) {}

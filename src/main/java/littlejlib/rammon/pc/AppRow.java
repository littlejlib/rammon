package littlejlib.rammon.pc;

import java.time.Instant;

/// One app with every figure: `values` in the order of the columns, `running` since its oldest process, `trimmed` null unless rammon did.
public record AppRow(String app, int processes, long runningSeconds, long workingSet, long notInRam, double[] values, Instant trimmed) {}

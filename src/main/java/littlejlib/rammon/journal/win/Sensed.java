package littlejlib.rammon.journal.win;

import littlejlib.rammon.journal.*;

import java.util.List;

/// One reading of the sensors with what it was made from: the processor's times at both ends and every graphics engine.
public record Sensed(CpuReading from, CpuReading to, List<GpuEngine> engines, Vitals vitals) {}

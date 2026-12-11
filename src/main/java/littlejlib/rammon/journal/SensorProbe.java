package littlejlib.rammon.journal;

/// Reads the CPU, GPU and disk sensors; the CPU part covers the time since the previous read.
public interface SensorProbe { Sensors read(); }

package littlejlib.rammon.journal;

import java.util.List;
import java.util.Map;

/// Reads the CPU, GPU and disk sensors; the CPU part covers the time since the previous read.
public interface SensorProbe {

    Sensors read();

    /// The same with each graphics card in full, where the system tells.
    default Vitals vitals() { return new Vitals(read(), new GpuUse(List.of(), Map.of(), List.of())); }
}

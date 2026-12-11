package littlejlib.rammon.journal.win;

import littlejlib.rammon.journal.*;

import java.util.ArrayList;

/** GPU use per app and the sensors of each adapter, with no elevation. */
public final class WinGpuProbe {

    final WinProcessProbe processes = new WinProcessProbe();

    /** Samples the engine counters over `millis`, then names the adapters and reads the vendor sensors. */
    public GpuUse read(long millis) {
        var engines = WinPdhGpu.read(millis);
        var sensors = new ArrayList<>(WinNvml.read());
        var adapters = new ArrayList<GpuAdapter>();
        for (var a : WinDxgi.adapters())
            adapters.add(a.vendor() == GpuAdapter.NVIDIA && !sensors.isEmpty()
                ? with(a, sensors.removeFirst()) : a);
        return GpuUse.of(adapters, engines, processes.snapshot());
    }

    static GpuAdapter with(GpuAdapter a, WinNvml.Sensors s) { return a.withSensors(s.tempC(), s.milliWatts(), s.mhz(), s.maxMhz()); }
}

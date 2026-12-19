package littlejlib.rammon.journal.win;

import littlejlib.rammon.journal.*;

import java.util.*;

/** GPU use per app and the sensors of each adapter, with no elevation. */
public final class WinGpuProbe {

    final WinProcessProbe processes = new WinProcessProbe();

    /** Samples the engine counters over `millis`, then names the adapters and reads the vendor sensors. */
    public GpuUse read(long millis) { return of(WinPdhGpu.read(millis)); }

    GpuUse of(List<GpuEngine> engines) { return GpuUse.of(adapters(), engines, processes.snapshot()); }

    /** The cards with what their drivers and Windows say about them: temperature, power, memory. */
    public List<GpuAdapter> adapters() {
        var sensors = new ArrayList<>(WinNvml.read());
        var used = WinPdhGpu.memory();
        var adapters = new ArrayList<GpuAdapter>();
        for (var a : WinDxgi.adapters())
            adapters.add(a.vendor() == GpuAdapter.NVIDIA && !sensors.isEmpty() ? with(a, sensors.removeFirst())
                : a.vendor() == GpuAdapter.AMD ? with(a, memory(WinAdl.read()[1], a, used)) : with(a, memory(-1, a, used)));
        return adapters;
    }

    static GpuSensors memory(int tempC, GpuAdapter a, Map<String, Long> used) {
        var known = a.dedicatedBytes() > 0 && used.containsKey(a.luid());
        return new GpuSensors(tempC, -1, -1, -1, -1, 0, known ? a.dedicatedBytes() : -1, known ? Math.max(0, a.dedicatedBytes() - used.get(a.luid())) : -1);
    }

    static GpuAdapter with(GpuAdapter a, GpuSensors s) { return new GpuAdapter(a.luid(), a.name(), a.vendor(), a.dedicatedBytes(), s); }
}
